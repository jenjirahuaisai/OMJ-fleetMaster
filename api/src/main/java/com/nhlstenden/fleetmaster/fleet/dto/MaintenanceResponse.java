package com.nhlstenden.fleetmaster.fleet.dto;

import com.nhlstenden.fleetmaster.common.dto.LookupResponse;
import com.nhlstenden.fleetmaster.fleet.entity.Maintenance;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceResult;
import com.nhlstenden.fleetmaster.fleet.entity.MaintenanceType;

import java.time.LocalDate;

public record MaintenanceResponse(
        Integer id,
        Integer vehicleId,
        LookupResponse maintenanceType,
        LocalDate performedOn,
        MaintenanceResult result,
        String notes
)
{
    public static MaintenanceResponse from(Maintenance maintenance)
    {
        MaintenanceType type = maintenance.getMaintenanceType();

        return new MaintenanceResponse(
                maintenance.getId(),
                maintenance.getVehicle().getId(),
                new LookupResponse(type.getId(), type.getCode(), type.getDescription()),
                maintenance.getPerformedOn(),
                maintenance.getResult(),
                maintenance.getNotes());
    }
}