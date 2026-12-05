package com.nhlstenden.fleetmaster.fleet.dto;

import com.nhlstenden.fleetmaster.common.dto.LookupResponse;
import com.nhlstenden.fleetmaster.fleet.entity.Vehicle;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleType;

import java.util.Comparator;
import java.util.List;

public record VehicleResponse(
        Integer id,
        String licencePlate,
        int loadCapacityKg,
        int yearOfManufacture,
        VehicleStatus status,
        LookupResponse vehicleType,
        boolean refrigerated,
        Integer homeLocationId,
        List<LookupResponse> loadTypes
)
{
    public static VehicleResponse from(Vehicle vehicle)
    {
        VehicleType type = vehicle.getVehicleType();

        List<LookupResponse> loadTypes = vehicle.getLoadTypes().stream()
                .map(lt -> new LookupResponse(lt.getId(), lt.getCode(), lt.getDescription()))
                .sorted(Comparator.comparing(LookupResponse::code))
                .toList();

        return new VehicleResponse(
                vehicle.getId(),
                vehicle.getLicencePlate(),
                vehicle.getLoadCapacityKg(),
                vehicle.getYearOfManufacture(),
                vehicle.getStatus(),
                new LookupResponse(type.getId(), type.getCode(), type.getDescription()),
                type.hasRefrigeration(),
                vehicle.getHomeLocationId(),
                loadTypes);
    }
}