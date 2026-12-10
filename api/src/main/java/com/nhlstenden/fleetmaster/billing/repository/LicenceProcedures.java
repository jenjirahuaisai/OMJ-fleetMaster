package com.nhlstenden.fleetmaster.billing.repository;

import java.math.BigDecimal;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Calls the licence stored procedures. Licence data is financial: the API writes it ONLY
 * through these procedures (EXECUTE right), never with INSERT/UPDATE on the tables.
 * A broken rule (SIGNAL in the procedure) becomes a 409 with the procedure's message.
 *
 * JdbcTemplate uses the same database connection as the running Spring transaction, if any.
 */
@Repository
public class LicenceProcedures
{
    private final JdbcTemplate jdbcTemplate;

    public LicenceProcedures(JdbcTemplate jdbcTemplate)
    {
        this.jdbcTemplate = jdbcTemplate;
    }

    /** sp_start_trial (V405): 90-day BASIC trial. Has no own transaction, joins the caller's. */
    public void startTrial(Integer companyId)
    {
        ProcedureCalls.call(this.jdbcTemplate, "CALL sp_start_trial(?)", companyId);
    }

    /** sp_change_licence_level (V407): OWN transaction, so call it outside @Transactional. */
    public void changeLevel(Integer companyId, String levelCode)
    {
        ProcedureCalls.call(this.jdbcTemplate, "CALL sp_change_licence_level(?, ?)", companyId, levelCode);
    }

    /**
     * sp_activate_invitation_discount (V402): discount for both companies, OWN transaction,
     * so call it outside @Transactional. The OUT parameter goes into a session variable;
     * we don't need its value (the licence view shows the discount).
     */
    public void activateInvitationDiscount(Integer invitationId, BigDecimal percentage, int months)
    {
        ProcedureCalls.call(this.jdbcTemplate, "CALL sp_activate_invitation_discount(?, ?, ?, @discounts_granted)",
                invitationId, percentage, months);
    }
}
