package com.nhlstenden.fleetmaster.fleet.dto;

import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceResult;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record MaintenanceRequest(
        @NotNull(message = "maintenanceTypeId is required")
        Integer maintenanceTypeId,

        @NotNull(message = "performedOn is required (format yyyy-MM-dd)")
        @PastOrPresent(message = "performedOn cannot be in the future")
        LocalDate performedOn,

        @NotNull(message = "result is required (PASSED, FAILED, REPAIRED)")
        MaintenanceResult result,

        @Size(max = 500, message = "notes must be at most 500 characters")
        String notes
)
{
}