package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceRequest;
import com.nhlstenden.fleetmaster.fleet.dto.MaintenanceResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleMaintenanceStatusResponse;
import org.springframework.data.domain.Pageable;

public interface MaintenanceService
{
    PageResponse<MaintenanceResponse> history(Integer companyId, Integer vehicleId, Pageable pageable);

    MaintenanceResponse add(Integer companyId, Integer vehicleId, MaintenanceRequest request);

    /** Last maintenance per vehicle (from the view), for the planner's overview. */
    PageResponse<VehicleMaintenanceStatusResponse> statusOverview(Integer companyId, Pageable pageable);
}