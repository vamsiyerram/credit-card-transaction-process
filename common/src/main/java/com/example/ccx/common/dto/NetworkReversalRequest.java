package com.example.ccx.common.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Keyed on stan alone (not rrn): the reversal is fired as a compensating action
 * on a network timeout, when the caller may never have received an rrn from the
 * issuer. The stan is assigned by the acquirer/switch side before the original
 * authorization request goes out, so it is always available for this purpose.
 */
public record NetworkReversalRequest(
        @NotBlank String stan
) {
}
