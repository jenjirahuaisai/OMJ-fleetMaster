package com.nhlstenden.fleetmaster.fleet.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.Set;

public record VehicleRequest(
        @NotBlank(message = "licencePlate is required")
        @Size(max = 15, message = "licencePlate must be at most 15 characters")
        String licencePlate,

        @NotNull(message = "loadCapacityKg is required")
        @Positive(message = "loadCapacityKg must be greater than 0")
        Integer loadCapacityKg,

        @NotNull(message = "yearOfManufacture is required")
        @Min(value = 1950, message = "yearOfManufacture must be 1950 or later")
        @Max(value = 2100, message = "yearOfManufacture must be 2100 or earlier")
        Integer yearOfManufacture,

        @NotNull(message = "vehicleTypeId is required")
        Integer vehicleTypeId,

        Integer homeLocationId,

        @NotEmpty(message = "loadTypeIds must contain at least one load type")
        Set<Integer> loadTypeIds
)
{
}