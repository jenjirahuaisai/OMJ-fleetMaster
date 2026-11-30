package com.nhlstenden.fleetmaster.fleet.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "vehicle_type")
public class VehicleType
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "vehicle_type_id")
    private Integer id;

    @Column(name = "code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "has_refrigeration", nullable = false)
    private boolean hasRefrigeration;

    public Integer getId()
    {
        return this.id;
    }

    public String getCode()
    {
        return this.code;
    }

    public String getDescription()
    {
        return this.description;
    }

    public boolean hasRefrigeration()
    {
        return this.hasRefrigeration;
    }

    protected VehicleType()
    {
        // required by JPA
    }
}