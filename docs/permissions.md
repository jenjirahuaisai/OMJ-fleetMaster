# Database accounts, roles and rights

This document lists every database account, what it may do, and **why**. It covers the
rubric criteria *least privilege*, *rights justified* and *API account without root/sa rights*.

The rights themselves are in the code, so this document never drifts far from reality:

| Where | What |
|---|---|
| `database/init/02_roles_and_users.sql` | Creates the accounts and roles (runs once as `root`, on an empty database) |
| Flyway migrations (`api/src/main/resources/db/migration`) | Grant rights on tables, views and procedures, in the same migration that creates them |

## 1. Principles

1. **Least privilege.** Every account gets only the rights it needs for its task, nothing "just in case".
2. **No DDL at runtime.** Only Flyway (`flyway_migrator`) may create or change tables, views and procedures. No application user and no employee can run `CREATE`, `ALTER` or `DROP`.
3. **Sensitive data only through views and procedures.** Financial data (licences, invoices, discounts) is never read or written directly from tables by the API. Passwords are the one exception, see `user_account` in section 3: the API stores and reads only BCrypt hashes. Views decide which columns are visible; procedures decide which changes are allowed and check the rules.
4. **Rights go to roles, not to people.** Internal employees get a role (`role_junior`, `role_mid_level`, `role_senior`). A new employee only needs one `GRANT role TO user`.
5. **Separate accounts per purpose.** Setting up the database, changing its structure, running the API and working as an employee each use a different account, so a problem in one cannot spread to the others.

## 2. Overview of the accounts

| Account | Used by | Rights in short |
|---|---|---|
| `root` | Database setup only (init script) | Everything. **Never** used by the API or by employees. |
| `flyway_migrator` | Flyway, at API startup only | All rights on `fleetmaster.*` (incl. DDL) `WITH GRANT OPTION`. No global rights. |
| `api_user_account` | The Spring Boot API, at runtime | Only the DML / SELECT / EXECUTE listed in section 3. No DDL, no `GRANT`. |
| `junior_user` | Junior employee (DBeaver / DataGrip) | `role_junior` |
| `mid_user` | Mid-level employee | `role_mid_level` (includes `role_junior`) |
| `senior_user` | Senior employee | `role_senior` |
| `backup_user` | The backup container | Reads `fleetmaster` and the accounts' rights (`mysql`); no INSERT, UPDATE, DELETE or DDL. |

The passwords in the repository are **development values** for the local Docker setup only.

### `flyway_migrator`

- **Rights:** `ALL PRIVILEGES ON fleetmaster.* WITH GRANT OPTION`.
- **Why:** migrations create tables, views, procedures and triggers, and grant other accounts their rights on them. That needs DDL and `GRANT OPTION`.
- **Limits:** only on the `fleetmaster` database. It cannot create users, cannot touch other databases and has no global (server) rights. It is only used for a few seconds while the API starts.
- **Why not `root`:** a migration that goes wrong can only damage `fleetmaster`, not the server.

## 3. `api_user_account` (the API)

The use case requires that the API account *"has only the rights the API needs"* and *"never has DDL, root/sa or other administrative rights"*.

| Object | Rights | Migration | Why |
|---|---|---|---|
| `vehicle`, `vehicle_load_type`, `maintenance` | SELECT, INSERT, UPDATE, DELETE | V200 | Planners manage vehicles and maintenance (full CRUD). Not sensitive data, so the API uses them directly through JPA. |
| `vehicle_type`, `maintenance_type`, `load_type` | SELECT | V200 | Lookup tables: the API shows them in lists but never changes them. |
| `v_vehicle_maintenance_status` | SELECT | V200 | Current maintenance status per vehicle, derived by the view. |
| `v_api_active_licence` | SELECT | V404 | A company's current licence and limits. Financial data: **only this view**, no rights on `company_licence`, `licence_level` or `licence_discount`. |
| `sp_start_trial` | EXECUTE | V405 | Registration gives a new company its 90-day trial. The API has **no** INSERT on `company_licence`: the procedure decides the level, dates and that a company gets a trial only once. |
| `v_api_company_invitation` | SELECT | V406 | Invitations sent by or to a company, with the effective status (EXPIRED after 30 days). **No** rights on the table `company_invitation`. |
| `sp_send_invitation`, `sp_accept_invitation` | EXECUTE | V406 | The only way the API can create or accept an invitation. The procedures check the rules (new organisations only, once per address, once per company, not expired; see `integrity.md` section 8). |
| `v_api_licence_level` | SELECT | V407 | The price list for the "change level" screen. No rights on `licence_level` itself. |
| `sp_change_licence_level` | EXECUTE | V407 | Upgrade, downgrade or trial to paid. The procedure checks the new level's limits against current usage (see `integrity.md` section 9). No INSERT/UPDATE on `company_licence`. |
| `sp_activate_invitation_discount` | EXECUTE | V402 | The only way the API can create a discount. The procedure checks every rule (see `integrity.md`). The API has **no** INSERT on `licence_discount`. |
| `company` | SELECT, INSERT, UPDATE | V100 | Registration creates the company; email verification activates it. No DELETE: companies are deactivated, never removed. |
| `app_role` | SELECT | V100 | Lookup: registration gives the new user the `COMPANY_ADMIN` role. |
| `user_account` | SELECT, INSERT, UPDATE | V100 | Registration, login, verification and the failed-login counter / temporary block. **Includes `password_hash`:** the API must read the hash to check a login and write it on registration. Only BCrypt hashes (cost 12) are stored, never the password, and a hash cannot be turned back into a password. No DELETE: accounts are deactivated. |
| `email_verification_token` | SELECT, INSERT, UPDATE, DELETE | V100 | Create, look up and mark single-use verification tokens as used. Only a SHA-256 hash of each token is stored. |
| `transport_order` | SELECT, INSERT, UPDATE | V302 | Planners create and assign orders, warehouse registers loading. Operational data, so JPA like vehicles. **No DELETE:** an order is CANCELLED, never removed (history, licence limit). Rules across tables are checked by triggers (V301). |
| `route_stop` | SELECT, INSERT | V302 | The driver records departure, stopovers and arrival. **Insert only:** recorded stops are history and cannot be changed or deleted. |
| `address` | SELECT, INSERT | V302 | Pickup and delivery addresses of orders. No DELETE: one address can be used by several orders. |
| `location` | SELECT | V302 | Warehouse filter: warehouse employees see orders at their own location. Locations are not managed through the API. |

