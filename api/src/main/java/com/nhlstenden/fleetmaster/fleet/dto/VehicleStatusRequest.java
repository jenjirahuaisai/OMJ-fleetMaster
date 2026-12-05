package com.nhlstenden.fleetmaster.fleet.dto;

import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import jakarta.validation.constraints.NotNull;

public record VehicleStatusRequest(
        @NotNull(message = "status is required (AVAILABLE, IN_USE, IN_MAINTENANCE, OUT_OF_SERVICE)")
        VehicleStatus status
)
{
}