#!/bin/bash
# Restores a FleetMaster backup. Steps and examples: docs/backup-recovery.md
#   restore.sh <file.sql.gz>                         back to the moment of that backup
#   restore.sh <file.sql.gz> "2026-12-30 14:25:00"   that backup + all changes up to this time
set -euo pipefail

# Whatever stops the script early: say clearly that the restore is not finished
FINISHED=no
trap '[ "$FINISHED" = yes ] || echo "*** RESTORE NOT FINISHED: read the message above and run it again ***"' EXIT

DB_HOST="${DB_HOST:-db}"
DB_NAME="${DB_NAME:-fleetmaster}"
BACKUP_DIR="${BACKUP_DIR:-/backups}"
FILE="${1:?Usage: restore.sh <file.sql.gz> [\"YYYY-MM-DD HH:MM:SS\"]}"
STOP_AT="${2:-}"

gzip -t "$FILE"     # stop here if the file is damaged, before anything is deleted

if [ -n "$STOP_AT" ]; then
    # First save the newest changes
    bash "$(dirname "$0")/backup.sh" binlog

    # The first lines of the backup say on which server and at which log position it was made
    HEADER="$(zcat "$FILE" | head -n 60 || true)"
    LOG_DIR="$BACKUP_DIR/binlog/$(sed -n 's/^-- server_uuid=//p' <<< "$HEADER")"
    START_FILE="$(sed -n "s/.*_LOG_FILE='\([^']*\)'.*/\1/p" <<< "$HEADER")"
    START_POS="$(sed -n 's/.*_LOG_POS=\([0-9]*\).*/\1/p' <<< "$HEADER")"

    LOGS=()
    for log_file in "$LOG_DIR"/mysql-bin.[0-9]*; do
        [[ "$(basename "$log_file")" < "$START_FILE" ]] || LOGS+=("$log_file")
    done
    [ -n "$START_POS" ] && [ "${#LOGS[@]}" -gt 0 ] || { echo "No binary logs found for this backup."; exit 1; }
fi

# Asks for the password, unless it was given with: docker compose run -e ROOT_PWD=...
if [ -z "${ROOT_PWD:-}" ]; then
    read -rsp "MySQL root password: " ROOT_PWD; echo
fi
# sql_log_bin=0: the restore itself must not end up in the binary log
root_sql() { MYSQL_PWD="$ROOT_PWD" mysql -h "$DB_HOST" -u root --init-command="SET SESSION sql_log_bin = 0, lock_wait_timeout = 30" "$@"; }

# Also checks the password: a failed login stops the script here
API_CONNECTIONS="$(root_sql -N -B -e "SELECT COUNT(*) FROM information_schema.processlist WHERE user = 'api_user_account'")"
if [ "$API_CONNECTIONS" -gt 0 ]; then
    echo "The API is still connected. Run first: docker compose stop api"
    exit 1
fi

read -rp "This REPLACES database $DB_NAME with $FILE. Type yes to continue: " ANSWER
[ "$ANSWER" = "yes" ] || { echo "Stopped, nothing changed."; exit 1; }

# An open transaction, for example in DBeaver, would block DROP DATABASE: close all other connections
for id in $(root_sql -N -B -e "SELECT id FROM information_schema.processlist
                               WHERE id <> CONNECTION_ID() AND user NOT IN ('event_scheduler', 'system user')"); do
    root_sql -e "KILL $id" 2> /dev/null || true     # it may already be gone
done

echo "Restoring..."
root_sql -e "DROP DATABASE IF EXISTS $DB_NAME; CREATE DATABASE $DB_NAME"
zcat "$FILE" | root_sql "$DB_NAME"
echo "Backup restored."

if [ -n "$STOP_AT" ]; then
    mysqlbinlog --disable-log-bin --database="$DB_NAME" --start-position="$START_POS" \
                --stop-datetime="$STOP_AT" "${LOGS[@]}" | root_sql
    echo "Changes replayed up to $STOP_AT."
fi

root_sql -t -e "SELECT (SELECT COUNT(*) FROM $DB_NAME.company)         AS companies,
                       (SELECT COUNT(*) FROM $DB_NAME.user_account)    AS users,
                       (SELECT COUNT(*) FROM $DB_NAME.transport_order) AS orders,
                       (SELECT COUNT(*) FROM $DB_NAME.invoice)         AS invoices"

# The old backups no longer match the restored database: start a new series
bash "$(dirname "$0")/backup.sh" full
FINISHED=yes
echo "*** RESTORE FINISHED. Start the API again: docker compose start api ***"
