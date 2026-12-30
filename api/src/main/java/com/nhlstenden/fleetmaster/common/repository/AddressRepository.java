package com.nhlstenden.fleetmaster.common.repository;

import com.nhlstenden.fleetmaster.common.entity.Address;
import org.springframework.data.repository.Repository;

// No delete: the API has no DELETE right on address (V302)
public interface AddressRepository extends Repository<Address, Integer>
{
    Address save(Address address);
}
