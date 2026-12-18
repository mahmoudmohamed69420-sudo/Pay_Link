package com.paylink.wallet.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** POST /api/v1/customers. */
public record RegisterCustomerRequest(
        @NotBlank
                @Pattern(regexp = "^(\\+20|0)?1[0125]\\d{8}$", message = "Invalid Egyptian mobile")
                String phoneNumber,
        @Email String email,
        @NotBlank @Size(min = 8, max = 72) String password) {}
