package com.nhlstenden.fleetmaster.billing.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Calls the licence stored procedures. Licence data is financial: the API writes it ONLY
 * through these procedures (EXECUTE right), never with INSERT/UPDATE on the tables.
 *
 * JdbcTemplate uses the same database connection as the running Spring transaction,
 * so a procedure called here is part of that transaction.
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
        this.jdbcTemplate.update("CALL sp_start_trial(?)", companyId);
    }
}
