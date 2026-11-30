package com.nhlstenden.fleetmaster.fleet.repository;

import com.nhlstenden.fleetmaster.fleet.entity.VehicleMaintenanceStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface VehicleMaintenanceStatusRepository extends Repository<VehicleMaintenanceStatus, Integer>
{
    Page<VehicleMaintenanceStatus> findAllByCompanyId(Integer companyId, Pageable pageable);

    Optional<VehicleMaintenanceStatus> findByVehicleIdAndCompanyId(Integer vehicleId, Integer companyId);
}