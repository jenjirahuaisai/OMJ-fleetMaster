# Backup and recovery protocol

## 1. What FleetMaster needs

| Requirement | Choice | Why |
|---|---|---|
| Maximum data loss (RPO) | 1 hour | Orders and route progress change all day. Planners can re-enter one hour, not a whole day. |
| Maximum recovery time (RTO) | 1 hour | Drivers and planners cannot work without the system. |
| Availability during a backup | No downtime | Drivers also record routes at night. |
| Complete | Data, views, procedures, triggers **and rights** | Without the rights the API gets "access denied" after a restore. |

## 2. Backup strategy

| Type | Frequency | How |
|---|---|---|
| Full backup | Daily after 02:00 | `mysqldump --single-transaction`: a consistent snapshot without blocking users |
| Incremental backup | Every hour | A copy of the MySQL binary logs, which contain every change |

**Why this combination:** a daily full backup alone could lose 24 hours of work. A full backup every hour
would store the same data again and again. The binary logs are small and make it possible to go back to a
moment between two backups (point-in-time recovery).

**Why a logical backup (`mysqldump`):** the database is small, so it is fast enough. The file is readable
and does not depend on the files of one server. For a much larger database a physical backup would be faster.

The `backup` container does this automatically. It uses its own account, `backup_user`, which can read but
not change data. A backup only gets its final name after a check that the file is complete.

The container has its own image (`database/backup/Dockerfile`), because the official `mysql:8.4` image
does not contain `mysqlbinlog`. That tool replays the binary logs during a point-in-time recovery.

## 3. Storage and retention

| Backup | Where | Kept for |
|---|---|---|
| Daily full | `backups/daily` | 30 days |
| Monthly (first of the month) | `backups/monthly` | 1 year |
| Binary logs | `backups/binlog/<server id>` | 31 days (also 7 days on the server itself) |

- In this project, `backups/` is a folder on the host, outside the database volume. It survives
  `docker compose down -v` and is not in Git.
- **In production** the folder must also be copied every hour to an encrypted location at another site.
  Otherwise a fire or a broken server destroys both the database and its backups.
- Backups contain personal data, so only administrators may open the folder.
- Invoices must be kept for 7 years by Dutch tax law. They stay in the database itself for that; backups
  are for recovery, not an archive.

## 4. Recovery, step by step

Choose the scenario:

| What happened | Use |
|---|---|
| Wrong UPDATE/DELETE, the server still works | A, with a time just before the mistake |
| Server or volume lost | B |

### A. Undo a mistake (point-in-time recovery)

1. Stop the API, so nobody changes data: `docker compose stop api`
2. Find the last full backup **before** the mistake: `dir backups\daily`
3. Restore to just before the mistake:
   ```
   docker compose run --rm --entrypoint bash backup /scripts/restore.sh /backups/daily/<file>.sql.gz "2026-12-30 14:25:00"
   ```
4. Enter the root password and type `yes`.
5. Check the numbers the script shows.
6. Start the API: `docker compose start api`
7. Log in and check an order and a licence. Changes made after the chosen time must be entered again.

### B. Server or volume lost

1. Put the `backups` folder next to `docker-compose.yml` on the new server.
2. Start only the database, which creates the accounts: `docker compose up -d db`
3. Restore the newest backup. Add the current time to also replay the binary logs:
   ```
   docker compose run --rm --entrypoint bash backup /scripts/restore.sh /backups/daily/<file>.sql.gz "2026-12-30 18:00:00"
   ```
4. Enter the root password, type `yes` and check the numbers.
5. Start everything: `docker compose up -d`. Flyway sees that all migrations are already there.

## 5. Checking the backups

- Daily: `docker compose logs backup` must show a full backup and no `ERROR`.
- Every three months: a complete restore test (scenario B) on a test machine. A backup that was never
  restored is not proven to work.

| Test date | Scenario | Result | Time needed |
|---|---|---|---|
| 2026-12-30 | A | Deleted all route stops, restored to 19:33:00: all 3 rows back, API login works | about 5 minutes |
