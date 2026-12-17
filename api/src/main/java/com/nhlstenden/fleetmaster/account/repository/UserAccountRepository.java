package com.nhlstenden.fleetmaster.account.repository;

import java.util.Optional;

import com.nhlstenden.fleetmaster.account.entity.UserAccount;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAccountRepository extends JpaRepository<UserAccount, Integer> {
    Optional<UserAccount> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
}
