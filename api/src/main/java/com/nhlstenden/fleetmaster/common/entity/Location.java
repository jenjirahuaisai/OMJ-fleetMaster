package com.nhlstenden.fleetmaster.common.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

/** A home base or warehouse of a company (table location, V2). Read-only for the API (SELECT only, V302). */
@Entity
@Immutable
@Table(name = "location")
public class Location
{
    @Id
    @Column(name = "location_id")
    private Integer id;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Column(name = "company_id", nullable = false)
    private Integer companyId;

    protected Location()
    {
        // required by JPA
    }

    public Integer getId()
    {
        return this.id;
    }

    public String getName()
    {
        return this.name;
    }

    public Integer getCompanyId()
    {
        return this.companyId;
    }
}