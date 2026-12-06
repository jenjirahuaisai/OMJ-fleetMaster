package com.nhlstenden.fleetmaster.billing.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;

// What the API returns about a licence (JSON or XML). No internal ids.
public record LicenceResponse(
        String levelCode,
        String levelName,
        BigDecimal monthlyPrice,
        int maxVehicles,
        int maxDrivers,
        int maxActiveOrders,
        LocalDate startDate,
        LocalDate endDate,
        boolean trial,
        BigDecimal discountPercentage,
        LocalDate discountValidTo)
{
    public static LicenceResponse from(ActiveLicence licence)
    {
        return new LicenceResponse(
                licence.getLevelCode(), licence.getLevelName(), licence.getMonthlyPrice(),
                licence.getMaxVehicles(), licence.getMaxDrivers(), licence.getMaxActiveOrders(),
                licence.getStartDate(), licence.getEndDate(), licence.isTrial(),
                licence.getDiscountPercentage(), licence.getDiscountValidTo());
    }
}
