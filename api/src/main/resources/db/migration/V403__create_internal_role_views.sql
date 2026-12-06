-- V403: views and rights for the internal employee roles (junior / mid-level / senior).
-- Run by Flyway as flyway_migrator. Roles and users: database/init/02_roles_and_users.sql.
-- No role gets DDL rights: the structure is only changed by Flyway.
-- TODO (after V300, orders): add a simple order-status view for juniors and trip-detail rights for mid-level.

-- ========== Junior: basic information only ==========

CREATE VIEW v_junior_companies AS
SELECT company_id, name, contact_email, status, registered_at
FROM company;

CREATE VIEW v_junior_vehicles AS
SELECT v.vehicle_id,
       c.name   AS company_name,
       v.licence_plate,
       vt.code  AS vehicle_type,
       v.status
FROM vehicle v
         JOIN company c       ON c.company_id = v.company_id
         JOIN vehicle_type vt ON vt.vehicle_type_id = v.vehicle_type_id;

GRANT SELECT ON fleetmaster.v_junior_companies TO 'role_junior';
GRANT SELECT ON fleetmaster.v_junior_vehicles  TO 'role_junior';

-- ========== Mid-level: limited operational changes, no financial data ==========
-- Inherits the junior views (role_junior is granted to role_mid_level in the init script).

GRANT SELECT ON fleetmaster.v_vehicle_maintenance_status TO 'role_mid_level';

-- Column-level rights: may change ONLY a vehicle's status.
-- SELECT on the key columns is needed to find the vehicle in the WHERE clause.
GRANT SELECT (vehicle_id, company_id, licence_plate, status), UPDATE (status)
      ON fleetmaster.vehicle TO 'role_mid_level';

-- ========== Senior: all data, including licences and invoices ==========

CREATE VIEW v_senior_company_licences AS
SELECT c.company_id,
       c.name             AS company_name,
       ll.code            AS licence_level,
       ll.monthly_price,
       cl.start_date,
       cl.end_date,
       cl.is_trial,
       cl.status          AS licence_status,
       ld.percentage      AS discount_percentage,
       ld.valid_to        AS discount_valid_to
FROM company_licence cl
         JOIN company c        ON c.company_id = cl.company_id
         JOIN licence_level ll ON ll.level_id = cl.level_id
         LEFT JOIN licence_discount ld ON ld.company_id = cl.company_id;

CREATE VIEW v_senior_invoices AS
SELECT i.invoice_id,
       i.invoice_number,
       c.name        AS company_name,
       i.invoice_date,
       i.period_start,
       i.period_end,
       i.due_date,
       i.amount,
       i.discount_amount,
       i.status_code AS payment_status,
       i.paid_at,
       (i.status_code <> 'PAID' AND i.due_date < CURDATE()) AS is_past_due
FROM invoice i
         JOIN company c ON c.company_id = i.company_id;

-- "Consult and manage all data": read and change every table, view and procedure,
-- including tables added later. No CREATE / ALTER / DROP.
GRANT SELECT, INSERT, UPDATE, DELETE, EXECUTE ON fleetmaster.* TO 'role_senior';