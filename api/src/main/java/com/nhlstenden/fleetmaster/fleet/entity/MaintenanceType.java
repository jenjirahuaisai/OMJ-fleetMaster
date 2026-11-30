package com.nhlstenden.fleetmaster.fleet.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "maintenance_type")
public class MaintenanceType
{
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "maintenance_type_id")
    private Integer id;

    @Column(name = "code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "description", nullable = false)
    private String description;

    protected MaintenanceType()
    {
        // required by JPA
    }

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
}
