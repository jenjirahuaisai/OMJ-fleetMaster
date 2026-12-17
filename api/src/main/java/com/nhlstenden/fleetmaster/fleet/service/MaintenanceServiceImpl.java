package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.exception.BadRequestException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceRequest;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleMaintenanceStatusResponse;
import com.nhlstenden.fleetmaster.fleet.entity.Maintenance;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceResult;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceType;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.repository.MaintenanceRepository;
import com.nhlstenden.fleetmaster.fleet.repository.MaintenanceTypeRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleMaintenanceStatusRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MaintenanceServiceImpl implements MaintenanceService
{
    private final MaintenanceRepository maintenances;
    private final MaintenanceTypeRepository maintenanceTypes;
    private final VehicleRepository vehicles;
    private final VehicleMaintenanceStatusRepository statuses;

    public MaintenanceServiceImpl(MaintenanceRepository maintenances, MaintenanceTypeRepository maintenanceTypes,
                                  VehicleRepository vehicles, VehicleMaintenanceStatusRepository statuses)
    {
        this.maintenances = maintenances;
        this.maintenanceTypes = maintenanceTypes;
        this.vehicles = vehicles;
        this.statuses = statuses;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<MaintenanceResponse> history(Integer companyId, Integer vehicleId, Pageable pageable)
    {
        // 404 instead of an empty list when the vehicle is not ours
        if (!this.vehicles.existsByIdAndCompanyId(vehicleId, companyId))
        {
            throw new NotFoundException("Vehicle " + vehicleId + " not found");
        }
        return PageResponse.from(this.maintenances
                .findAllByVehicle_IdAndVehicle_CompanyIdOrderByPerformedOnDesc(vehicleId, companyId, pageable)
                .map(MaintenanceResponse::from));
    }

    @Override
    @Transactional
    public MaintenanceResponse add(Integer companyId, Integer vehicleId, MaintenanceRequest request)
    {
        Vehicle vehicle = this.vehicles.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> new NotFoundException("Vehicle " + vehicleId + " not found"));

        MaintenanceType type = this.maintenanceTypes.findById(request.maintenanceTypeId())
                .orElseThrow(() -> new BadRequestException(
                        "maintenanceTypeId " + request.maintenanceTypeId() + " does not exist"));

        // A vehicle cannot be maintained before it was built
        if (request.performedOn().getYear() < vehicle.getYearOfManufacture())
        {
            throw new BadRequestException("performedOn cannot be before the vehicle's year of manufacture ("
                    + vehicle.getYearOfManufacture() + ")");
        }

        // Safety rule: a vehicle that failed its maintenance/inspection may not drive
        if (request.result() == MaintenanceResult.FAILED && vehicle.getStatus() != VehicleStatus.IN_USE)
        {
            vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
        }

        Maintenance saved = this.maintenances.save(new Maintenance(vehicle, type,
                request.performedOn(), request.result(), request.notes()));
        return MaintenanceResponse.from(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VehicleMaintenanceStatusResponse> statusOverview(Integer companyId, Pageable pageable)
    {
        return PageResponse.from(this.statuses.findAllByCompanyId(companyId, pageable)
                .map(VehicleMaintenanceStatusResponse::from));
    }
}