-- V301: triggers that keep orders and their route consistent (Orders & Routes).
-- Run by Flyway as flyway_migrator.
--
-- Why triggers here: these rules must hold however the data is changed (API, a senior
-- employee in DBeaver, a test script). A trigger is the only place the database enforces
-- rules that need OTHER tables, which a CHECK constraint cannot read.
--
-- 1. sp_check_order_assignment + 2 triggers on transport_order:
--    vehicle, driver and warehouse must belong to the order's company, the driver must have
--    the DRIVER role, and the weight must fit in the vehicle.
-- 2. Triggers on route_stop: the route must be recorded in the right order
--    (DEPARTURE -> STOPOVERs -> ARRIVAL), and recording it moves the order (and vehicle) along:
--    DEPARTURE: order IN_TRANSIT, vehicle IN_USE; ARRIVAL: order COMPLETED, vehicle AVAILABLE.

DELIMITER $$

-- Shared by the INSERT and UPDATE triggers, so the rules are written once.
-- No START TRANSACTION: it runs inside the statement that fired the trigger.
CREATE PROCEDURE sp_check_order_assignment(
    IN p_company_id            INT,
    IN p_vehicle_id            INT,
    IN p_driver_user_id        INT,
    IN p_warehouse_location_id INT,
    IN p_weight_kg             INT
)
BEGIN
    DECLARE v_count    INT;
    DECLARE v_capacity INT;
    DECLARE v_message  VARCHAR(255);

    IF p_vehicle_id IS NOT NULL THEN
        SELECT load_capacity_kg INTO v_capacity
          FROM vehicle
         WHERE vehicle_id = p_vehicle_id
           AND company_id = p_company_id;

        IF v_capacity IS NULL THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The vehicle does not belong to this company';
        END IF;

        IF p_weight_kg > v_capacity THEN
            SET v_message = CONCAT('The load (', p_weight_kg, ' kg) is heavier than the vehicle can carry (',
                                   v_capacity, ' kg)');
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
        END IF;
    END IF;

    IF p_driver_user_id IS NOT NULL THEN
        SELECT COUNT(*) INTO v_count
          FROM user_account u
          JOIN app_role r ON r.role_id = u.role_id
         WHERE u.user_id = p_driver_user_id
           AND u.company_id = p_company_id
           AND r.code = 'DRIVER'
           AND u.status = 'ACTIVE';

        IF v_count = 0 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The driver must be an active DRIVER of this company';
        END IF;
    END IF;

    IF p_warehouse_location_id IS NOT NULL THEN
        SELECT COUNT(*) INTO v_count
          FROM location
         WHERE location_id = p_warehouse_location_id
           AND company_id = p_company_id;

        IF v_count = 0 THEN
            SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'The warehouse does not belong to this company';
        END IF;
    END IF;
END$$

CREATE TRIGGER trg_order_before_insert
BEFORE INSERT ON transport_order
FOR EACH ROW
BEGIN
    CALL sp_check_order_assignment(NEW.company_id, NEW.vehicle_id, NEW.driver_user_id,
                                   NEW.warehouse_location_id, NEW.weight_kg);
END$$

CREATE TRIGGER trg_order_before_update
BEFORE UPDATE ON transport_order
FOR EACH ROW
BEGIN
    -- A finished order is history: only the trigger below may set it COMPLETED, nothing changes it after.
    IF OLD.status IN ('COMPLETED', 'CANCELLED') THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'A completed or cancelled order cannot be changed';
    END IF;

    -- The company of an order never changes
    IF NEW.company_id <> OLD.company_id THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'An order cannot move to another company';
    END IF;

    CALL sp_check_order_assignment(NEW.company_id, NEW.vehicle_id, NEW.driver_user_id,
                                   NEW.warehouse_location_id, NEW.weight_kg);
END$$

-- Route order: DEPARTURE only on an ASSIGNED order; STOPOVER and ARRIVAL only while IN_TRANSIT;
-- only the order's own driver records its route.
CREATE TRIGGER trg_stop_before_insert
BEFORE INSERT ON route_stop
FOR EACH ROW
BEGIN
    DECLARE v_status    VARCHAR(20);
    DECLARE v_driver_id INT;
    DECLARE v_message   VARCHAR(255);

    SELECT status, driver_user_id INTO v_status, v_driver_id
      FROM transport_order
     WHERE order_id = NEW.order_id
       FOR UPDATE;   -- lock the order: two recordings at once are handled one after the other

    IF v_status IS NULL THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Order not found';
    END IF;

    IF v_driver_id IS NULL OR v_driver_id <> NEW.recorded_by THEN
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = 'Only the assigned driver can record the route of this order';
    END IF;

    IF NEW.stop_type = 'DEPARTURE' AND v_status <> 'ASSIGNED' THEN
        SET v_message = CONCAT('Departure can only be recorded for an ASSIGNED order (current status: ', v_status, ')');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
    END IF;

    IF NEW.stop_type IN ('STOPOVER', 'ARRIVAL') AND v_status <> 'IN_TRANSIT' THEN
        SET v_message = CONCAT('Record the departure first: stopovers and arrival need an order IN_TRANSIT (current status: ',
                               v_status, ')');
        SIGNAL SQLSTATE '45000' SET MESSAGE_TEXT = v_message;
    END IF;
END$$

-- Recording the route moves the order and its vehicle along (same transaction as the insert).
CREATE TRIGGER trg_stop_after_insert
AFTER INSERT ON route_stop
FOR EACH ROW
BEGIN
    IF NEW.stop_type = 'DEPARTURE' THEN
        UPDATE transport_order SET status = 'IN_TRANSIT' WHERE order_id = NEW.order_id;
        UPDATE vehicle v
          JOIN transport_order o ON o.vehicle_id = v.vehicle_id
           SET v.status = 'IN_USE'
         WHERE o.order_id = NEW.order_id;
    ELSEIF NEW.stop_type = 'ARRIVAL' THEN
        UPDATE transport_order
           SET status = 'COMPLETED', completed_at = NEW.recorded_at
         WHERE order_id = NEW.order_id;
        UPDATE vehicle v
          JOIN transport_order o ON o.vehicle_id = v.vehicle_id
           SET v.status = 'AVAILABLE'
         WHERE o.order_id = NEW.order_id;
    END IF;
END$$

DELIMITER ;
