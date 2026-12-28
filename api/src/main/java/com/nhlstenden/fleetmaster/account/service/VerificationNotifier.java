package com.nhlstenden.fleetmaster.account.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Development notifier. Replace this component with an email provider in production.
 */
@Component
public class VerificationNotifier
{
    private static final Logger log = LoggerFactory.getLogger(VerificationNotifier.class);

    public void send(String email, String rawToken)
    {
        String link = UriComponentsBuilder.fromUriString("http://localhost:8081/api/v1/auth/verify")
                .queryParam("token", rawToken)
                .build().toUriString();
        log.info("FleetMaster verification link for {}: {}", email, link);
    }
}
