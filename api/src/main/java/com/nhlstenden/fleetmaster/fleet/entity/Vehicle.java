package com.nhlstenden.fleetmaster.fleet.entity;

import com.nhlstenden.fleetmaster.common.entity.LoadType;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "vehicle")
public class Vehicle
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vehicle_id")
    private Integer id;

    @Column(name = "licence_plate", nullable = false, unique = true, length = 15)
    private String licencePlate;

    @Column(name = "load_capacity_kg", nullable = false)
    private int loadCapacityKg;

    @Column(name = "year_of_manufacture", nullable = false)
    private int yearOfManufacture;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private VehicleStatus status = VehicleStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_type_id", nullable = false)
    private VehicleType vehicleType;

    @Column(name = "company_id", nullable = false)
    private Integer companyId;

    @Column(name = "home_location_id")
    private Integer homeLocationId;

    @BatchSize(size = 50)
    @ManyToMany
    @JoinTable(
            name = "vehicle_load_type",
            joinColumns = @JoinColumn(name = "vehicle_id"),
            inverseJoinColumns = @JoinColumn(name = "load_type_id"))
    private Set<LoadType> loadTypes = new HashSet<>();

    protected Vehicle()
    {
        // required by JPA
    }

    public Vehicle(Integer companyId, String licencePlate, int loadCapacityKg,
                   int yearOfManufacture, VehicleType vehicleType)
    {
        this.companyId = companyId;
        this.licencePlate = licencePlate;
        this.loadCapacityKg = loadCapacityKg;
        this.yearOfManufacture = yearOfManufacture;
        this.vehicleType = vehicleType;
    }

    // ---- Getters ----

    public Integer getId()
    {
        return this.id;
    }

    public String getLicencePlate()
    {
        return this.licencePlate;
    }

    public int getLoadCapacityKg()
    {
        return this.loadCapacityKg;
    }

    public int getYearOfManufacture()
    {
        return this.yearOfManufacture;
    }

    public VehicleStatus getStatus()
    {
        return this.status;
    }

    public VehicleType getVehicleType()
    {
        return this.vehicleType;
    }

    public Integer getCompanyId()
    {
        return this.companyId;
    }

    public Integer getHomeLocationId()
    {
        return this.homeLocationId;
    }

    public Set<LoadType> getLoadTypes()
    {
        return Collections.unmodifiableSet(this.loadTypes);
    }

    // ---- Setters (no setId / setCompanyId: a vehicle never moves to another company) ----

    public void setLicencePlate(String licencePlate)
    {
        this.licencePlate = licencePlate;
    }

    public void setLoadCapacityKg(int loadCapacityKg)
    {
        this.loadCapacityKg = loadCapacityKg;
    }

    public void setYearOfManufacture(int yearOfManufacture)
    {
        this.yearOfManufacture = yearOfManufacture;
    }

    public void setStatus(VehicleStatus status)
    {
        this.status = status;
    }

    public void setVehicleType(VehicleType vehicleType)
    {
        this.vehicleType = vehicleType;
    }

    public void setHomeLocationId(Integer homeLocationId)
    {
        this.homeLocationId = homeLocationId;
    }

    public void setLoadTypes(Set<LoadType> newLoadTypes)
    {
        // keep the same Set instance so Hibernate only updates the changed rows
        this.loadTypes.clear();
        this.loadTypes.addAll(newLoadTypes);
    }
}