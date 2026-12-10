package com.nhlstenden.fleetmaster.billing.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

import com.nhlstenden.fleetmaster.billing.entity.CompanyInvitation;

// What the API returns about an invitation. The id is needed to accept it; no company ids.
public record InvitationResponse(
        Integer id,
        String invitingCompanyName,
        String invitedEmail,
        String invitedCompanyName,
        LocalDateTime sentAt,
        LocalDateTime acceptedAt,
        LocalDate validUntil,
        String status)
{
    public static InvitationResponse from(CompanyInvitation invitation)
    {
        return new InvitationResponse(
                invitation.getId(), invitation.getInvitingCompanyName(), invitation.getInvitedEmail(),
                invitation.getInvitedCompanyName(), invitation.getSentAt(), invitation.getAcceptedAt(),
                invitation.getValidUntil(), invitation.getStatus());
    }
}
