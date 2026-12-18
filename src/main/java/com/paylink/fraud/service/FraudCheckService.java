package com.paylink.fraud.service;

import com.paylink.fraud.domain.FraudChain;
import com.paylink.fraud.domain.FraudContext;
import com.paylink.fraud.domain.FraudPolicy;
import com.paylink.fraud.persistence.FraudAttempt;
import com.paylink.fraud.persistence.FraudAttemptRepository;
import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.contract.FraudCheckRequest;
import com.paylink.shared.contract.FraudDecision;
import com.paylink.shared.contract.FraudRejectionReason;
import com.paylink.shared.contract.SystemAccounts;
import com.paylink.shared.error.NotFoundException;
import com.paylink.shared.port.AccountPort;
import com.paylink.shared.port.FraudCheckPort;
import com.paylink.shared.port.LedgerQueryPort;
import java.time.Clock;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Runs the fraud chain for one payment attempt (US-12, US-13). The account row is locked for the
 * whole check, so two simultaneous attempts by one customer are counted one after the other and
 * the velocity rule cannot be bypassed by racing requests.
 */
@Service
public class FraudCheckService implements FraudCheckPort {

    private final FraudChain chain;
    private final FraudPolicy policy;
    private final AccountPort accounts;
    private final LedgerQueryPort ledger;
    private final FraudAttemptRepository attempts;
    private final Clock clock;

    public FraudCheckService(
            FraudChain chain,
            FraudPolicy policy,
            AccountPort accounts,
            LedgerQueryPort ledger,
            FraudAttemptRepository attempts,
            Clock clock) {
        this.chain = chain;
        this.policy = policy;
        this.accounts = accounts;
        this.ledger = ledger;
        this.attempts = attempts;
        this.clock = clock;
    }

    @Override
    @Transactional
    public FraudDecision check(FraudCheckRequest request) {
        Instant at = request.requestedAt() == null ? clock.instant() : request.requestedAt();
        FraudCheckRequest timed =
                new FraudCheckRequest(request.customerId(), request.amount(), at);
        AccountSnapshot account =
                accounts.findForUpdate(timed.customerId())
                        .orElseThrow(
                                () ->
                                        new NotFoundException(
                                                "USER_NOT_FOUND",
                                                "No user " + timed.customerId()));
        FraudContext context =
                new FraudContext(
                        timed,
                        account,
                        policy,
                        () ->
                                ledger.netPaymentVolume(
                                        timed.customerId(), at.minus(policy.dailyWindow())),
                        () ->
                                attempts.countByCustomerIdAndAttemptedAtGreaterThan(
                                        timed.customerId(), at.minus(policy.velocityWindow())));

        FraudDecision decision = chain.evaluate(context);

        // Attempts bounced because the account is already blocked are not logged: they would
        // refill the velocity window and re-block the customer the moment support unblocks them.
        if (decision.reason() != FraudRejectionReason.ACCOUNT_BLOCKED) {
            attempts.save(
                    new FraudAttempt(
                            timed.customerId(),
                            timed.amount(),
                            at,
                            decision.allowed() ? "ALLOWED" : decision.reason().name()));
        }
        if (decision.reason() == FraudRejectionReason.VELOCITY_EXCEEDED) {
            accounts.block(
                    timed.customerId(),
                    at.plus(policy.velocityBlockDuration()),
                    "Velocity rule: more than "
                            + policy.velocityMaxPayments()
                            + " payments in "
                            + policy.velocityWindow().toSeconds()
                            + " seconds",
                    SystemAccounts.HOUSE_USER_ID,
                    SystemAccounts.SYSTEM_ROLE);
        }
        return decision;
    }
}
