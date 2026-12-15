package com.nhlstenden.fleetmaster.common.repository;

import com.nhlstenden.fleetmaster.common.entity.Location;
import org.springframework.data.repository.Repository;

public interface LocationRepository extends Repository<Location, Integer>
{
    // A company may only use its own warehouses
    boolean existsByIdAndCompanyId(Integer id, Integer companyId);
}