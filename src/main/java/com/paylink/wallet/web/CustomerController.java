package com.paylink.wallet.web;

import com.paylink.shared.contract.UserRole;
import com.paylink.shared.web.CurrentUser;
import com.paylink.wallet.api.RegisterCustomerRequest;
import com.paylink.wallet.api.UpgradeVerificationRequest;
import com.paylink.wallet.api.UserResponse;
import com.paylink.wallet.service.CustomerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Customers")
@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {

    private final CustomerService customers;

    public CustomerController(CustomerService customers) {
        this.customers = customers;
    }

    @Operation(summary = "Register a customer (public)")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterCustomerRequest request) {
        return customers.register(request);
    }

    @Operation(summary = "Get a customer: yourself, or any customer as support/admin")
    @GetMapping("/{id}")
    public UserResponse get(CurrentUser caller, @PathVariable UUID id) {
        return customers.get(caller, id);
    }

    @Operation(summary = "Upgrade BASIC to VERIFIED (support/admin)")
    @PutMapping("/{id}/verification")
    public UserResponse upgrade(
            CurrentUser caller,
            @PathVariable UUID id,
            @Valid @RequestBody UpgradeVerificationRequest request) {
        caller.requireRole(UserRole.SUPPORT, UserRole.ADMIN);
        return customers.upgradeVerification(caller, id, request);
    }
}
