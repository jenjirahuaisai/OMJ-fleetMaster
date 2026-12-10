package com.nhlstenden.fleetmaster.billing.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Calls the invitation stored procedures (V406). The API has only EXECUTE on them and no
 * rights on the table company_invitation. JdbcTemplate uses the connection of the running
 * Spring transaction, so a procedure is part of the caller's @Transactional method.
 * A broken rule (SIGNAL in the procedure) becomes a 409 with the procedure's message.
 */
@Repository
public class InvitationProcedures
{
    private final JdbcTemplate jdbcTemplate;

    public InvitationProcedures(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** sp_send_invitation: checks the rules and stores the invitation (valid 30 days). */
    public void send(Integer invitingCompanyId, String invitedEmail)
    {
        ProcedureCalls.call(this.jdbcTemplate, "CALL sp_send_invitation(?, ?)", invitingCompanyId, invitedEmail);
    }

    /** sp_accept_invitation: links the invited company to the invitation (status ACCEPTED). */
    public void accept(Integer invitationId, Integer companyId, String adminEmail)
    {
        ProcedureCalls.call(this.jdbcTemplate, "CALL sp_accept_invitation(?, ?, ?)", invitationId, companyId, adminEmail);
    }
}
