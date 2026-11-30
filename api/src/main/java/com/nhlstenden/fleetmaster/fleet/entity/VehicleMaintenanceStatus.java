package com.nhlstenden.fleetmaster.fleet.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

import java.time.LocalDate;

@Entity
@Immutable
@Table(name = "v_vehicle_maintenance_status")
public class VehicleMaintenanceStatus
{
    @Id
    @Column(name = "vehicle_id")
    private Integer vehicleId;

    @Column(name = "company_id")
    private Integer companyId;

    @Column(name = "licence_plate")
    private String licencePlate;

    @Column(name = "vehicle_type")
    private String vehicleType;

    @Enumerated(EnumType.STRING)
    @Column(name = "vehicle_status")
    private VehicleStatus vehicleStatus;

    @Column(name = "last_maintenance_on")
    private LocalDate lastMaintenanceOn;

    @Column(name = "last_maintenance_type")
    private String lastMaintenanceType;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_maintenance_result")
    private MaintenanceResult lastMaintenanceResult;

    protected VehicleMaintenanceStatus()
    {
        // required by JPA
    }

    public Integer getVehicleId()
    {
        return this.vehicleId;
    }

    public Integer getCompanyId()
    {
        return this.companyId;
    }

    public String getLicencePlate()
    {
        return this.licencePlate;
    }

    public String getVehicleType()
    {
        return this.vehicleType;
    }

    public VehicleStatus getVehicleStatus()
    {
        return this.vehicleStatus;
    }

    public LocalDate getLastMaintenanceOn()
    {
        return this.lastMaintenanceOn;
    }

    public String getLastMaintenanceType()
    {
        return this.lastMaintenanceType;
    }

    public MaintenanceResult getLastMaintenanceResult()
    {
        return this.lastMaintenanceResult;
    }
}
