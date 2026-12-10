package com.nhlstenden.fleetmaster.billing.service;

import java.util.List;

import com.nhlstenden.fleetmaster.billing.dto.InvitationResponse;

/**
 * Invitations between companies (use case: invite another organisation; both get a discount
 * once the invited company activates a paid licence). The company and email always come from
 * the JWT of the company administrator, never from the request.
 */
public interface InvitationService
{
    /** Invites a new organisation by email. 409 when a rule is broken (see V406). */
    InvitationResponse send(Integer companyId, String email);

    /** Invitations this company has sent, newest first. */
    List<InvitationResponse> sent(Integer companyId);

    /** Invitations sent to this administrator's email address, newest first. */
    List<InvitationResponse> received(String adminEmail);

    /** The invited (new) company accepts. 404 when the invitation is not for this email address. */
    InvitationResponse accept(Integer invitationId, Integer companyId, String adminEmail);
}
