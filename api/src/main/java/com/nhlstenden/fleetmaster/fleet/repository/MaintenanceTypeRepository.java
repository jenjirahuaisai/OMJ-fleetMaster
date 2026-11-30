package com.nhlstenden.fleetmaster.fleet.repository;

import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceType;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface MaintenanceTypeRepository extends Repository<MaintenanceType, Integer>
{
    List<MaintenanceType> findAllByOrderByCodeAsc();

    Optional<MaintenanceType> findById(Integer id);

    Optional<MaintenanceType> findByCode(String code);
}