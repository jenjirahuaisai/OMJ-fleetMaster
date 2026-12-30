-- V302: rights on the order tables, and the order views for internal employees
-- (fills in the TODO of V403). Run by Flyway as flyway_migrator.

-- ========== API (api_user_account) ==========
-- Orders are operational data, not financial, so the API uses them through JPA like vehicles.
-- No DELETE: an order is CANCELLED, never removed; route stops are history (insert only).
GRANT SELECT, INSERT, UPDATE ON fleetmaster.transport_order TO 'api_user_account'@'%';
GRANT SELECT, INSERT         ON fleetmaster.route_stop      TO 'api_user_account'@'%';
-- Orders need pickup and delivery addresses. No DELETE: an address may be used by several orders.
GRANT SELECT, INSERT         ON fleetmaster.address         TO 'api_user_account'@'%';
-- Warehouse filter: the API reads the company's locations
GRANT SELECT                 ON fleetmaster.location        TO 'api_user_account'@'%';

-- ========== Junior: simple order status ==========
-- Use case: "Junior employees only have access to basic information, such as company accounts,
-- registered vehicles and simple order status." No addresses, weights, drivers or route.
CREATE VIEW v_junior_order_status AS
SELECT o.order_id,
       c.name               AS company_name,
       o.customer_name,
       o.status,
       o.planned_delivery_at,
       o.completed_at
FROM transport_order o
JOIN company c ON c.company_id = o.company_id;

GRANT SELECT ON fleetmaster.v_junior_order_status TO 'role_junior';

-- ========== Mid-level: trip details ==========
-- Mid-level employees follow trips to help with operational questions: route, vehicle and
-- driver of each order, with the latest recorded stop. No financial data.
CREATE VIEW v_mid_trip_details AS
SELECT o.order_id,
       c.name                                         AS company_name,
       o.customer_name,
       o.status,
       lt.code                                        AS load_type,
       o.weight_kg,
       CONCAT(pa.city, ' (', pa.postal_code, ')')     AS pickup_city,
       CONCAT(da.city, ' (', da.postal_code, ')')     AS delivery_city,
       o.planned_pickup_at,
       o.planned_delivery_at,
       v.licence_plate,
       u.full_name                                    AS driver_name,
       (SELECT COUNT(*) FROM route_stop s WHERE s.order_id = o.order_id)          AS stops_recorded,
       (SELECT MAX(s.recorded_at) FROM route_stop s WHERE s.order_id = o.order_id) AS last_recorded_at,
       o.completed_at
FROM transport_order o
JOIN company c        ON c.company_id    = o.company_id
JOIN load_type lt     ON lt.load_type_id = o.load_type_id
JOIN address pa       ON pa.address_id   = o.pickup_address_id
JOIN address da       ON da.address_id   = o.delivery_address_id
LEFT JOIN vehicle v   ON v.vehicle_id    = o.vehicle_id
LEFT JOIN user_account u ON u.user_id    = o.driver_user_id;

GRANT SELECT ON fleetmaster.v_mid_trip_details TO 'role_mid_level';

-- Use case: mid-level may make "limited changes to ... trip details". Column-level rights:
-- they may reschedule a trip (planned times) and nothing else. The triggers of V301 still check
-- every change, and a completed or cancelled order cannot be changed at all.
GRANT SELECT (order_id, company_id, customer_name, status, planned_pickup_at, planned_delivery_at),
      UPDATE (planned_pickup_at, planned_delivery_at)
      ON fleetmaster.transport_order TO 'role_mid_level';

-- Senior already has SELECT/INSERT/UPDATE/DELETE on fleetmaster.* (V403), so the new tables are covered.
