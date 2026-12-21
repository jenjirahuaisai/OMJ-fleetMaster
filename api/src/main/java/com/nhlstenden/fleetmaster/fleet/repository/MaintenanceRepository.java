package com.nhlstenden.fleetmaster.fleet.repository;

import com.nhlstenden.fleetmaster.fleet.entity.Maintenance;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface MaintenanceRepository extends Repository<Maintenance, Integer>
{
    // ---- Write ----
    Maintenance save(Maintenance maintenance);

    void delete(Maintenance maintenance);

    // ---- Read: scoped by company through the vehicle ----
    @EntityGraph(attributePaths = "maintenanceType")
    Page<Maintenance> findAllByVehicle_IdAndVehicle_CompanyIdOrderByPerformedOnDesc(
            Integer vehicleId, Integer companyId, Pageable pageable);

    @EntityGraph(attributePaths = {"maintenanceType", "vehicle"})
    Optional<Maintenance> findByIdAndVehicle_CompanyId(Integer id, Integer companyId);

    // ---- Business rules (review PR #10) ----
    // Delete rule: a vehicle with maintenance history may not be deleted (history must be kept)
    boolean existsByVehicle_Id(Integer vehicleId);

    // Status rule: the newest maintenance decides if the vehicle may drive again
    Optional<Maintenance> findFirstByVehicle_IdOrderByPerformedOnDescIdDesc(Integer vehicleId);
}