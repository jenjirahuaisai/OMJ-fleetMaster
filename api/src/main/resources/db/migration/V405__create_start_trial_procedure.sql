-- V405: start the 90-day trial for a newly registered company (use case:
-- "new organisations start with a 90-day trial period"). Run by Flyway as flyway_migrator.
--
-- NO own START TRANSACTION here: the API calls this procedure INSIDE the registration
-- transaction (AccountService.register). In MySQL, START TRANSACTION would silently commit
-- the open transaction. Now company, administrator and trial licence are saved together,
-- or not at all: an error here rolls back the whole registration.
-- The trial uses the limits of the BASIC level.

DELIMITER $$

CREATE PROCEDURE sp_start_trial(IN p_company_id INT)
BEGIN
    DECLARE v_level_id INT;
    DECLARE v_existing INT;

    SELECT level_id INTO v_level_id
      FROM licence_level
     WHERE code = 'BASIC';

    IF v_level_id IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Licence level BASIC is missing';
    END IF;

    -- A trial is only for new companies: never a second trial after it has ended.
    SELECT COUNT(*) INTO v_existing
      FROM company_licence
     WHERE company_id = p_company_id;

    IF v_existing > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This company already has (or had) a licence; a trial is only for new companies';
    END IF;

    INSERT INTO company_licence (company_id, level_id, start_date, end_date, is_trial, status)
    VALUES (p_company_id, v_level_id, CURDATE(), CURDATE() + INTERVAL 90 DAY, TRUE, 'ACTIVE');
END$$

DELIMITER ;

-- The API may only CALL this procedure; it has no INSERT right on company_licence.
GRANT EXECUTE ON PROCEDURE fleetmaster.sp_start_trial TO 'api_user_account'@'%';
