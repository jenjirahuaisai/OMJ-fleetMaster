package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.common.dto.LookupResponse;
import com.nhlstenden.fleetmaster.common.repository.LoadTypeRepository;
import com.nhlstenden.fleetmaster.fleet.repository.MaintenanceTypeRepository;
import com.nhlstenden.fleetmaster.fleet.repository.VehicleTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Read-only reference lists for the client's dropdowns (vehicle types, maintenance types, load types). */
@Service
@Transactional(readOnly = true)
public class FleetLookupService
{
    private final VehicleTypeRepository vehicleTypes;
    private final MaintenanceTypeRepository maintenanceTypes;
    private final LoadTypeRepository loadTypes;

    public FleetLookupService(VehicleTypeRepository vehicleTypes, MaintenanceTypeRepository maintenanceTypes,
                              LoadTypeRepository loadTypes)
    {
        this.vehicleTypes = vehicleTypes;
        this.maintenanceTypes = maintenanceTypes;
        this.loadTypes = loadTypes;
    }

    public List<LookupResponse> vehicleTypes()
    {
        return this.vehicleTypes.findAllByOrderByCodeAsc().stream()
                .map(t -> new LookupResponse(t.getId(), t.getCode(), t.getDescription()))
                .toList();
    }

    public List<LookupResponse> maintenanceTypes()
    {
        return this.maintenanceTypes.findAllByOrderByCodeAsc().stream()
                .map(t -> new LookupResponse(t.getId(), t.getCode(), t.getDescription()))
                .toList();
    }

    public List<LookupResponse> loadTypes()
    {
        return this.loadTypes.findAllByOrderByCodeAsc().stream()
                .map(t -> new LookupResponse(t.getId(), t.getCode(), t.getDescription()))
                .toList();
    }
}