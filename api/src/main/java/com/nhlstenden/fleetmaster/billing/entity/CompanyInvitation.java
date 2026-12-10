package com.nhlstenden.fleetmaster.billing.entity;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.hibernate.annotations.Immutable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * An invitation from one company to a new organisation, read from the view
 * v_api_company_invitation (V406). Invitations lead to discounts (billing), so the API only
 * reads this view (@Immutable) and changes invitations only through stored procedures.
 */
@Entity
@Immutable
@Table(name = "v_api_company_invitation")
public class CompanyInvitation
{
    @Id
    @Column(name = "invitation_id")
    private Integer id;

    @Column(name = "inviting_company_id")
    private Integer invitingCompanyId;

    @Column(name = "inviting_company_name")
    private String invitingCompanyName;

    @Column(name = "invited_email")
    private String invitedEmail;

    @Column(name = "invited_company_id")
    private Integer invitedCompanyId;

    @Column(name = "invited_company_name")
    private String invitedCompanyName;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @Column(name = "accepted_at")
    private LocalDateTime acceptedAt;

    @Column(name = "valid_until")
    private LocalDate validUntil;

    // Effective status: the view shows a SENT invitation past valid_until as EXPIRED
    @Column(name = "status")
    private String status;

    protected CompanyInvitation()
    {
        // required by JPA
    }

    // Used by tests; the application only reads invitations from the view.
    public CompanyInvitation(Integer id, Integer invitingCompanyId, String invitingCompanyName,
                             String invitedEmail, Integer invitedCompanyId, String invitedCompanyName,
                             LocalDateTime sentAt, LocalDateTime acceptedAt, LocalDate validUntil, String status)
    {
        this.id = id;
        this.invitingCompanyId = invitingCompanyId;
        this.invitingCompanyName = invitingCompanyName;
        this.invitedEmail = invitedEmail;
        this.invitedCompanyId = invitedCompanyId;
        this.invitedCompanyName = invitedCompanyName;
        this.sentAt = sentAt;
        this.acceptedAt = acceptedAt;
        this.validUntil = validUntil;
        this.status = status;
    }

    public Integer getId()
    {
        return this.id;
    }

    public Integer getInvitingCompanyId()
    {
        return this.invitingCompanyId;
    }

    public String getInvitingCompanyName()
    {
        return this.invitingCompanyName;
    }

    public String getInvitedEmail()
    {
        return this.invitedEmail;
    }

    public Integer getInvitedCompanyId()
    {
        return this.invitedCompanyId;
    }

    public String getInvitedCompanyName()
    {
        return this.invitedCompanyName;
    }

    public LocalDateTime getSentAt()
    {
        return this.sentAt;
    }

    public LocalDateTime getAcceptedAt()
    {
        return this.acceptedAt;
    }

    public LocalDate getValidUntil()
    {
        return this.validUntil;
    }

    public String getStatus()
    {
        return this.status;
    }
}
