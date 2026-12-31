package com.nhlstenden.fleetmaster.order.dto;

import com.nhlstenden.fleetmaster.common.entity.Address;

import java.math.BigDecimal;

// latitude and longitude come from the external PDOK service and can be null
public record AddressResponse(String street, String houseNumber, String postalCode, String city, String countryCode,
                              BigDecimal latitude, BigDecimal longitude)
{
    public static AddressResponse from(Address address)
    {
        if (address == null)
        {
            return null;
        }
        return new AddressResponse(address.getStreet(), address.getHouseNumber(), address.getPostalCode(),
                address.getCity(), address.getCountryCode(), address.getLatitude(), address.getLongitude());
    }
}