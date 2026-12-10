package com.nhlstenden.fleetmaster.billing.repository;

import java.sql.SQLException;

import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

import com.nhlstenden.fleetmaster.common.exception.ConflictException;

/**
 * Runs a stored procedure and turns a broken business rule into a readable 409.
 * Our procedures report a broken rule with SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = '...';
 * that message is passed on to the client as it is.
 */
final class ProcedureCalls
{
    private static final String RULE_BROKEN = "45000";

    private ProcedureCalls()
    {
    }

    static void call(JdbcTemplate jdbcTemplate, String sql, Object... args)
    {
        try
        {
            jdbcTemplate.update(sql, args);
        }
        catch (DataIntegrityViolationException ex)
        {
            throw ex; // UNIQUE/FK/CHECK safety net: GlobalExceptionHandler answers 409
        }
        catch (DataAccessException ex)
        {
            if (ex.getMostSpecificCause() instanceof SQLException sqlError
                    && RULE_BROKEN.equals(sqlError.getSQLState()))
            {
                throw new ConflictException(sqlError.getMessage());
            }
            throw ex;
        }
    }
}
