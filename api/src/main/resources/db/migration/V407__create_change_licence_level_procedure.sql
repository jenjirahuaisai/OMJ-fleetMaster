-- V407: change a company's licence level (Member 4, billing). Run by Flyway as flyway_migrator.
-- Use case: the company administrator manages the licence (upgrade / downgrade, or turn the
-- trial into a paid licence). A downgrade is refused while the company uses more than the
-- new level allows.

-- ---------- Price list for the API ----------
-- The API shows the levels to choose from; it gets no rights on licence_level itself.
CREATE VIEW v_api_licence_level AS
SELECT code, name, monthly_price, max_vehicles, max_drivers, max_active_orders
FROM licence_level;

DELIMITER $$

-- Own transaction (like sp_activate_invitation_discount): ending the old licence and starting
-- the new one happen together or not at all. The API calls it OUTSIDE a Spring transaction.
-- Isolation REPEATABLE READ with FOR UPDATE on the company's licence: two simultaneous
-- changes for the same company wait for each other; the UNIQUE "one ACTIVE licence per
-- company" (V400) is the final safety net.
CREATE PROCEDURE sp_change_licence_level(
    IN p_company_id INT,
    IN p_level_code VARCHAR(20)
)
BEGIN
    DECLARE v_new_level_id     INT;
    DECLARE v_new_name         VARCHAR(50);
    DECLARE v_max_vehicles     INT;
    DECLARE v_max_drivers      INT;
    DECLARE v_old_licence_id   INT;
    DECLARE v_old_level_id     INT;
    DECLARE v_old_is_trial     BOOLEAN;
    DECLARE v_vehicles         INT;
    DECLARE v_drivers          INT;
    DECLARE v_message          VARCHAR(255);

    DECLARE EXIT HANDLER FOR SQLEXCEPTION
    BEGIN
        ROLLBACK;
        RESIGNAL;
    END;

    SELECT level_id, name, max_vehicles, max_drivers
      INTO v_new_level_id, v_new_name, v_max_vehicles, v_max_drivers
      FROM licence_level
     WHERE code = UPPER(TRIM(p_level_code));

    IF v_new_level_id IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Unknown licence level';
    END IF;

    SET TRANSACTION ISOLATION LEVEL REPEATABLE READ;
    START TRANSACTION;

    -- 1. Lock the current licence (an expired trial still counts: it can be turned into a paid one).
    SELECT licence_id, level_id, is_trial
      INTO v_old_licence_id, v_old_level_id, v_old_is_trial
      FROM company_licence
     WHERE company_id = p_company_id
       AND status = 'ACTIVE'
       FOR UPDATE;

    IF v_old_licence_id IS NOT NULL AND v_old_level_id = v_new_level_id AND v_old_is_trial = FALSE THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Your company already has this licence level';
    END IF;

    -- 2. Usage must fit the new level (a downgrade must not leave the company above its limits).
    --    Active orders are added here once the order tables exist (Member 3, V300+).
    SELECT COUNT(*) INTO v_vehicles FROM vehicle WHERE company_id = p_company_id;

    IF v_vehicles > v_max_vehicles THEN
        SET v_message = CONCAT('Your company has ', v_vehicles, ' vehicles; the ', v_new_name,
                               ' licence allows at most ', v_max_vehicles, '. Remove vehicles first.');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
    END IF;

    SELECT COUNT(*) INTO v_drivers
      FROM user_account u
      JOIN app_role r ON r.role_id = u.role_id
     WHERE u.company_id = p_company_id
       AND r.code = 'DRIVER'
       AND u.status <> 'DEACTIVATED';

    IF v_drivers > v_max_drivers THEN
        SET v_message = CONCAT('Your company has ', v_drivers, ' drivers; the ', v_new_name,
                               ' licence allows at most ', v_max_drivers, '. Deactivate drivers first.');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
    END IF;

    -- 3. End the old licence today (history is kept: invoices refer to it) ...
    IF v_old_licence_id IS NOT NULL THEN
        UPDATE company_licence
           SET status   = 'EXPIRED',
               end_date = GREATEST(start_date, CURDATE())
         WHERE licence_id = v_old_licence_id;
    END IF;

    -- 4. ... and start the new, paid licence today. It runs until it is changed again.
    INSERT INTO company_licence (company_id, level_id, start_date, end_date, is_trial, status)
    VALUES (p_company_id, v_new_level_id, CURDATE(), NULL, FALSE, 'ACTIVE');

    COMMIT;
END$$

DELIMITER ;

GRANT SELECT ON fleetmaster.v_api_licence_level TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE fleetmaster.sp_change_licence_level TO 'api_user_account'@'%';
