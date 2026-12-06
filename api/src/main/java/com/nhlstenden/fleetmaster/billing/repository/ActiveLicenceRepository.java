package com.nhlstenden.fleetmaster.billing.repository;

import java.util.Optional;

import org.springframework.data.repository.Repository;

import com.nhlstenden.fleetmaster.billing.entity.ActiveLicence;

// Read-only: extends Repository (not JpaRepository), so there is no save() or delete().
public interface ActiveLicenceRepository extends Repository<ActiveLicence, Integer>
{
    Optional<ActiveLicence> findById(Integer companyId);
}
