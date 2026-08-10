package com.example.ccx.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record AuthorizationRequest(
        @NotBlank String merchantId,
        @NotBlank String merchantTxnRef,
        @NotBlank
        @jakarta.validation.constraints.Pattern(regexp = "\\d{12,19}", message = "pan must be 12-19 digits")
        String pan,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String currency
) {
}
