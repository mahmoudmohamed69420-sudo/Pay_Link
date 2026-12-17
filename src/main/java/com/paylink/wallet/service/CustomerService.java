package com.paylink.wallet.service;

import com.paylink.shared.contract.AuditRecord;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.contract.VerificationLevel;
import com.paylink.shared.error.BadRequestException;
import com.paylink.shared.error.ConflictException;
import com.paylink.shared.error.NotFoundException;
import com.paylink.shared.port.AuditPort;
import com.paylink.shared.util.AuditJson;
import com.paylink.shared.web.CurrentUser;
import com.paylink.wallet.api.RegisterCustomerRequest;
import com.paylink.wallet.api.UpgradeVerificationRequest;
import com.paylink.wallet.api.UserResponse;
import com.paylink.wallet.domain.LimitConfig;
import com.paylink.wallet.domain.Money;
import com.paylink.wallet.domain.PhoneNumber;
import com.paylink.wallet.domain.UserAccount;
import com.paylink.wallet.domain.Wallet;
import com.paylink.wallet.repo.LimitConfigRepository;
import com.paylink.wallet.repo.UserRepository;
import com.paylink.wallet.repo.WalletRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Registration and verification of customers and agents (US-01, US-02). */
@Service
public class CustomerService {

    private final UserRepository users;
    private final WalletRepository wallets;
    private final LimitConfigRepository limits;
    private final PasswordEncoder passwordEncoder;
    private final AuditPort audit;
    private final Clock clock;

    public CustomerService(
            UserRepository users,
            WalletRepository wallets,
            LimitConfigRepository limits,
            PasswordEncoder passwordEncoder,
            AuditPort audit,
            Clock clock) {
        this.users = users;
        this.wallets = wallets;
        this.limits = limits;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.clock = clock;
    }

    /** New customer: BASIC level, ACTIVE, with an empty EGP wallet. */
    @Transactional
    public UserResponse register(RegisterCustomerRequest request) {
        return create(request, UserRole.CUSTOMER);
    }

    /** Admin-created agent account (agents earn commission and take cash top-ups). */
    @Transactional
    public UserResponse registerAgent(CurrentUser admin, RegisterCustomerRequest request) {
        UserResponse agent = create(request, UserRole.AGENT);
        Instant now = clock.instant();
        audit.record(
                new AuditRecord(
                        admin.id(),
                        admin.role().name(),
                        "AGENT_REGISTERED",
                        "User",
                        agent.userId(),
                        null,
                        AuditJson.of("role", UserRole.AGENT, "phoneNumber", agent.phoneNumber()),
                        "Agent account created",
                        now));
        return agent;
    }

    @Transactional(readOnly = true)
    public UserResponse get(CurrentUser caller, UUID id) {
        if (!caller.id().equals(id)) {
            caller.requireRole(UserRole.SUPPORT, UserRole.ADMIN);
        }
        return toResponse(find(id));
    }

    /** BASIC to VERIFIED, raising the daily limit (US-02). Done by support or an admin. */
    @Transactional
    public UserResponse upgradeVerification(
            CurrentUser actor, UUID id, UpgradeVerificationRequest request) {
        if (request.targetLevel() != VerificationLevel.VERIFIED) {
            throw new BadRequestException(
                    "INVALID_TARGET_LEVEL", "Accounts can only be upgraded to VERIFIED");
        }
        UserAccount user =
                users.findByIdForUpdate(id)
                        .orElseThrow(
                                () -> new NotFoundException("USER_NOT_FOUND", "No user " + id));
        Instant now = clock.instant();
        VerificationLevel before = user.getVerificationLevel();
        user.upgradeToVerified(now);
        audit.record(
                new AuditRecord(
                        actor.id(),
                        actor.role().name(),
                        "VERIFICATION_UPGRADED",
                        "User",
                        id,
                        AuditJson.of("verificationLevel", before),
                        AuditJson.of("verificationLevel", user.getVerificationLevel()),
                        request.reason(),
                        now));
        return toResponse(user);
    }

    private UserResponse create(RegisterCustomerRequest request, UserRole role) {
        String phone = PhoneNumber.normalise(request.phoneNumber());
        String email =
                request.email() == null || request.email().isBlank()
                        ? null
                        : request.email().trim().toLowerCase();
        if (users.existsByPhoneNumber(phone)) {
            throw new ConflictException(
                    "PHONE_ALREADY_REGISTERED", "This phone number is already registered");
        }
        if (email != null && users.existsByEmail(email)) {
            throw new ConflictException(
                    "EMAIL_ALREADY_REGISTERED", "This email is already registered");
        }
        Instant now = clock.instant();
        UserAccount user =
                UserAccount.register(
                        phone, email, passwordEncoder.encode(request.password()), role, now);
        try {
            users.saveAndFlush(user);
            wallets.saveAndFlush(Wallet.open(user.getId(), now));
        } catch (DataIntegrityViolationException e) {
            // Two identical registrations raced past the exists checks; the unique keys won.
            throw new ConflictException(
                    "ALREADY_REGISTERED", "Phone number or email is already registered");
        }
        return toResponse(user);
    }

    private UserAccount find(UUID id) {
        return users.findById(id)
                .orElseThrow(() -> new NotFoundException("USER_NOT_FOUND", "No user " + id));
    }

    private UserResponse toResponse(UserAccount user) {
        Instant now = clock.instant();
        LimitConfig limit =
                limits.findByVerificationLevel(user.getVerificationLevel()).orElseThrow();
        UUID walletId = wallets.findByUserId(user.getId()).map(Wallet::getId).orElse(null);
        return new UserResponse(
                user.getId(),
                user.getPhoneNumber(),
                user.getEmail(),
                user.getRole(),
                user.getVerificationLevel(),
                user.effectiveStatus(now),
                walletId,
                Money.forApi(limit.getDailyPaymentLimit()),
                user.getCreatedAt());
    }
}
