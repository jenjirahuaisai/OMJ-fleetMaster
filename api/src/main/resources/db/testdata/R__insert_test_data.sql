-- Test data for development and the demo
-- Repeatable migration (R__): Flyway runs it AFTER all versioned migrations, and again only when
-- this file changes. Every INSERT checks first that the row is not there yet, so running it
-- twice never creates duplicates.
--
-- Only loaded when FLYWAY_LOCATIONS includes classpath:db/testdata (docker-compose.yml, development).
-- A real installation never gets these accounts.
--
-- All test users have the password: Fleetmaster2026!  (stored as a BCrypt hash, cost 12)
SET @pw = '$2a$12$91yswJ41wa00zrjU/g77ount7aRkwMdzSDSJKBsCWQn3.jWzQ6GLK';

-- ---------- Companies ----------
-- Noord Transport: the main demo company, paid PROFESSIONAL licence.
-- Zuid Logistiek: a second company, to show that companies never see each other's data.
INSERT INTO company (name, contact_email, status)
SELECT 'Noord Transport BV', 'admin@noord.test', 'ACTIVE'
    WHERE NOT EXISTS (SELECT 1 FROM company WHERE contact_email = 'admin@noord.test');

INSERT INTO company (name, contact_email, status)
SELECT 'Zuid Logistiek BV', 'admin@zuid.test', 'ACTIVE'
    WHERE NOT EXISTS (SELECT 1 FROM company WHERE contact_email = 'admin@zuid.test');

SET @noord = (SELECT MIN(company_id) FROM company WHERE contact_email = 'admin@noord.test');
SET @zuid  = (SELECT MIN(company_id) FROM company WHERE contact_email = 'admin@zuid.test');

-- ---------- Licences ----------
INSERT INTO company_licence (company_id, level_id, start_date, end_date, is_trial, status)
SELECT @noord, level_id, CURDATE() - INTERVAL 2 MONTH, NULL, FALSE, 'ACTIVE'
FROM licence_level
WHERE code = 'PROFESSIONAL'
  AND NOT EXISTS (SELECT 1 FROM company_licence WHERE company_id = @noord);

INSERT INTO company_licence (company_id, level_id, start_date, end_date, is_trial, status)
SELECT @zuid, level_id, CURDATE(), CURDATE() + INTERVAL 90 DAY, TRUE, 'ACTIVE'
FROM licence_level
WHERE code = 'BASIC'
  AND NOT EXISTS (SELECT 1 FROM company_licence WHERE company_id = @zuid);

-- ---------- Addresses and warehouses ----------
INSERT INTO address (street, house_number, postal_code, city, country_code)
SELECT * FROM (
                  SELECT 'Industrieweg' AS street, '10' AS house_number, '9723 AB' AS postal_code, 'Groningen' AS city, 'NL' AS country_code UNION ALL
                  SELECT 'Havenstraat',  '4',  '8911 BE', 'Leeuwarden', 'NL' UNION ALL
                  SELECT 'Damrak',       '1',  '1012 LG', 'Amsterdam',  'NL' UNION ALL
                  SELECT 'Coolsingel',   '40', '3011 AD', 'Rotterdam',  'NL' UNION ALL
                  SELECT 'Stationsplein','2',  '8011 CW', 'Zwolle',     'NL' UNION ALL
                  SELECT 'Markt',        '12', '5611 EB', 'Eindhoven',  'NL'
              ) AS new_address
WHERE NOT EXISTS (SELECT 1 FROM address a
                  WHERE a.street = new_address.street
                    AND a.house_number = new_address.house_number
                    AND a.postal_code = new_address.postal_code);

SET @a_groningen  = (SELECT MIN(address_id) FROM address WHERE postal_code = '9723 AB' AND house_number = '10');
SET @a_leeuwarden = (SELECT MIN(address_id) FROM address WHERE postal_code = '8911 BE' AND house_number = '4');
SET @a_amsterdam  = (SELECT MIN(address_id) FROM address WHERE postal_code = '1012 LG' AND house_number = '1');
SET @a_rotterdam  = (SELECT MIN(address_id) FROM address WHERE postal_code = '3011 AD' AND house_number = '40');
SET @a_zwolle     = (SELECT MIN(address_id) FROM address WHERE postal_code = '8011 CW' AND house_number = '2');
SET @a_eindhoven  = (SELECT MIN(address_id) FROM address WHERE postal_code = '5611 EB' AND house_number = '12');

INSERT IGNORE INTO location (name, company_id, address_id) VALUES
    ('Depot Groningen', @noord, @a_groningen),
    ('Depot Eindhoven', @zuid,  @a_eindhoven);

SET @depot_noord = (SELECT location_id FROM location WHERE company_id = @noord AND name = 'Depot Groningen');

-- ---------- Users (one per role) ----------
-- INSERT IGNORE: user_account.email is UNIQUE, so an existing user is skipped.
INSERT IGNORE INTO user_account (email, password_hash, full_name, status, activated_at, company_id, role_id, location_id)
SELECT u.email, @pw, u.full_name, 'ACTIVE', NOW(), u.company_id, r.role_id, u.location_id
FROM (
         SELECT 'admin@noord.test'     AS email, 'Anna Admin'      AS full_name, @noord AS company_id, 'COMPANY_ADMIN' AS role, NULL         AS location_id UNION ALL
         SELECT 'planner@noord.test',            'Piet Planner',               @noord,               'PLANNER',               NULL                       UNION ALL
         SELECT 'driver@noord.test',             'Dirk Driver',                @noord,               'DRIVER',                NULL                       UNION ALL
         SELECT 'driver2@noord.test',            'Daan Driver',                @noord,               'DRIVER',                NULL                       UNION ALL
         SELECT 'warehouse@noord.test',          'Wendy Warehouse',            @noord,               'WAREHOUSE',             @depot_noord               UNION ALL
         SELECT 'admin@zuid.test',               'Zara Admin',                 @zuid,                'COMPANY_ADMIN',         NULL                       UNION ALL
         SELECT 'planner@zuid.test',             'Zeno Planner',               @zuid,                'PLANNER',               NULL
     ) AS u
         JOIN app_role r ON r.code = u.role;

