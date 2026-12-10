package com.nhlstenden.fleetmaster.billing.repository;

import java.util.List;

import org.springframework.data.repository.Repository;

import com.nhlstenden.fleetmaster.billing.entity.LicenceLevel;

// Read-only price list
public interface LicenceLevelRepository extends Repository<LicenceLevel, String>
{
    List<LicenceLevel> findAllByOrderByMonthlyPriceAsc();
}
