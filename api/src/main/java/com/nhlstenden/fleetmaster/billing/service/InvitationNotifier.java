package com.nhlstenden.fleetmaster.billing.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Development notifier, like VerificationNotifier: writes the invitation to the API log. */
@Component
public class InvitationNotifier
{
    private static final Logger log = LoggerFactory.getLogger(InvitationNotifier.class);

    public void send(String email, String invitingCompanyName)
    {
        log.info("FleetMaster invitation for {} from {}: register at http://localhost:3000, "
                + "then accept it with POST /api/v1/invitations/{id}/accept", email, invitingCompanyName);
    }
}
