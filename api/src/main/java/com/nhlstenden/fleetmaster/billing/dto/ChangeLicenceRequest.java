package com.nhlstenden.fleetmaster.billing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

// Body of PUT /api/v1/licence (JSON or XML)
public record ChangeLicenceRequest(
        @NotBlank(message = "levelCode is required")
        @Pattern(regexp = "BASIC|PROFESSIONAL|ENTERPRISE",
                message = "levelCode must be BASIC, PROFESSIONAL or ENTERPRISE")
        String levelCode)
{
}
