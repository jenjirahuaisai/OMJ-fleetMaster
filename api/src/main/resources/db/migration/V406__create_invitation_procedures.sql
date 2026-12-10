-- V406: invitations between companies (Member 4, billing). Run by Flyway as flyway_migrator.
-- Use case: a company invites another organisation; once the invited company activates a
-- paid licence, both get the invitation discount (sp_activate_invitation_discount, V402).
--
-- Invitations lead to discounts, so they are handled like the other billing data:
-- the API reads them ONLY through the view and changes them ONLY through the procedures.
-- It has no rights on the table company_invitation itself.
--
-- Neither procedure has its own START TRANSACTION: the API calls them inside a Spring
-- @Transactional method (in MySQL, START TRANSACTION would commit that open transaction).

-- ---------- Read view ----------
-- The status shown is the EFFECTIVE status: a SENT invitation past its valid_until date is
-- shown as EXPIRED, without a scheduled job having to update the table first.
CREATE VIEW v_api_company_invitation AS
SELECT ci.invitation_id,
       ci.inviting_company_id,
       inviting.name   AS inviting_company_name,
       ci.invited_email,
       ci.invited_company_id,
       invited.name    AS invited_company_name,
       ci.sent_at,
       ci.accepted_at,
       ci.valid_until,
       CASE
           WHEN ci.status = 'SENT' AND ci.valid_until < CURDATE() THEN 'EXPIRED'
           ELSE ci.status
       END             AS status
FROM company_invitation ci
JOIN company inviting      ON inviting.company_id = ci.inviting_company_id
LEFT JOIN company invited  ON invited.company_id  = ci.invited_company_id;

DELIMITER $$

-- ---------- Send an invitation ----------
-- Rules:
--   1. a valid email address is required (stored in lower case, so the UNIQUE key works);
--   2. only an ACTIVE (verified) company can invite;
--   3. the address must not have a FleetMaster account yet: the discount is for NEW organisations
--      (this also stops a company from inviting itself);
--   4. a company invites the same address only once (also UNIQUE in V400, the safety net).
-- An invitation is valid for 30 days.
CREATE PROCEDURE sp_send_invitation(
    IN p_inviting_company_id INT,
    IN p_invited_email       VARCHAR(255)
)
BEGIN
    DECLARE v_email          VARCHAR(255);
    DECLARE v_company_status VARCHAR(30);

    SET v_email = LOWER(TRIM(p_invited_email));

    IF v_email IS NULL OR v_email NOT LIKE '_%@_%._%' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A valid email address is required';
    END IF;

    SELECT status INTO v_company_status
      FROM company
     WHERE company_id = p_inviting_company_id;

    IF v_company_status IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Company not found';
    END IF;

    IF v_company_status <> 'ACTIVE' THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Only an active company can send invitations';
    END IF;

    IF EXISTS (SELECT 1 FROM user_account WHERE email = v_email) THEN
        SIGNAL SQLSTATE '45000'
            SET MESSAGE_TEXT = 'This email address already has a FleetMaster account; invitations are for new organisations';
    END IF;

    IF EXISTS (SELECT 1 FROM company_invitation
                WHERE inviting_company_id = p_inviting_company_id
                  AND invited_email = v_email) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Your company has already invited this email address';
    END IF;

    INSERT INTO company_invitation (inviting_company_id, invited_email, valid_until)
    VALUES (p_inviting_company_id, v_email, CURDATE() + INTERVAL 30 DAY);
END$$

-- ---------- Accept an invitation ----------
-- Called by the administrator of the NEW company after registering with the invited address.
-- Rules:
--   1. the invitation exists and was sent to the administrator's email address;
--   2. it is still SENT and not past valid_until;
--   3. a company accepts at most ONE invitation (it can only receive the discount once anyway).
-- FOR UPDATE locks the invitation and the company's accepted invitations until the API's
-- transaction commits, so two simultaneous accepts cannot both succeed.
CREATE PROCEDURE sp_accept_invitation(
    IN p_invitation_id INT,
    IN p_company_id    INT,
    IN p_admin_email   VARCHAR(255)
)
BEGIN
    DECLARE v_inviting_company_id INT;
    DECLARE v_invited_email       VARCHAR(255);
    DECLARE v_status              VARCHAR(20);
    DECLARE v_valid_until         DATE;
    DECLARE v_already_accepted    INT;
    DECLARE v_message             VARCHAR(255);

    SELECT inviting_company_id, invited_email, status, valid_until
      INTO v_inviting_company_id, v_invited_email, v_status, v_valid_until
      FROM company_invitation
     WHERE invitation_id = p_invitation_id
       FOR UPDATE;

    -- "Not found" also when it was sent to someone else: don't reveal other companies' invitations.
    IF v_status IS NULL OR v_invited_email <> LOWER(TRIM(p_admin_email)) THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Invitation not found';
    END IF;

    IF v_inviting_company_id = p_company_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A company cannot accept its own invitation';
    END IF;

    IF v_status <> 'SENT' THEN
        SET v_message = CONCAT('This invitation can no longer be accepted (status: ', v_status, ')');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
    END IF;

    IF v_valid_until < CURDATE() THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'This invitation has expired';
    END IF;

    SELECT COUNT(*) INTO v_already_accepted
      FROM company_invitation
     WHERE invited_company_id = p_company_id
       AND status IN ('ACCEPTED', 'ACTIVATED')
       FOR UPDATE;

    IF v_already_accepted > 0 THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Your company has already accepted an invitation';
    END IF;

    UPDATE company_invitation
       SET invited_company_id = p_company_id,
           accepted_at        = NOW(),
           status             = 'ACCEPTED'
     WHERE invitation_id = p_invitation_id;
END$$

DELIMITER ;

-- The API may read the view and CALL the procedures; no rights on company_invitation itself.
GRANT SELECT ON fleetmaster.v_api_company_invitation TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE fleetmaster.sp_send_invitation   TO 'api_user_account'@'%';
GRANT EXECUTE ON PROCEDURE fleetmaster.sp_accept_invitation TO 'api_user_account'@'%';
