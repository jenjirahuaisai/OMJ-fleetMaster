package com.nhlstenden.fleetmaster.billing.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.nhlstenden.fleetmaster.billing.dto.InvitationResponse;
import com.nhlstenden.fleetmaster.billing.entity.CompanyInvitation;
import com.nhlstenden.fleetmaster.billing.repository.CompanyInvitationRepository;
import com.nhlstenden.fleetmaster.billing.repository.InvitationProcedures;
import com.nhlstenden.fleetmaster.common.exception.NotFoundException;

@Service
public class InvitationServiceImpl implements InvitationService
{
    private final CompanyInvitationRepository invitations;
    private final InvitationProcedures invitationProcedures;
    private final InvitationNotifier notifier;

    public InvitationServiceImpl(CompanyInvitationRepository invitations,
                                 InvitationProcedures invitationProcedures,
                                 InvitationNotifier notifier)
    {
        this.invitations = invitations;
        this.invitationProcedures = invitationProcedures;
        this.notifier = notifier;
    }

    @Override
    @Transactional // procedure + reading the new row back in one transaction
    public InvitationResponse send(Integer companyId, String email)
    {
        String normalized = normalize(email);
        this.invitationProcedures.send(companyId, normalized);

        CompanyInvitation created = this.invitations
                .findByInvitingCompanyIdAndInvitedEmail(companyId, normalized)
                .orElseThrow(() -> new IllegalStateException("Invitation was not stored"));
        this.notifier.send(normalized, created.getInvitingCompanyName());
        return InvitationResponse.from(created);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitationResponse> sent(Integer companyId)
    {
        return this.invitations.findByInvitingCompanyIdOrderBySentAtDesc(companyId).stream()
                .map(InvitationResponse::from)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<InvitationResponse> received(String adminEmail)
    {
        return this.invitations.findByInvitedEmailOrderBySentAtDesc(normalize(adminEmail)).stream()
                .map(InvitationResponse::from)
                .toList();
    }

    @Override
    @Transactional // the procedure's FOR UPDATE locks are held until this commits
    public InvitationResponse accept(Integer invitationId, Integer companyId, String adminEmail)
    {
        String normalized = normalize(adminEmail);

        // Only the addressee may see (and accept) an invitation: anyone else gets 404, not 403,
        // so ids of other companies' invitations reveal nothing.
        this.invitations.findById(invitationId)
                .filter(invitation -> invitation.getInvitedEmail().equals(normalized))
                .orElseThrow(() -> new NotFoundException("Invitation not found"));

        // The procedure checks everything again under a lock (status, expiry, one per company)
        this.invitationProcedures.accept(invitationId, companyId, normalized);

        return this.invitations.findById(invitationId)
                .map(InvitationResponse::from)
                .orElseThrow(() -> new NotFoundException("Invitation not found"));
    }

    private static String normalize(String email)
    {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
