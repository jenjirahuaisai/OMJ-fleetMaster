# Data integrity: constraints, views, procedures and transactions

This document explains how the database itself protects the data, and why each choice was made.
It covers the rubric criteria on *primary and foreign keys*, *constraints where the use case requires them*,
*views, stored procedures and triggers* and *transactions with a justified isolation level*.

Design rule: **a business rule that must always hold lives in the database**, not only in Java.
Then it also holds when a senior employee changes data directly in DBeaver, without the API.

## 1. Keys and referential integrity

- Every table has a **primary key** (`INT AUTO_INCREMENT`, or a composite key in a junction table such as `vehicle_load_type`).
- Every relationship from the ERD is a **foreign key** with a named constraint (`fk_<table>_<target>`), so error messages say which rule broke.
- **`ON DELETE RESTRICT` is the default** for business records. Deleting a company, licence, invoice, address or role that is still in use is refused. Business records are never deleted as a side effect.

Deliberate exceptions:

| Foreign key | Rule | Why |
|---|---|---|
| `user_account.location_id` | `SET NULL` | Optional link: if a location closes, the user keeps the account and loses only the workplace. |
| `vehicle.home_location_id` | `SET NULL` | Same reasoning for a vehicle's home base. |
| `vehicle_load_type.vehicle_id` | `CASCADE` | Junction rows have no meaning without the vehicle. |
| `email_verification_token.user_id` | `CASCADE` | A verification token has no meaning without its user. |
| `maintenance.vehicle_id` | `CASCADE` | Maintenance belongs to the vehicle. *Note:* this deletes the history together with the vehicle; setting a vehicle to `OUT_OF_SERVICE` instead of deleting it keeps the "complete vehicle history" that seniors must be able to consult. |

## 2. Constraints that enforce the use case

| Use case rule | Constraint | Migration |
|---|---|---|
| A login name is unique | `user_account.email UNIQUE` | V2 |
| A company cannot have two locations with the same name | `UNIQUE (company_id, name)` on `location` | V2 |
| Statuses only have known values | `CHECK (status IN (...))` on company, user, vehicle, licence, invitation | V2, V200, V400 |
| Coordinates are real coordinates | `CHECK (latitude BETWEEN -90 AND 90)`, longitude `-180..180` | V2 |
| The failed-login counter is never negative (3 failures → temporary block) | `CHECK (failed_login_attempts >= 0)` | V100 |
| A verification token is unique | `email_verification_token.token_hash UNIQUE` | V100 |
| A licence plate exists only once | `vehicle.licence_plate UNIQUE` | V200 |
| Capacity and year are realistic | `CHECK (load_capacity_kg > 0)`, `CHECK (year_of_manufacture BETWEEN 1950 AND 2100)` | V200 |
| Prices and limits are positive | `CHECK (monthly_price >= 0)`, `CHECK (max_* > 0)` | V1 |
| **A company has at most one active licence** | generated column + `UNIQUE` (see 3) | V400 |
| **A trial has an end date** (90 days) | `CHECK (is_trial = FALSE OR end_date IS NOT NULL)` | V400 |
| A licence period is valid | `CHECK (end_date IS NULL OR end_date >= start_date)` | V400 |
| **One invoice per licence per month** | `UNIQUE (licence_id, period_start)` | V400 |
| Invoice amounts are never negative, due date after invoice date | `CHECK (amount >= 0)`, `CHECK (discount_amount >= 0)`, `CHECK (due_date >= invoice_date)` | V400 |
| A company invites the same address only once | `UNIQUE (inviting_company_id, invited_email)` | V400 |
| **Each company receives the invitation discount only once** | `licence_discount.company_id` is the **primary key** | V400 |
| A discount percentage is realistic | `CHECK (percentage > 0 AND percentage <= 100)` | V400 |

## 3. "At most one ACTIVE licence per company"

MySQL has no "unique only where status = 'ACTIVE'" (a partial index). The standard workaround:

```sql
active_company_id INT AS (CASE WHEN status = 'ACTIVE' THEN company_id END) STORED,
CONSTRAINT uq_licence_one_active UNIQUE (active_company_id)
```

