package com.nhlstenden.fleetmaster.fleet.repository;

import com.nhlstenden.fleetmaster.fleet.entity.VehicleType;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface VehicleTypeRepository extends Repository<VehicleType, Integer>
{
    List<VehicleType> findAllByOrderByCodeAsc();

    Optional<VehicleType> findById(Integer id);

    Optional<VehicleType> findByCode(String code);
}
