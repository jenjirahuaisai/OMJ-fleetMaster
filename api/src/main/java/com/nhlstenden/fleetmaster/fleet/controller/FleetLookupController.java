package com.nhlstenden.fleetmaster.fleet.controller;

import com.nhlstenden.fleetmaster.common.dto.LookupResponse;
import com.nhlstenden.fleetmaster.fleet.service.FleetLookupService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Dropdown lists for the client. Any logged-in user may read them (reference data, read-only). */
@RestController
@RequestMapping(value = "/api/v1/lookups",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Lookups", description = "Reference lists: vehicle types, maintenance types, load types")
public class FleetLookupController
{
    private final FleetLookupService lookups;

    public FleetLookupController(FleetLookupService lookups)
    {
        this.lookups = lookups;
    }

    @GetMapping("/vehicle-types")
    @Operation(summary = "All vehicle types")
    public List<LookupResponse> vehicleTypes()
    {
        return this.lookups.vehicleTypes();
    }

    @GetMapping("/maintenance-types")
    @Operation(summary = "All maintenance types")
    public List<LookupResponse> maintenanceTypes()
    {
        return this.lookups.maintenanceTypes();
    }

    @GetMapping("/load-types")
    @Operation(summary = "All load types")
    public List<LookupResponse> loadTypes()
    {
        return this.lookups.loadTypes();
    }
}