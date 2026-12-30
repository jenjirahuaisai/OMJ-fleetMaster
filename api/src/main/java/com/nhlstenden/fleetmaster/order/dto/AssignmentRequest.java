package com.nhlstenden.fleetmaster.order.dto;

import jakarta.validation.constraints.NotNull;

// Body of PUT /orders/{id}/assignment
public record AssignmentRequest(
        @NotNull(message = "vehicleId is required")
        Integer vehicleId,

        @NotNull(message = "driverId is required")
        Integer driverId)
{
}