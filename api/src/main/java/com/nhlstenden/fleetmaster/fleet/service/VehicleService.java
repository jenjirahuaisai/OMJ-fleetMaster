package com.nhlstenden.fleetmaster.fleet.service;

import com.nhlstenden.fleetmaster.common.dto.PageResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleRequest;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleResponse;
import com.nhlstenden.fleetmaster.fleet.dto.VehicleStatusRequest;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import org.springframework.data.domain.Pageable;

/**
 * What Fleet can do with vehicles. Every method gets the companyId from the JWT,
 * so a company only ever sees and changes its own vehicles.
 */
public interface VehicleService
{
    PageResponse<VehicleResponse> list(Integer companyId, VehicleStatus status, Pageable pageable);

    VehicleResponse get(Integer companyId, Integer vehicleId);

    VehicleResponse create(Integer companyId, VehicleRequest request);

    VehicleResponse update(Integer companyId, Integer vehicleId, VehicleRequest request);

    VehicleResponse changeStatus(Integer companyId, Integer vehicleId, VehicleStatusRequest request);

    void delete(Integer companyId, Integer vehicleId);

    /** For transport orders: is this vehicle available and able to carry this load? */
    boolean canCarry(Integer companyId, Integer vehicleId, Integer loadTypeId, int weightKg);
}