The generated column equals `company_id` while the licence is active and `NULL` otherwise.
`UNIQUE` allows any number of `NULL`s, so a company can have many old (expired or cancelled) licences
but only one active one. The column is a technical helper, not new data, so it is not in the ERD.

## 4. Stored and derived data (3NF decisions)

| Data | Stored or derived | Why |
|---|---|---|
| Current maintenance status of a vehicle | **Derived** by `v_vehicle_maintenance_status` | It is always the latest maintenance row. Storing it would duplicate data (not 3NF). |
| A company's current licence and limits | **Derived** by `v_api_active_licence` | Combines licence, level and a currently valid discount. An expired trial automatically counts as "no licence". |
| Invoice `amount` and `discount_amount` | **Stored** | An invoice is a historical document. If prices change later, old invoices must still show what was actually charged. This is a fact at the moment of invoicing, not a duplicate. |
| Statuses and types | **Lookup tables** (`app_role`, `load_type`, `vehicle_type`, `payment_status`, …) or `CHECK` | Lookup tables when the values carry a description or may grow; `CHECK` for small fixed sets only the code uses. |

## 5. Views

| View | For | Purpose |
|---|---|---|
| `v_vehicle_maintenance_status` | API, mid-level | Latest maintenance per vehicle |
| `v_api_active_licence` | API | Current licence, limits and valid discount; the API's only access to licence data |
| `v_api_company_invitation` | API | Invitations with their effective status (SENT past `valid_until` shows as EXPIRED) |
| `v_api_licence_level` | API | The price list (levels and limits) to choose a new level from |
| `v_junior_companies`, `v_junior_vehicles` | Junior | Basic information only |
| `v_senior_company_licences`, `v_senior_invoices` | Senior | Financial overviews |

Views run with the rights of their definer, so the user of a view needs no rights on the tables behind it.
See `permissions.md`.

## 6. Stored procedure: `sp_activate_invitation_discount` (V402)

The use case requires *"a stored procedure that activates the invitation discount for both companies in a single transaction"*.

```sql
CALL sp_activate_invitation_discount(p_invitation_id, p_percentage, p_duration_months, @granted);
```

**Rules it enforces**

1. The invitation exists and has status `ACCEPTED`.
2. The invited company is known and has an **active, paid** licence (not a trial): the use case says the discount starts *"once an invited company activates a paid licence"*.
3. **Each company receives the discount only once.** A company that already has one (for example an inviter who invited before) is skipped; the other company still receives theirs. *Decision:* refusing the whole activation would punish the new company for something the inviter did.
4. The discounts and the invitation status `ACTIVATED` are saved **together or not at all**.

**Transaction**

Everything runs between `START TRANSACTION` and `COMMIT`. An `EXIT HANDLER FOR SQLEXCEPTION` does `ROLLBACK` and passes the error on (`RESIGNAL`). Every failed rule is a `SIGNAL` with a readable message, so a failure always leaves the data exactly as it was (atomicity).

**Isolation level: REPEATABLE READ with locking reads**

The risk is two activations for the same company at the same moment: both check "does this company have a discount yet?", both see "no", and both try to grant one.

- Under `REPEATABLE READ` (the InnoDB default), a normal `SELECT` reads a **snapshot** taken at the transaction's first read and would not see a discount committed by the other transaction in the meantime.
- A **locking read** (`SELECT ... FOR UPDATE`) always reads the **latest** committed data **and** locks the rows, so the other transaction has to wait until this one commits.

So the procedure locks exactly the rows its decision depends on:

1. the invitation row (the same invitation cannot be activated twice at once);
2. both company rows, **always the lowest `company_id` first**, so two transactions never wait for each other in a circle (no deadlock);
3. the "already has a discount?" checks, with `FOR UPDATE`.

The primary key on `licence_discount.company_id` is the final safety net.

