-- V300: transport orders and their route (Orders & Routes, taken over by Member 4 from Member 3).
-- Run by Flyway as flyway_migrator.
--
-- Use case: a planner creates a transport order and assigns a vehicle and a driver;
-- the driver records departure, stopovers and arrival; the order is then completed.
--
-- Orders are never deleted (they are history and count towards the licence): they are CANCELLED.

-- ---------- 1. Transport orders ----------
CREATE TABLE transport_order
(
    order_id               INT AUTO_INCREMENT PRIMARY KEY,
    company_id             INT          NOT NULL,
    customer_name          VARCHAR(100) NOT NULL,
    pickup_address_id      INT          NOT NULL,
    delivery_address_id    INT          NOT NULL,
    load_type_id           INT          NOT NULL,
    weight_kg              INT          NOT NULL,
    planned_pickup_at      DATETIME     NOT NULL,
    planned_delivery_at    DATETIME     NOT NULL,
    -- Assigned by the planner; required from ASSIGNED onwards (see chk_order_assignment)
    vehicle_id             INT          NULL,
    driver_user_id         INT          NULL,
    -- Warehouse where the goods are loaded: warehouse employees see orders at their own location
    warehouse_location_id  INT          NULL,
    status                 VARCHAR(20)  NOT NULL DEFAULT 'PLANNED',
    loaded_at              DATETIME     NULL,           -- registered by the warehouse
    created_at             DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at           DATETIME     NULL,           -- set by the trigger on ARRIVAL (V301)

    CONSTRAINT chk_order_status
        CHECK (status IN ('PLANNED', 'ASSIGNED', 'IN_TRANSIT', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_order_weight     CHECK (weight_kg > 0),
    CONSTRAINT chk_order_dates      CHECK (planned_delivery_at >= planned_pickup_at),
    CONSTRAINT chk_order_addresses  CHECK (pickup_address_id <> delivery_address_id),
    -- An order that is on its way (or done) must have a vehicle and a driver
    CONSTRAINT chk_order_assignment
        CHECK (status IN ('PLANNED', 'CANCELLED') OR (vehicle_id IS NOT NULL AND driver_user_id IS NOT NULL)),
    -- completed_at is set exactly when the order is COMPLETED
    CONSTRAINT chk_order_completed  CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL)),

    -- RESTRICT everywhere: an order keeps its history. (MySQL also forbids ON DELETE SET NULL
    -- on columns used in a CHECK, like vehicle_id and driver_user_id.)
    -- Side effect on purpose: a vehicle or driver with orders cannot be deleted, only deactivated.
    CONSTRAINT fk_order_company   FOREIGN KEY (company_id)          REFERENCES company (company_id)   ON DELETE RESTRICT,
    CONSTRAINT fk_order_pickup    FOREIGN KEY (pickup_address_id)   REFERENCES address (address_id)   ON DELETE RESTRICT,
    CONSTRAINT fk_order_delivery  FOREIGN KEY (delivery_address_id) REFERENCES address (address_id)   ON DELETE RESTRICT,
    CONSTRAINT fk_order_load_type FOREIGN KEY (load_type_id)        REFERENCES load_type (load_type_id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_vehicle   FOREIGN KEY (vehicle_id)          REFERENCES vehicle (vehicle_id)   ON DELETE RESTRICT,
    CONSTRAINT fk_order_driver    FOREIGN KEY (driver_user_id)      REFERENCES user_account (user_id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_warehouse FOREIGN KEY (warehouse_location_id) REFERENCES location (location_id) ON DELETE RESTRICT
);

-- Indexes for the lists the API shows most: a company's orders by status (planner, licence
-- limit "active orders"), a driver's own orders, and a vehicle's orders (is it busy?).
CREATE INDEX idx_order_company_status ON transport_order (company_id, status);
CREATE INDEX idx_order_driver_status  ON transport_order (driver_user_id, status);
CREATE INDEX idx_order_vehicle_status ON transport_order (vehicle_id, status);
CREATE INDEX idx_order_warehouse      ON transport_order (warehouse_location_id, status);

-- ---------- 2. Route: what the driver records ----------
-- One row per moment the driver records: DEPARTURE (once), STOPOVER (any number), ARRIVAL (once).
-- These rows are history: the API may insert them, never change or delete them (V302).
CREATE TABLE route_stop
(
    stop_id         INT AUTO_INCREMENT PRIMARY KEY,
    order_id        INT          NOT NULL,
    stop_type       VARCHAR(20)  NOT NULL,
    recorded_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    recorded_by     INT          NOT NULL,           -- the driver
    address_id      INT          NULL,               -- where the stopover was (optional)
    note            VARCHAR(255) NULL,
    -- Helper for "one DEPARTURE and one ARRIVAL per order": equals stop_type only for those two,
    -- NULL for stopovers. UNIQUE allows many NULLs (same idea as the one-active-licence rule, V400).
    single_stop_key VARCHAR(20) AS (CASE WHEN stop_type IN ('DEPARTURE', 'ARRIVAL') THEN stop_type END) STORED,

    CONSTRAINT chk_stop_type CHECK (stop_type IN ('DEPARTURE', 'STOPOVER', 'ARRIVAL')),
    CONSTRAINT uq_stop_once  UNIQUE (order_id, single_stop_key),
    CONSTRAINT fk_stop_order   FOREIGN KEY (order_id)    REFERENCES transport_order (order_id) ON DELETE RESTRICT,
    CONSTRAINT fk_stop_user    FOREIGN KEY (recorded_by) REFERENCES user_account (user_id)     ON DELETE RESTRICT,
    CONSTRAINT fk_stop_address FOREIGN KEY (address_id)  REFERENCES address (address_id)       ON DELETE RESTRICT
);

CREATE INDEX idx_stop_order_time ON route_stop (order_id, recorded_at);
