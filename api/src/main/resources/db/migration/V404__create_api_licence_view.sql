-- V404: read-only view the API uses for licence information.
-- Licence data is financial: api_user_account gets SELECT on this view only, never on the tables.
-- Only a licence that is ACTIVE and not past its end date counts (an expired trial = no licence).
-- The discount is shown only while it is valid today.

CREATE VIEW v_api_active_licence AS
SELECT cl.company_id,
       cl.licence_id,
       ll.code           AS level_code,
       ll.name           AS level_name,
       ll.monthly_price,
       ll.max_vehicles,
       ll.max_drivers,
       ll.max_active_orders,
       cl.start_date,
       cl.end_date,
       cl.is_trial,
       ld.percentage     AS discount_percentage,
       ld.valid_to       AS discount_valid_to
FROM company_licence cl
JOIN licence_level ll ON ll.level_id = cl.level_id
LEFT JOIN licence_discount ld
       ON ld.company_id = cl.company_id
      AND CURDATE() BETWEEN ld.valid_from AND ld.valid_to
WHERE cl.status = 'ACTIVE'
  AND (cl.end_date IS NULL OR cl.end_date >= CURDATE());

GRANT SELECT ON fleetmaster.v_api_active_licence TO 'api_user_account'@'%';
