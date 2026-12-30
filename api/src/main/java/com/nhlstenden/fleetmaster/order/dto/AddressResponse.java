package com.nhlstenden.fleetmaster.order.dto;

import com.nhlstenden.fleetmaster.common.entity.Address;

public record AddressResponse(String street, String houseNumber, String postalCode, String city, String countryCode)
{
    public static AddressResponse from(Address address)
    {
        if (address == null)
        {
            return null;
        }
        return new AddressResponse(address.getStreet(), address.getHouseNumber(), address.getPostalCode(),
                address.getCity(), address.getCountryCode());
    }
}