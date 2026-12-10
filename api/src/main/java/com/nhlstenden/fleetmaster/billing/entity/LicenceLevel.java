package com.nhlstenden.fleetmaster.billing.entity;

import java.math.BigDecimal;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A licence level from the price list, read from the view v_api_licence_level (V407). */
@Entity
@Immutable
@Table(name = "v_api_licence_level")
public class LicenceLevel
{
    @Id
    @Column(name = "code")
    private String code;

    @Column(name = "name")
    private String name;

    @Column(name = "monthly_price")
    private BigDecimal monthlyPrice;

    @Column(name = "max_vehicles")
    private int maxVehicles;

    @Column(name = "max_drivers")
    private int maxDrivers;

    @Column(name = "max_active_orders")
    private int maxActiveOrders;

    protected LicenceLevel()
    {
        // required by JPA
    }

    // Used by tests; the application only reads levels from the view.
    public LicenceLevel(String code, String name, BigDecimal monthlyPrice,
                        int maxVehicles, int maxDrivers, int maxActiveOrders)
    {
        this.code = code;
        this.name = name;
        this.monthlyPrice = monthlyPrice;
        this.maxVehicles = maxVehicles;
        this.maxDrivers = maxDrivers;
        this.maxActiveOrders = maxActiveOrders;
    }

    public String getCode()
    {
        return this.code;
    }

    public String getName()
    {
        return this.name;
    }

    public BigDecimal getMonthlyPrice()
    {
        return this.monthlyPrice;
    }

    public int getMaxVehicles()
    {
        return this.maxVehicles;
    }

    public int getMaxDrivers()
    {
        return this.maxDrivers;
    }

    public int getMaxActiveOrders()
    {
        return this.maxActiveOrders;
    }
}
