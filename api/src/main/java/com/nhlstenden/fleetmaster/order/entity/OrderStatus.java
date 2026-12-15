package com.nhlstenden.fleetmaster.order.entity;

import java.util.EnumSet;
import java.util.Set;

// Same values as CHECK chk_order_status in V300
public enum OrderStatus
{
    PLANNED,      // created, no vehicle/driver yet
    ASSIGNED,     // vehicle and driver chosen, not left yet
    IN_TRANSIT,   // driver recorded DEPARTURE (set by trigger V301)
    COMPLETED,    // driver recorded ARRIVAL (set by trigger V301)
    CANCELLED;    // cancelled by the planner, kept as history

    /** Orders that count towards the licence limit "active orders". */
    public static final Set<OrderStatus> ACTIVE = EnumSet.of(PLANNED, ASSIGNED, IN_TRANSIT);

    /** The planner may still change or cancel the order. */
    public boolean isChangeable()
    {
        return this == PLANNED || this == ASSIGNED;
    }
}
