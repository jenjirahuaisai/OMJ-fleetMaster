package com.nhlstenden.fleetmaster.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fleetmaster.security")
public record SecurityProperties(
        String jwtSecret,
        String jwtIssuer,
        long accessTokenMinutes,
        long verificationTokenHours,
        int maxLoginAttempts,
        long loginBlockMinutes) {
}
