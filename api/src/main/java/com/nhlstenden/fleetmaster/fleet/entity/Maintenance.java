package com.nhlstenden.fleetmaster.fleet.entity;

import jakarta.persistence.*;

import java.time.LocalDate;

@Entity
@Table(name = "maintenance")
public class Maintenance
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "maintenance_id")
    private Integer id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "maintenance_type_id", nullable = false)
    private MaintenanceType maintenanceType;

    @Column(name = "performed_on", nullable = false)
    private LocalDate performedOn;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 20)
    private MaintenanceResult result;

    @Column(name = "notes", length = 500)
    private String notes;

    protected Maintenance()
    {
        // required by JPA
    }

    public Maintenance(Vehicle vehicle, MaintenanceType maintenanceType,
                       LocalDate performedOn, MaintenanceResult result, String notes)
    {
        this.vehicle = vehicle;
        this.maintenanceType = maintenanceType;
        this.performedOn = performedOn;
        this.result = result;
        this.notes = notes;
    }

    public Integer getId()
    {
        return this.id;
    }

    public Vehicle getVehicle()
    {
        return this.vehicle;
    }

    public MaintenanceType getMaintenanceType()
    {
        return this.maintenanceType;
    }

    public LocalDate getPerformedOn()
    {
        return this.performedOn;
    }

    public MaintenanceResult getResult()
    {
        return this.result;
    }

    public String getNotes()
    {
        return this.notes;
    }

    public void setMaintenanceType(MaintenanceType maintenanceType)
    {
        this.maintenanceType = maintenanceType;
    }

    public void setPerformedOn(LocalDate performedOn)
    {
        this.performedOn = performedOn;
    }

    public void setResult(MaintenanceResult result)
    {
        this.result = result;
    }

    public void setNotes(String notes)
    {
        this.notes = notes;
    }
}
