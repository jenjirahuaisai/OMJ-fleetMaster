package com.nhlstenden.fleetmaster.account.repository;

import com.nhlstenden.fleetmaster.account.entity.AppRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AppRoleRepository extends JpaRepository<AppRole, Integer>
{
    Optional<AppRole> findByCode(String code);
}
