package com.nhlstenden.fleetmaster.account.repository;

import com.nhlstenden.fleetmaster.account.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long>
{
    Optional<EmailVerificationToken> findByTokenHash(String tokenHash);
}
