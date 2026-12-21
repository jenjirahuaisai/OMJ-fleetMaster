package com.nhlstenden.fleetmaster.order.dto;

import com.nhlstenden.fleetmaster.order.entity.StopType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Body of POST /my-orders/{id}/stops. Address is optional: departure defaults to the pickup
// address, arrival to the delivery address; a stopover may say where it was.
public record RouteStopRequest(
        @NotNull(message = "type is required (DEPARTURE, STOPOVER or ARRIVAL)")
        StopType type,

        @Valid
        AddressRequest address,

        @Size(max = 255, message = "note must be at most 255 characters")
        String note)
{
}