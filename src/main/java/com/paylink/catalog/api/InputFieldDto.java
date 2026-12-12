package com.paylink.catalog.api;

import jakarta.validation.constraints.NotBlank;

/** A field the customer must supply, e.g. meter_number or phone_number. */
public record InputFieldDto(
        @NotBlank String fieldName, @NotBlank String dataType, boolean required) {}
