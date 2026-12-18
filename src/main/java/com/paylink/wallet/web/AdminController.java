package com.paylink.wallet.web;

import com.paylink.shared.contract.UserRole;
import com.paylink.shared.contract.VerificationLevel;
import com.paylink.shared.web.CurrentUser;
import com.paylink.wallet.api.RegisterCustomerRequest;
import com.paylink.wallet.api.UserResponse;
import com.paylink.wallet.service.CustomerService;
import com.paylink.wallet.service.LimitService;
import com.paylink.wallet.service.LimitService.LimitResponse;
import com.paylink.wallet.service.LimitService.UpdateLimitRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin endpoints for agent onboarding and tier limit management. */
@Tag(name = "Admin")
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

  private final CustomerService customers;
  private final LimitService limits;

  /** Creates the admin controller. */
  public AdminController(CustomerService customers, LimitService limits) {
    this.customers = customers;
    this.limits = limits;
  }

  /** Creates an agent account. */
  @Operation(summary = "Create an agent account (admin)")
  @PostMapping("/agents")
  @ResponseStatus(HttpStatus.CREATED)
  public UserResponse registerAgent(
      CurrentUser caller, @Valid @RequestBody RegisterCustomerRequest request) {
    caller.requireRole(UserRole.ADMIN);
    return customers.registerAgent(caller, request);
  }

  /** Lists all verification tier limits. */
  @Operation(summary = "List payment limits by verification tier (admin)")
  @GetMapping("/limits")
  public List<LimitResponse> listLimits(CurrentUser caller) {
    caller.requireRole(UserRole.ADMIN);
    return limits.list();
  }

  /** Updates payment limits for a single verification tier. */
  @Operation(summary = "Update payment limits for a verification tier (admin)")
  @PutMapping("/limits/{level}")
  public LimitResponse updateLimit(
      CurrentUser caller,
      @PathVariable VerificationLevel level,
      @RequestBody UpdateLimitRequest request) {
    caller.requireRole(UserRole.ADMIN);
    return limits.update(caller, level, request);
  }
}
