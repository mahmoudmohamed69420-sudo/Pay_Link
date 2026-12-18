package com.paylink.wallet.web;

import com.paylink.shared.contract.AccountSnapshot;
import com.paylink.shared.contract.UserRole;
import com.paylink.shared.port.AccountPort;
import com.paylink.shared.web.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.UUID;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Support endpoints for blocking and unblocking user accounts. */
@Tag(name = "Support")
@RestController
@RequestMapping("/api/v1/support/accounts")
public class SupportAccountController {

  /** Request payload to block an account. */
  public record BlockRequest(String reason, Instant until) {}

  /** Request payload to unblock an account. */
  public record UnblockRequest(String reason) {}

  private final AccountPort accounts;

  /** Creates the support account controller. */
  public SupportAccountController(AccountPort accounts) {
    this.accounts = accounts;
  }

  /** Blocks an account with a required reason and optional expiration timestamp. */
  @Operation(summary = "Block an account (support/admin)")
  @PostMapping("/{id}/block")
  public AccountSnapshot block(
      CurrentUser caller, @PathVariable UUID id, @RequestBody BlockRequest request) {
    caller.requireRole(UserRole.SUPPORT, UserRole.ADMIN);
    return accounts.block(id, request.until(), request.reason(), caller.id(), caller.role().name());
  }

  /** Unblocks an account with a required reason. */
  @Operation(summary = "Unblock an account (support/admin)")
  @PostMapping("/{id}/unblock")
  public AccountSnapshot unblock(
      CurrentUser caller, @PathVariable UUID id, @RequestBody UnblockRequest request) {
    caller.requireRole(UserRole.SUPPORT, UserRole.ADMIN);
    return accounts.unblock(id, request.reason(), caller.id(), caller.role().name());
  }
}
