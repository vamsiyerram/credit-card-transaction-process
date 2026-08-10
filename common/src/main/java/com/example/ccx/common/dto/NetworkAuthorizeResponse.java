package com.example.ccx.common.dto;

public record NetworkAuthorizeResponse(
        boolean approved,
        String authCode,
        String stan,
        String rrn,
        String declineReason
) {
}
