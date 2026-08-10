package com.example.ccx.common.dto;

public record AuthorizationResponse(
        String transactionId,
        AuthorizationStatus status,
        String authCode,
        String declineReason
) {
}
