package com.nhlstenden.fleetmaster.fleet.dto;

import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceResult;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleMaintenanceStatus;
import com.nhlstenden.fleetmaster.fleet.entity.VehicleStatus;

import java.time.LocalDate;

public record VehicleMaintenanceStatusResponse(
        Integer vehicleId,
        String licencePlate,
        String vehicleType,
        VehicleStatus vehicleStatus,
        LocalDate lastMaintenanceOn,
        String lastMaintenanceType,
        MaintenanceResult lastMaintenanceResult
)
{
    public static VehicleMaintenanceStatusResponse from(VehicleMaintenanceStatus s)
    {
        return new VehicleMaintenanceStatusResponse(s.getVehicleId(), s.getLicencePlate(), s.getVehicleType(),
                s.getVehicleStatus(), s.getLastMaintenanceOn(), s.getLastMaintenanceType(),
                s.getLastMaintenanceResult());
    }
}