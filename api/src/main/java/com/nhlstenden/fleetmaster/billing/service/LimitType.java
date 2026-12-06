package com.nhlstenden.fleetmaster.billing.service;

import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;

// The three things a licence level limits (use case: vehicles, drivers and transport orders).
public enum LimitType
{
    VEHICLES("vehicles"),
    DRIVERS("drivers"),
    ACTIVE_ORDERS("active transport orders");

    private final String label;

    LimitType(String label)
    {
        this.label = label;
    }

    public String label()
    {
        return this.label;
    }

    public int maxFor(ActiveLicence licence)
    {
        return switch (this)
        {
            case VEHICLES -> licence.getMaxVehicles();
            case DRIVERS -> licence.getMaxDrivers();
            case ACTIVE_ORDERS -> licence.getMaxActiveOrders();
        };
    }
}
