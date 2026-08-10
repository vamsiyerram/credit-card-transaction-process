package com.example.ccx.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record NetworkAuthorizeRequest(
        @NotBlank String stan,
        @NotBlank String holdId,
        @NotBlank String token,
        @NotBlank String merchantId,
        @NotBlank String merchantTxnRef,
        @NotNull @Positive BigDecimal amount,
        @NotBlank String currency
) {
}
