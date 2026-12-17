package com.nhlstenden.fleetmaster.account.repository;

import java.util.Optional;

import com.nhlstenden.fleetmaster.account.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {
    Optional<EmailVerificationToken> findByTokenHash(String tokenHash);
}
