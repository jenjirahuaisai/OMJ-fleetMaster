package com.nhlstenden.fleetmaster.fleet.controller;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.common.security.CurrentUser;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceRequest;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleMaintenanceStatusResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleRequest;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleStatusRequest;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.service.MaintenanceService;
import com.nhlstenden.fleetmaster.fleet.service.VehicleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;

@RestController
@RequestMapping(value = "/api/v1/vehicles",
        produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
@Tag(name = "Vehicles", description = "Fleet: vehicles and their maintenance")
public class VehicleController
{
    private static final String READ = "hasAnyRole('PLANNER', 'WAREHOUSE')";
    private static final String WRITE = "hasRole('PLANNER')";

    private final VehicleService vehicleService;
    private final MaintenanceService maintenanceService;

    public VehicleController(VehicleService vehicleService, MaintenanceService maintenanceService)
    {
        this.vehicleService = vehicleService;
        this.maintenanceService = maintenanceService;
    }

    // ---- Vehicles ----

    @GetMapping
    @PreAuthorize(READ)
    @Operation(summary = "List the company's vehicles (paged, optional status filter)")
    public PageResponse<VehicleResponse> list(@AuthenticationPrincipal Jwt jwt,
                                              @RequestParam(required = false) VehicleStatus status,
                                              @PageableDefault(size = 20, sort = "licencePlate") Pageable pageable)
    {
        return this.vehicleService.list(CurrentUser.companyId(jwt), status, pageable);
    }

    @GetMapping("/{id}")
    @PreAuthorize(READ)
    @Operation(summary = "Get one vehicle")
    public VehicleResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        return this.vehicleService.get(CurrentUser.companyId(jwt), id);
    }

    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(WRITE)
    @Operation(summary = "Add a vehicle (checks licence limit, unique plate, load types)")
    public ResponseEntity<VehicleResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody VehicleRequest request)
    {
        VehicleResponse created = this.vehicleService.create(CurrentUser.companyId(jwt), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping(value = "/{id}", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(WRITE)
    @Operation(summary = "Update a vehicle")
    public VehicleResponse update(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id,
                                  @Valid @RequestBody VehicleRequest request)
    {
        return this.vehicleService.update(CurrentUser.companyId(jwt), id, request);
    }

    @PatchMapping(value = "/{id}/status", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(WRITE)
    @Operation(summary = "Change the vehicle status (AVAILABLE, IN_USE, IN_MAINTENANCE, OUT_OF_SERVICE)")
    public VehicleResponse changeStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id,
                                        @Valid @RequestBody VehicleStatusRequest request)
    {
        return this.vehicleService.changeStatus(CurrentUser.companyId(jwt), id, request);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize(WRITE)
    @Operation(summary = "Delete a vehicle (not while IN_USE)")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id)
    {
        this.vehicleService.delete(CurrentUser.companyId(jwt), id);
        return ResponseEntity.noContent().build();
    }

    // ---- Maintenance ----

    @GetMapping("/{id}/maintenance")
    @PreAuthorize(READ)
    @Operation(summary = "Maintenance history of a vehicle (newest first, paged)")
    public PageResponse<MaintenanceResponse> history(@AuthenticationPrincipal Jwt jwt, @PathVariable Integer id,
                                                     @PageableDefault(size = 20) Pageable pageable)
    {
        return this.maintenanceService.history(CurrentUser.companyId(jwt), id, pageable);
    }

    @PostMapping(value = "/{id}/maintenance", consumes = {MediaType.APPLICATION_JSON_VALUE, MediaType.APPLICATION_XML_VALUE})
    @PreAuthorize(WRITE)
    @Operation(summary = "Record a maintenance (FAILED sets the vehicle OUT_OF_SERVICE)")
    public ResponseEntity<MaintenanceResponse> addMaintenance(@AuthenticationPrincipal Jwt jwt,
                                                              @PathVariable Integer id,
                                                              @Valid @RequestBody MaintenanceRequest request)
    {
        MaintenanceResponse created = this.maintenanceService.add(CurrentUser.companyId(jwt), id, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/maintenance-status")
    @PreAuthorize(READ)
    @Operation(summary = "Last maintenance per vehicle (overview)")
    public PageResponse<VehicleMaintenanceStatusResponse> maintenanceStatus(@AuthenticationPrincipal Jwt jwt,
                                                                            @PageableDefault(size = 20) Pageable pageable)
    {
        return this.maintenanceService.statusOverview(CurrentUser.companyId(jwt), pageable);
    }
}