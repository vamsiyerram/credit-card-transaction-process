package com.example.ccx.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TokenizeRequest(
        @NotBlank
        @Pattern(regexp = "\\d{12,19}", message = "pan must be 12-19 digits")
        String pan
) {
}