**Why not SERIALIZABLE?** It would turn every `SELECT` into a locking read. That is also safe, but it locks far more rows than needed and causes more deadlocks. `REPEATABLE READ` with explicit locks on exactly the rows that matter is equally safe and lighter.

**Why not READ COMMITTED?** It would also work with the same `FOR UPDATE` locks, but `REPEATABLE READ` additionally guarantees that rows read twice in the procedure do not change in between, which makes the procedure easier to reason about.

**Calling it from the API:** the procedure starts its own transaction, and in MySQL `START TRANSACTION` silently commits a transaction that is already open. The Java code must therefore call it **outside** a Spring `@Transactional` method.

**Tested:** normal activation (2 discounts), the same invitation twice (refused), an unpaid invited company (refused, nothing changed) and an inviter that already had a discount (1 discount). The locking can be shown with two DBeaver sessions: while one holds `SELECT ... FROM company WHERE company_id = 1 FOR UPDATE` in an open transaction, a `CALL` for an invitation of company 1 waits until the first session commits.

## 7. Stored procedure: `sp_start_trial` (V405)

Use case: *"new organisations start with a 90-day trial period"*. Registration (`AccountService.register`) calls
`sp_start_trial(company_id)`, which adds an ACTIVE licence on the BASIC level with `is_trial = TRUE` and an end date
90 days from today. It refuses a company that already has (or had) a licence, so a trial can never be repeated.

**Transaction:** unlike the discount procedure, this one has **no own `START TRANSACTION`**. It runs *inside* the
registration transaction that Spring started, because `JdbcTemplate` uses the same connection. Company, administrator,
verification token and trial licence are therefore saved together or not at all: if the trial fails, the whole
registration is rolled back and no company exists without a licence. A `START TRANSACTION` inside the procedure would
have silently committed the half-finished registration first.

## 8. Invitations: view and procedures (V406)

Use case: a company invites another organisation; once the invited company activates a paid licence, **both** get the
invitation discount. Invitations lead to discounts, so the API treats them like the other billing data: it reads them
only through the view `v_api_company_invitation` and changes them only through two procedures. It has no rights on the
table `company_invitation`.

`sp_send_invitation(company_id, email)` refuses:

1. an invalid email address (stored in lower case, so the `UNIQUE (inviting_company_id, invited_email)` key also
   catches `Boss@X.nl` vs `boss@x.nl`);
2. a company that is not ACTIVE (not verified yet, or deactivated);
3. an address that already has a FleetMaster account. *Decision:* the discount is meant to bring in **new**
   organisations; this also stops a company from inviting itself;
4. an address this company already invited (the UNIQUE key is the safety net for two requests at the same moment).

An invitation is valid for 30 days. The view shows a `SENT` invitation past its `valid_until` as `EXPIRED`, so no
scheduled job is needed to keep the status correct.

