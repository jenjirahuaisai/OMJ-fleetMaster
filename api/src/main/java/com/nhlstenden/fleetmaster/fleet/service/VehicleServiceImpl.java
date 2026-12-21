package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.billing.service.LicenceService;
import com.nhlstenden.fleetmaster.billing.service.LimitType;
import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.entity.LoadType;
import com.nhlstenden.fleetmaster.common.exception.BadRequestException;
import com.nhlstenden.fleetmaster.common.exception.ConflictException;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;
import com.nhlstenden.fleetmaster.common.repository.LoadTypeRepository;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleRequest;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleStatusRequest;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceResult;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleType;
import com.nhlstenden.fleetmaster.fleet.repository.MaintenanceRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleTypeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

@Service
public class VehicleServiceImpl implements VehicleService
{
    private static final String REFRIGERATED = "REFRIGERATED";

    private final VehicleRepository vehicles;
    private final VehicleTypeRepository vehicleTypes;
    private final LoadTypeRepository loadTypes;
    private final LicenceService licenceService;
    private final MaintenanceRepository maintenances;

    public VehicleServiceImpl(VehicleRepository vehicles, VehicleTypeRepository vehicleTypes,
                              LoadTypeRepository loadTypes, LicenceService licenceService,
                              MaintenanceRepository maintenances)
    {
        this.vehicles = vehicles;
        this.vehicleTypes = vehicleTypes;
        this.loadTypes = loadTypes;
        this.licenceService = licenceService;
        this.maintenances = maintenances;
    }

    // ---- Read ----

    @Override
    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> list(Integer companyId, VehicleStatus status, Pageable pageable)
    {
        Page<Vehicle> page = (status == null)
                ? this.vehicles.findAllByCompanyId(companyId, pageable)
                : this.vehicles.findAllByCompanyIdAndStatus(companyId, status, pageable);
        return PageResponse.from(page.map(VehicleResponse::from));
    }

    @Override
    @Transactional(readOnly = true)
    public VehicleResponse get(Integer companyId, Integer vehicleId)
    {
        return VehicleResponse.from(findOwnVehicle(companyId, vehicleId));
    }

    // ---- Write ----

    @Override
    @Transactional
    public VehicleResponse create(Integer companyId, VehicleRequest request)
    {
        String plate = normalizePlate(request.licencePlate());
        if (this.vehicles.existsByLicencePlate(plate))
        {
            throw new ConflictException("Licence plate " + plate + " is already in use");
        }
        // Use case: the licence level limits the number of vehicles (Oleh's check, 409 if full)
        this.licenceService.checkCanAdd(companyId, LimitType.VEHICLES, this.vehicles.countByCompanyId(companyId));

        VehicleType type = findVehicleType(request.vehicleTypeId());
        Set<LoadType> loads = findLoadTypes(request.loadTypeIds());
        checkRefrigeration(type, loads);

        Vehicle vehicle = new Vehicle(companyId, plate, request.loadCapacityKg(),
                request.yearOfManufacture(), type);
        vehicle.setHomeLocationId(request.homeLocationId());
        vehicle.setLoadTypes(loads);
        return VehicleResponse.from(this.vehicles.save(vehicle));
    }

    @Override
    @Transactional
    public VehicleResponse update(Integer companyId, Integer vehicleId, VehicleRequest request)
    {
        Vehicle vehicle = findOwnVehicle(companyId, vehicleId);

        String plate = normalizePlate(request.licencePlate());
        if (this.vehicles.existsByLicencePlateAndIdNot(plate, vehicleId))
        {
            throw new ConflictException("Licence plate " + plate + " is already in use");
        }

        VehicleType type = findVehicleType(request.vehicleTypeId());
        Set<LoadType> loads = findLoadTypes(request.loadTypeIds());
        checkRefrigeration(type, loads);

        vehicle.setLicencePlate(plate);
        vehicle.setLoadCapacityKg(request.loadCapacityKg());
        vehicle.setYearOfManufacture(request.yearOfManufacture());
        vehicle.setVehicleType(type);
        vehicle.setHomeLocationId(request.homeLocationId());
        vehicle.setLoadTypes(loads);
        return VehicleResponse.from(vehicle); // saved automatically at the end of the transaction
    }