**What the API account cannot do** (tested in DBeaver):

```sql
CREATE TABLE fleetmaster.x (id INT);                 -- denied: no DDL
SELECT * FROM fleetmaster.company_licence;           -- denied: financial table
INSERT INTO fleetmaster.licence_discount (...);      -- denied: only via the procedure
```

**Why views and procedures run with more rights than the API has:** MySQL views and procedures run as their *definer* (`flyway_migrator`) by default (`SQL SECURITY DEFINER`). So the API needs only `SELECT` on a view or `EXECUTE` on a procedure, and never the rights on the tables behind them. That is exactly what keeps the sensitive tables closed.

## 4. Internal employees

The use case: internal employees *"only use management tools that are directly connected to the DBMS and never work via the API"*. They connect with DBeaver or DataGrip (port 3307) and get their rights through a role.

### `role_junior`

> *"Junior employees only have access to basic information, such as company accounts, registered vehicles and simple order status."*

| Object | Rights | Why |
|---|---|---|
| `v_junior_companies` | SELECT | Company name, contact email, status, registration date. No licence or invoice data. |
| `v_junior_vehicles` | SELECT | Licence plate, vehicle type, status and company name. No capacity history, no maintenance details. |
| `v_junior_order_status` | SELECT | V302: order number, company, customer, status, planned delivery and completion time. No addresses, weights, vehicles or drivers. |

A junior has **no rights on any table**, only on these views, so it is impossible to see more columns than the view shows.

### `role_mid_level`

> *"Mid-level employees can make limited changes to operational data, such as adjusting vehicle status or trip details, but do not have access to financial data."*

| Object | Rights | Why |
|---|---|---|
| everything of `role_junior` | (inherited) | `GRANT role_junior TO role_mid_level`: a mid-level employee can do everything a junior can. No duplicate grants. |
| `v_vehicle_maintenance_status` | SELECT | Needed to decide on a vehicle's status (e.g. after a failed inspection). |
| `vehicle` (columns `vehicle_id`, `company_id`, `licence_plate`, `status`) | SELECT | To find the vehicle in the `WHERE` clause of an update. |
| `vehicle` (column `status` only) | UPDATE | **Column-level right:** "adjust vehicle status" and nothing else. Changing the licence plate or capacity is refused. |
| `v_mid_trip_details` | SELECT | V302: route (pickup and delivery city), vehicle, driver, number of recorded stops, last recorded time. |
| `transport_order` (columns `planned_pickup_at`, `planned_delivery_at`) | UPDATE | **Column-level right:** "limited changes to trip details" = rescheduling a trip. Changing the customer, load, vehicle or status is refused. The triggers still check the change, and a completed order cannot be changed. |

No right on any licence, invoice or discount table or view: *"no access to financial data"*.

### `role_senior`

> *"Senior employees can consult and manage all data, including company licences, invoicing information and complete route and vehicle history."*

| Object | Rights | Why |
|---|---|---|
| `fleetmaster.*` | SELECT, INSERT, UPDATE, DELETE, EXECUTE | "Consult and manage all data". Granted on the database, so tables added later (orders, routes) are covered automatically. |
| `v_senior_company_licences`, `v_senior_invoices` | (covered by the grant above) | Convenient overviews: licence with level, price and discount; invoices with company and an `is_past_due` flag. |

No DDL and no `GRANT OPTION`: a senior manages **data**, not the database structure or other people's rights.

## 5. How to verify

Each role can be checked with its own DBeaver connection (one connection per account, port 3307):

| Account | Statement | Expected |
|---|---|---|
| `junior_user` | `SELECT * FROM v_junior_vehicles` | works |
| `junior_user` | `SELECT * FROM vehicle` | denied |
| `junior_user` | `SELECT * FROM company_licence` | denied |
| `mid_user` | `UPDATE vehicle SET status = 'IN_MAINTENANCE' WHERE vehicle_id = 1` | works |
| `mid_user` | `UPDATE vehicle SET licence_plate = 'XX-999-X' WHERE vehicle_id = 1` | denied (column) |
| `mid_user` | `SELECT * FROM v_senior_invoices` | denied |
| `senior_user` | `SELECT * FROM v_senior_company_licences` | works |
| `senior_user` | `CREATE TABLE x (id INT)` | denied |
| `api_user_account` | `INSERT INTO licence_discount ...` | denied |
| `api_user_account` | `CALL sp_activate_invitation_discount(...)` | works |

## 6. Known trade-offs

- **Senior can change `user_account`, including password hashes**, because "manage all data" is granted on the whole database. Hashes cannot be turned back into passwords, and seniors are trusted internal staff. A stricter option would be to exclude `user_account` and give seniors a view without the hash column.
- **The API container holds the `flyway_migrator` password**, because Flyway runs inside the API at startup. The runtime connection pool uses `api_user_account` only. A stricter setup would run Flyway as a separate one-shot container.
- **Development passwords are in the repository**, so `docker compose up` works without any configuration (a hard requirement of the assignment). In production these would come from a secret store.
