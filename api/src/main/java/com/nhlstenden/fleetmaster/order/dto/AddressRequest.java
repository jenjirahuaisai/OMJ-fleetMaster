package com.nhlstenden.fleetmaster.order.dto;

import com.nhlstenden.fleetmaster.common.entity.Address;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AddressRequest(
        @NotBlank(message = "street is required")
        @Size(max = 100, message = "street must be at most 100 characters")
        String street,

        @NotBlank(message = "houseNumber is required")
        @Size(max = 10, message = "houseNumber must be at most 10 characters")
        String houseNumber,

        @NotBlank(message = "postalCode is required")
        @Size(max = 10, message = "postalCode must be at most 10 characters")
        String postalCode,

        @NotBlank(message = "city is required")
        @Size(max = 100, message = "city must be at most 100 characters")
        String city,

        @NotBlank(message = "countryCode is required")
        @Pattern(regexp = "[A-Z]{2}", message = "countryCode must be 2 capital letters (ISO 3166, e.g. NL)")
        String countryCode)
{
    public Address toEntity()
    {
        return new Address(this.street.trim(), this.houseNumber.trim(), this.postalCode.trim().toUpperCase(),
                this.city.trim(), this.countryCode);
    }
}