SET @driver  = (SELECT user_id FROM user_account WHERE email = 'driver@noord.test');
SET @driver2 = (SELECT user_id FROM user_account WHERE email = 'driver2@noord.test');

-- ---------- Vehicles ----------
INSERT IGNORE INTO vehicle (licence_plate, load_capacity_kg, year_of_manufacture, status, company_id, vehicle_type_id, home_location_id)
SELECT v.plate, v.capacity, v.year, 'AVAILABLE', v.company_id, t.vehicle_type_id, v.home
FROM (
         SELECT 'NT-01-AB' AS plate, 18000 AS capacity, 2019 AS year, @noord AS company_id, 'LORRY' AS type, @depot_noord AS home UNION ALL
         SELECT 'NT-02-CD',           3500,             2021,         @noord,               'VAN',                @depot_noord        UNION ALL
         SELECT 'NT-03-EF',           12000,            2022,         @noord,               'REFRIGERATED_TRUCK', @depot_noord        UNION ALL
         SELECT 'ZL-01-XY',           3000,             2020,         @zuid,                'VAN',                NULL
     ) AS v
         JOIN vehicle_type t ON t.code = v.type;

SET @lorry = (SELECT vehicle_id FROM vehicle WHERE licence_plate = 'NT-01-AB');
SET @van   = (SELECT vehicle_id FROM vehicle WHERE licence_plate = 'NT-02-CD');
SET @cool  = (SELECT vehicle_id FROM vehicle WHERE licence_plate = 'NT-03-EF');

-- Which loads each vehicle can carry (PRIMARY KEY (vehicle_id, load_type_id) → IGNORE skips existing pairs)
INSERT IGNORE INTO vehicle_load_type (vehicle_id, load_type_id)
SELECT v.vehicle_id, lt.load_type_id
FROM vehicle v
         JOIN load_type lt ON (v.licence_plate = 'NT-01-AB' AND lt.code IN ('GENERAL', 'PALLETS', 'BULK'))
    OR (v.licence_plate = 'NT-02-CD' AND lt.code IN ('GENERAL', 'PALLETS'))
    OR (v.licence_plate = 'NT-03-EF' AND lt.code IN ('REFRIGERATED', 'PALLETS'))
    OR (v.licence_plate = 'ZL-01-XY' AND lt.code IN ('GENERAL'));

-- ---------- Transport orders ----------
-- One per status, so every screen has something to show. Customer names are unique here,
-- which is how this script recognises an order it already created.
INSERT INTO transport_order (company_id, customer_name, pickup_address_id, delivery_address_id, load_type_id,
                             weight_kg, planned_pickup_at, planned_delivery_at, vehicle_id, driver_user_id,
                             warehouse_location_id, status)
SELECT o.company_id, o.customer, o.pickup, o.delivery, lt.load_type_id, o.weight, o.pickup_at, o.delivery_at,
       o.vehicle_id, o.driver_id, o.warehouse, o.status
FROM (
         SELECT @noord AS company_id, 'Albert Heijn DC' AS customer, @a_groningen AS pickup, @a_amsterdam AS delivery,
                'REFRIGERATED' AS load_code, 8000 AS weight,
             TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '08:00') AS pickup_at, TIMESTAMP(CURDATE() + INTERVAL 1 DAY, '13:00') AS delivery_at,
     NULL AS vehicle_id, NULL AS driver_id, @depot_noord AS warehouse, 'PLANNED' AS status UNION ALL
SELECT @noord, 'IKEA Zwolle',      @a_groningen,  @a_zwolle,     'PALLETS',      2500,
    TIMESTAMP(CURDATE(), '09:00'), TIMESTAMP(CURDATE(), '12:00'), @van,   @driver,  @depot_noord, 'ASSIGNED' UNION ALL
SELECT @noord, 'Bouwmaat Rotterdam', @a_leeuwarden, @a_rotterdam, 'BULK',        15000,
    TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '07:00'), TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '15:00'), @lorry, @driver2, NULL, 'ASSIGNED'
    ) AS o
    JOIN load_type lt ON lt.code = o.load_code
WHERE NOT EXISTS (SELECT 1 FROM transport_order t WHERE t.customer_name = o.customer AND t.company_id = o.company_id);

-- The Rotterdam order is driven to the end: the V301 triggers make it COMPLETED and free the lorry.
SET @done = (SELECT MIN(order_id) FROM transport_order WHERE customer_name = 'Bouwmaat Rotterdam' AND company_id = @noord);

INSERT INTO route_stop (order_id, stop_type, recorded_at, recorded_by, address_id, note)
SELECT s.order_id, s.stop_type, s.recorded_at, @driver2, s.address_id, s.note
FROM (
         SELECT @done AS order_id, 'DEPARTURE' AS stop_type, TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '07:10') AS recorded_at, @a_leeuwarden AS address_id, NULL AS note UNION ALL
SELECT @done, 'STOPOVER', TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '10:30'), @a_zwolle, 'Driver break' UNION ALL
SELECT @done, 'ARRIVAL',  TIMESTAMP(CURDATE() - INTERVAL 3 DAY, '14:45'), @a_rotterdam, NULL
    ) AS s
WHERE NOT EXISTS (SELECT 1 FROM route_stop WHERE order_id = @done);