`sp_accept_invitation(invitation_id, company_id, admin_email)` is called by the administrator of the new company after
registering with the invited address. It refuses an invitation that was sent to another address (reported as
"not found", so ids of other companies' invitations reveal nothing), one that is no longer `SENT` or has expired, and a
company that already accepted another invitation (*decision:* a company can only receive the discount once anyway,
so linking it to more than one inviter has no meaning). It locks the invitation and the company's accepted
invitations with `FOR UPDATE`, so two simultaneous accepts cannot both succeed.

**Transaction:** like `sp_start_trial`, both procedures have **no own `START TRANSACTION`**; they run inside the
service's `@Transactional` method, and the `FOR UPDATE` locks are held until Spring commits.

The discount itself is **not** started here: `sp_activate_invitation_discount` (section 6) is called when the invited
company changes from its trial to a paid licence (next task, V407).

## 9. Stored procedure: `sp_change_licence_level` (V407)

Use case: the company administrator manages the licence. `PUT /api/v1/licence` calls
`sp_change_licence_level(company_id, level_code)`, which:

1. locks the company's ACTIVE licence (`FOR UPDATE`, REPEATABLE READ), so two changes for one company wait for each other;
2. refuses the level the company already pays for (turning a trial into the same level as a paid licence is allowed);
3. refuses a **downgrade** while the company has more vehicles or active drivers than the new level allows,
   with a message that says how many there are and what the limit is (active orders are added once the order tables exist);
4. ends the old licence today (`EXPIRED`, kept as history because invoices refer to it) and starts a paid licence on the
   new level, **in one transaction**. The UNIQUE "one ACTIVE licence per company" (section 3) is the safety net.

**Transaction:** this procedure has its **own** `START TRANSACTION`, so the API calls it *outside* a Spring
transaction (`LicenceServiceImpl.changeLevel` is deliberately not `@Transactional`).

**Invitation discount:** if the company accepted an invitation (section 8), the service then calls
`sp_activate_invitation_discount` (section 6): **10% for 3 months for both companies**. That is a second transaction
after the licence change has been committed. *Decision:* if the discount fails, the paid licence must not be undone
(the customer did pay); the error is logged and the activation can be repeated, because the invitation stays `ACCEPTED`.

## 10. Transport orders and the route (V300)

| Rule | How | Where |
|---|---|---|
| Status has known values | `CHECK (status IN ('PLANNED','ASSIGNED','IN_TRANSIT','COMPLETED','CANCELLED'))` | V300 |
| Weight is positive, delivery not before pickup, pickup and delivery differ | `CHECK` constraints | V300 |
| An order on its way has a vehicle **and** a driver | `CHECK (status IN ('PLANNED','CANCELLED') OR (vehicle_id IS NOT NULL AND driver_user_id IS NOT NULL))` | V300 |
| `completed_at` is set exactly when the order is COMPLETED | `CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL))` | V300 |
| One departure and one arrival per order, any number of stopovers | Generated column `single_stop_key` (= stop type for DEPARTURE/ARRIVAL, NULL for STOPOVER) + `UNIQUE (order_id, single_stop_key)`; same idea as the one-active-licence rule (section 3) | V300 |
| Orders and stops keep their history | All foreign keys `ON DELETE RESTRICT`; the API has no DELETE on orders and no UPDATE/DELETE on stops. A vehicle or driver with orders cannot be deleted. | V300, V302 |

## 11. Triggers (V301)

The use case requires *"a trigger that automatically marks an order as completed when its arrival at the delivery
location is recorded"*. Triggers are used because these rules need **other tables**, which a `CHECK` cannot read,
and they must hold however the data is changed (API, a senior employee in DBeaver, a script).

| Trigger | When | What it does |
|---|---|---|
| `trg_stop_after_insert` | After a route stop is recorded | **DEPARTURE** → order `IN_TRANSIT`, vehicle `IN_USE`. **ARRIVAL** → order `COMPLETED` with `completed_at`, vehicle `AVAILABLE`. Runs in the same transaction as the insert: the stop and the status change are saved together or not at all. |
| `trg_stop_before_insert` | Before a route stop is recorded | Only the order's own driver may record. DEPARTURE only on an `ASSIGNED` order; STOPOVER and ARRIVAL only while `IN_TRANSIT` (so never after completion). Locks the order row (`FOR UPDATE`), so two recordings at once are handled one after the other. |
| `trg_order_before_insert`, `trg_order_before_update` | Before an order is saved | Through `sp_check_order_assignment`: vehicle, driver and warehouse belong to the order's company, the driver is an active `DRIVER`, the weight fits in the vehicle. The update trigger also refuses any change to a COMPLETED or CANCELLED order and moving an order to another company. |

The shared checks are in one procedure (`sp_check_order_assignment`) so the INSERT and UPDATE triggers cannot drift
apart. The API does the same checks first for friendly messages; the triggers are the safety net. A broken rule
comes back as `SIGNAL SQLSTATE '45000'` with a readable message (409 in the API).

**Tested** (MySQL 8, fresh database with all migrations): a vehicle, driver or warehouse of another company,
a planner as driver, an overweight load, ASSIGNED without a driver, the same pickup and delivery address,
arrival before departure, a second departure, the wrong driver, a stop after completion and a change to a completed
order are all refused; departure → stopovers → arrival completes the order and frees the vehicle.
