package com.nhlstenden.fleetmaster.common.service;

import com.nhlstenden.fleetmaster.common.entity.Address;
import com.nhlstenden.fleetmaster.common.geocoding.PdokClient;
import com.nhlstenden.fleetmaster.common.repository.AddressRepository;
import org.springframework.stereotype.Service;

/** Saves addresses, with their coordinates when the external PDOK service knows them. */
@Service
public class AddressService
{
    private final AddressRepository addresses;
    private final PdokClient pdok;

    public AddressService(AddressRepository addresses, PdokClient pdok)
    {
        this.addresses = addresses;
        this.pdok = pdok;
    }

    public Address save(Address address)
    {
        this.pdok.findCoordinates(address).ifPresent(address::setCoordinates);
        return this.addresses.save(address);
    }
}