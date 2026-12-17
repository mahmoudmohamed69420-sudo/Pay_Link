package com.paylink.wallet.web;

import com.paylink.shared.contract.LedgerEntryResponse;
import com.paylink.shared.contract.PageResponse;
import com.paylink.shared.web.CurrentUser;
import com.paylink.wallet.api.TopUpRequest;
import com.paylink.wallet.api.TopUpResponse;
import com.paylink.wallet.api.WalletResponse;
import com.paylink.wallet.service.TopUpService;
import com.paylink.wallet.service.WalletQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Wallet")
@RestController
@RequestMapping("/api/v1/wallets/me")
public class WalletController {

    private final WalletQueryService queries;
    private final TopUpService topUps;

    public WalletController(WalletQueryService queries, TopUpService topUps) {
        this.queries = queries;
        this.topUps = topUps;
    }

    @Operation(summary = "Own wallet balances")
    @GetMapping
    public WalletResponse wallet(CurrentUser caller) {
        return queries.getWallet(caller.id());
    }

    @Operation(summary = "Own ledger history, newest first")
    @GetMapping("/transactions")
    public PageResponse<LedgerEntryResponse> transactions(
            CurrentUser caller,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return queries.history(caller.id(), page, size);
    }

    @Operation(summary = "Top up the wallet (simulated card or agent cash)")
    @PostMapping("/topups")
    @ResponseStatus(HttpStatus.CREATED)
    public TopUpResponse topUp(CurrentUser caller, @Valid @RequestBody TopUpRequest request) {
        return topUps.topUp(caller, request);
    }
}
