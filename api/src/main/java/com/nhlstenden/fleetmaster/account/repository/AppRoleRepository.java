package com.nhlstenden.fleetmaster.account.repository;

import java.util.Optional;

import com.nhlstenden.fleetmaster.account.entity.AppRole;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppRoleRepository extends JpaRepository<AppRole, Integer> {
    Optional<AppRole> findByCode(String code);
}
