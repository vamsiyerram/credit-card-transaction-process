package com.example.ccx.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record HoldRequest(
        @NotBlank String merchantId,
        @NotBlank String merchantTxnRef,
        @NotBlank String token,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String currency
) {
}
