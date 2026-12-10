package com.nhlstenden.fleetmaster.billing.dto;

import java.math.BigDecimal;

import com.nhlstenden.fleetmaster.billing.entity.LicenceLevel;

// One level of the price list (JSON or XML)
public record LicenceLevelResponse(
        String code,
        String name,
        BigDecimal monthlyPrice,
        int maxVehicles,
        int maxDrivers,
        int maxActiveOrders)
{
    public static LicenceLevelResponse from(LicenceLevel level)
    {
        return new LicenceLevelResponse(level.getCode(), level.getName(), level.getMonthlyPrice(),
                level.getMaxVehicles(), level.getMaxDrivers(), level.getMaxActiveOrders());
    }
}
