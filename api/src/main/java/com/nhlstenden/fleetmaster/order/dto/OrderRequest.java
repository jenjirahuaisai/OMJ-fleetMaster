package com.nhlstenden.fleetmaster.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

// Body of POST /orders and PUT /orders/{id}. Vehicle and driver are assigned separately.
public record OrderRequest(
        @NotBlank(message = "customerName is required")
        @Size(max = 100, message = "customerName must be at most 100 characters")
        String customerName,

        @NotNull(message = "pickupAddress is required")
        @Valid
        AddressRequest pickupAddress,

        @NotNull(message = "deliveryAddress is required")
        @Valid
        AddressRequest deliveryAddress,

        @NotNull(message = "loadTypeId is required")
        Integer loadTypeId,

        @NotNull(message = "weightKg is required")
        @Positive(message = "weightKg must be greater than 0")
        Integer weightKg,

        @NotNull(message = "plannedPickupAt is required (format yyyy-MM-ddTHH:mm)")
        LocalDateTime plannedPickupAt,

        @NotNull(message = "plannedDeliveryAt is required (format yyyy-MM-ddTHH:mm)")
        LocalDateTime plannedDeliveryAt,

        Integer warehouseLocationId)
{
}