    @Override
    @Transactional
    public VehicleResponse changeStatus(Integer companyId, Integer vehicleId, VehicleStatusRequest request)
    {
        Vehicle vehicle = findOwnVehicle(companyId, vehicleId);
        VehicleStatus newStatus = request.status();

        // Safety rule: after a FAILED maintenance the vehicle may not drive again
        // until a PASSED or REPAIRED record is added (IN_MAINTENANCE / OUT_OF_SERVICE stay allowed)
        boolean mayDrive = newStatus == VehicleStatus.AVAILABLE || newStatus == VehicleStatus.IN_USE;
        if (mayDrive && lastMaintenanceFailed(vehicleId))
        {
            throw new ConflictException("Vehicle " + vehicle.getLicencePlate()
                    + " failed its last maintenance; add a PASSED or REPAIRED record first");
        }

        vehicle.setStatus(newStatus);
        return VehicleResponse.from(vehicle);
    }

    @Override
    @Transactional
    public void delete(Integer companyId, Integer vehicleId)
    {
        Vehicle vehicle = findOwnVehicle(companyId, vehicleId);
        if (vehicle.getStatus() == VehicleStatus.IN_USE)
        {
            throw new ConflictException("Vehicle " + vehicle.getLicencePlate() + " is in use and cannot be deleted");
        }
        // V200 has ON DELETE CASCADE: deleting would also erase the inspection history
        if (this.maintenances.existsByVehicle_Id(vehicleId))
        {
            throw new ConflictException("Vehicle " + vehicle.getLicencePlate()
                    + " has maintenance history and cannot be deleted; set it OUT_OF_SERVICE instead");
        }
        this.vehicles.delete(vehicle);
    }

    // ---- For transport orders (Herbert) ----

    @Override
    @Transactional(readOnly = true)
    public boolean canCarry(Integer companyId, Integer vehicleId, Integer loadTypeId, int weightKg)
    {
        Vehicle vehicle = findOwnVehicle(companyId, vehicleId);
        return vehicle.getStatus() == VehicleStatus.AVAILABLE
                && weightKg <= vehicle.getLoadCapacityKg()
                && vehicle.getLoadTypes().stream().anyMatch(lt -> lt.getId().equals(loadTypeId));
    }

    // ---- Helpers ----

    private Vehicle findOwnVehicle(Integer companyId, Integer vehicleId)
    {
        // Another company's vehicle is "not found" (404), so we never reveal it exists
        return this.vehicles.findByIdAndCompanyId(vehicleId, companyId)
                .orElseThrow(() -> new NotFoundException("Vehicle " + vehicleId + " not found"));
    }

    private boolean lastMaintenanceFailed(Integer vehicleId)
    {
        return this.maintenances.findFirstByVehicle_IdOrderByPerformedOnDescIdDesc(vehicleId)
                .map(m -> m.getResult() == MaintenanceResult.FAILED)
                .orElse(false); // no maintenance yet = nothing failed
    }

    private VehicleType findVehicleType(Integer vehicleTypeId)
    {
        return this.vehicleTypes.findById(vehicleTypeId)
                .orElseThrow(() -> new BadRequestException("vehicleTypeId " + vehicleTypeId + " does not exist"));
    }

    private Set<LoadType> findLoadTypes(Set<Integer> ids)
    {
        List<LoadType> found = this.loadTypes.findAllById(ids);
        if (found.size() != ids.size())
        {
            Set<Integer> missing = new TreeSet<>(ids);
            found.forEach(lt -> missing.remove(lt.getId()));
            throw new BadRequestException("Unknown loadTypeIds: " + missing);
        }
        return new HashSet<>(found);
    }

    private void checkRefrigeration(VehicleType type, Set<LoadType> loads)
    {
        boolean needsCold = loads.stream().anyMatch(lt -> REFRIGERATED.equals(lt.getCode()));
        if (needsCold && !type.hasRefrigeration())
        {
            throw new BadRequestException(
                    "Load type REFRIGERATED needs a vehicle type with refrigeration (e.g. REFRIGERATED_TRUCK)");
        }
    }

    private String normalizePlate(String plate)
    {
        // "ab-123-c " and "AB-123-C" are the same plate
        return plate.trim().toUpperCase(Locale.ROOT);
    }
}