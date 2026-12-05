-- V402: stored procedure that activates the invitation discount for BOTH companies
-- in a single transaction (required by the use case). Run by Flyway as flyway_migrator.
--
-- Isolation: REPEATABLE READ (InnoDB default) with explicit locking reads (FOR UPDATE)
-- on exactly the rows the decision depends on: the invitation and both companies.
-- Concurrent activations for the same company wait for each other instead of both
-- deciding "no discount yet". The PK on licence_discount.company_id is the final safety net.
-- SERIALIZABLE would also be safe, but locks every row it reads and causes more deadlocks.

DELIMITER $$

CREATE PROCEDURE sp_activate_invitation_discount(
    IN  p_invitation_id      INT,
    IN  p_percentage         DECIMAL(5,2),
    IN  p_duration_months    INT,
    OUT p_discounts_granted  INT
)
BEGIN
    DECLARE v_inviting_company_id INT;
    DECLARE v_invited_company_id  INT;
    DECLARE v_status              VARCHAR(20);
    DECLARE v_message             VARCHAR(255);
    DECLARE v_count               INT;

    -- Any error (our own SIGNALs included): undo everything, then pass the error to the caller.
    DECLARE EXIT HANDLER FOR SQLEXCEPTION
BEGIN
ROLLBACK;
RESIGNAL;
END;

    SET p_discounts_granted = 0;

    IF p_duration_months IS NULL OR p_duration_months <= 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Discount duration must be at least 1 month';
END IF;

SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;
START TRANSACTION;

-- 1. Lock the invitation, so it cannot be activated twice at the same time.
SELECT inviting_company_id, invited_company_id, status
INTO v_inviting_company_id, v_invited_company_id, v_status
FROM company_invitation
WHERE invitation_id = p_invitation_id
    FOR UPDATE;

IF v_status IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invitation not found';
END IF;

    IF v_status <> 'ACCEPTED' THEN
        SET v_message = CONCAT('Invitation must be ACCEPTED to activate the discount (current status: ', v_status, ')');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
END IF;

    IF v_invited_company_id IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The invited company has not registered yet';
END IF;

    -- 2. Lock both companies, lowest id first: a fixed order prevents deadlocks.
SELECT COUNT(*) INTO v_count FROM company
WHERE company_id = LEAST(v_inviting_company_id, v_invited_company_id) FOR UPDATE;
SELECT COUNT(*) INTO v_count FROM company
WHERE company_id = GREATEST(v_inviting_company_id, v_invited_company_id) FOR UPDATE;

-- 3. The invited company must have activated a PAID licence (use case: "activates a paid licence").
SELECT COUNT(*) INTO v_count
FROM company_licence
WHERE company_id = v_invited_company_id
  AND status = 'ACTIVE'
  AND is_trial = FALSE
    FOR UPDATE;

IF v_count = 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The invited company has no active paid licence yet';
END IF;

    -- 4. Discount for the inviting company, unless it already received one (only once per company).
    --    FOR UPDATE: read the latest committed data, not this transaction's snapshot.
SELECT COUNT(*) INTO v_count FROM licence_discount
WHERE company_id = v_inviting_company_id FOR UPDATE;

IF v_count = 0 THEN
        INSERT INTO licence_discount (company_id, invitation_id, percentage, valid_from, valid_to)
        VALUES (v_inviting_company_id, p_invitation_id, p_percentage,
                CURDATE(), CURDATE() + INTERVAL p_duration_months MONTH);
        SET p_discounts_granted = p_discounts_granted + 1;
END IF;

    -- 5. The same for the invited company.
SELECT COUNT(*) INTO v_count FROM licence_discount
WHERE company_id = v_invited_company_id FOR UPDATE;

IF v_count = 0 THEN
        INSERT INTO licence_discount (company_id, invitation_id, percentage, valid_from, valid_to)
        VALUES (v_invited_company_id, p_invitation_id, p_percentage,
                CURDATE(), CURDATE() + INTERVAL p_duration_months MONTH);
        SET p_discounts_granted = p_discounts_granted + 1;
END IF;

    -- 6. Mark the invitation as activated, in the same transaction.
UPDATE company_invitation
SET status = 'ACTIVATED'
WHERE invitation_id = p_invitation_id;

COMMIT;
END$$

DELIMITER ;

-- The API may only CALL this procedure. It gets no INSERT right on licence_discount:
-- the procedure runs with its creator's rights (SQL SECURITY DEFINER), so every discount
-- goes through the checks above.
GRANT EXECUTE ON PROCEDURE fleetmaster.sp_activate_invitation_discount TO 'api_user_account'@'%';