package com.nhlstenden.fleetmaster.billing.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.repository.Repository;

import com.nhlstenden.fleetmaster.billing.entity.CompanyInvitation;

// Read-only (Repository, not JpaRepository): changes go through InvitationProcedures.
public interface CompanyInvitationRepository extends Repository<CompanyInvitation, Integer>
{
    Optional<CompanyInvitation> findById(Integer invitationId);

    // Invitations my company sent, newest first
    List<CompanyInvitation> findByInvitingCompanyIdOrderBySentAtDesc(Integer invitingCompanyId);

    // Invitations sent to my administrator's email address, newest first
    List<CompanyInvitation> findByInvitedEmailOrderBySentAtDesc(String invitedEmail);

    // The invitation just created (company + address is UNIQUE, V400)
    Optional<CompanyInvitation> findByInvitingCompanyIdAndInvitedEmail(Integer invitingCompanyId, String invitedEmail);

    // The invitation this company accepted (at most one, see V406), e.g. with status ACCEPTED
    Optional<CompanyInvitation> findFirstByInvitedCompanyIdAndStatus(Integer invitedCompanyId, String status);
}
