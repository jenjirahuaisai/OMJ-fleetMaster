package com.nhlstenden.fleetmaster.fleet.repository;

import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface VehicleRepository extends Repository<Vehicle, Integer>
{
    // ---- Write ----
    Vehicle save(Vehicle vehicle);

    void delete(Vehicle vehicle);

    // ---- Read: always scoped by company ----
    @EntityGraph(attributePaths = "vehicleType")
    Page<Vehicle> findAllByCompanyId(Integer companyId, Pageable pageable);

    @EntityGraph(attributePaths = "vehicleType")
    Page<Vehicle> findAllByCompanyIdAndStatus(Integer companyId, VehicleStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"vehicleType", "loadTypes"})
    Optional<Vehicle> findByIdAndCompanyId(Integer id, Integer companyId);

    long countByCompanyId(Integer companyId);

    // ---- Licence plate is unique in the whole table (UNIQUE in V200) ----
    boolean existsByLicencePlate(String licencePlate);

    boolean existsByLicencePlateAndIdNot(String licencePlate, Integer id);

    boolean existsByIdAndCompanyId(Integer id, Integer companyId);
}