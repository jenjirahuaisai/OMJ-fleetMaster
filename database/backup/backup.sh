#!/bin/bash
# FleetMaster backups. Runs in the "backup" container (docker-compose.yml), protocol: docs/backup-recovery.md
#   backup.sh full     one full backup now
#   backup.sh binlog   copy the finished binary logs now
#   backup.sh loop     what the container does: a full backup every day, binary logs every hour
set -euo pipefail

DB_HOST="${DB_HOST:-db}"
DB_USER="${DB_USER:-backup_user}"          # the password comes from the environment variable MYSQL_PWD
DB_NAME="${DB_NAME:-fleetmaster}"
BACKUP_DIR="${BACKUP_DIR:-/backups}"
DATA_DIR="${DATA_DIR:-/var/lib/mysql}"     # read-only: only used to copy the binary logs

KEEP_DAILY_DAYS=30
KEEP_MONTHLY_DAYS=365
KEEP_BINLOG_DAYS=31

sql() { mysql -h "$DB_HOST" -u "$DB_USER" -N -B -e "$1"; }
log() { echo "$(date '+%Y-%m-%d %H:%M:%S') $*"; }

# The dump of one database does not contain rights. Without this part the API would get
# "access denied" after a restore, because Flyway does not run its old GRANTs again.
dump_grants()
{
    local account
    sql "SELECT CONCAT(QUOTE(user), '@', QUOTE(host)) FROM mysql.user
         WHERE user <> 'root' AND user NOT LIKE 'mysql.%'" | while read -r account; do
        sql "SHOW GRANTS FOR $account" | sed 's/$/;/'
    done
}

full_backup()
{
    mkdir -p "$BACKUP_DIR/daily" "$BACKUP_DIR/monthly"
    local name="fleetmaster_$(date +%Y%m%d_%H%M%S)"
    local file="$BACKUP_DIR/daily/$name.sql.gz"

    # --single-transaction: a consistent snapshot (InnoDB) while users keep working
    # --source-data=2:      writes the binary log position as a comment, the start for point-in-time recovery
    {
        echo "-- server_uuid=$(sql 'SELECT @@server_uuid')"
        mysqldump -h "$DB_HOST" -u "$DB_USER" --single-transaction --source-data=2 \
                  --routines --triggers --no-tablespaces "$DB_NAME"
        echo "-- Rights"
        dump_grants
        echo "-- Backup complete"
    } | gzip > "$file.tmp"

    # Only a complete, readable file gets its final name
    gzip -t "$file.tmp"
    zcat "$file.tmp" | tail -n 1 | grep -q "Backup complete"
    mv "$file.tmp" "$file"

    # The first backup of a month is kept longer
    if ! ls "$BACKUP_DIR/monthly/fleetmaster_$(date +%Y%m)"*.sql.gz > /dev/null 2>&1; then
        cp "$file" "$BACKUP_DIR/monthly/"
    fi

    find "$BACKUP_DIR/daily"   -name '*.sql.gz' -mtime +"$KEEP_DAILY_DAYS"   -delete
    find "$BACKUP_DIR/monthly" -name '*.sql.gz' -mtime +"$KEEP_MONTHLY_DAYS" -delete
    log "Full backup: $file ($(du -h "$file" | cut -f1))"
}

binlog_backup()
{
    # One folder per server: a new volume starts counting at mysql-bin.000001 again
    local target="$BACKUP_DIR/binlog/$(sql 'SELECT @@server_uuid')"
    local file count=0
    mkdir -p "$target"

    sql "FLUSH BINARY LOGS"     # close the current log, so everything up to now can be copied
    for file in $(sql "SHOW BINARY LOGS" | cut -f1 | head -n -1); do
        if [ ! -f "$target/$file" ]; then
            cp "$DATA_DIR/$file" "$target/$file.tmp"
            mv "$target/$file.tmp" "$target/$file"
            count=$((count + 1))
        fi
    done
    find "$BACKUP_DIR/binlog" -type f -mtime +"$KEEP_BINLOG_DAYS" -delete
    log "Binary logs copied: $count"
}

backup_loop()
{
    while true; do
        # Wait until Flyway has built the database (first start)
        if [ "$(sql "SELECT COUNT(*) FROM $DB_NAME.transport_order" 2> /dev/null || echo none)" = "none" ]; then
            log "Database is not ready yet"
            sleep 30
            continue
        fi
        # Daily full backup after 02:00; also catches up when the server was off at night
        if [ "$(date +%-H)" -ge 2 ] && ! ls "$BACKUP_DIR/daily/fleetmaster_$(date +%Y%m%d)"_*.sql.gz > /dev/null 2>&1; then
            bash "$0" full || log "ERROR: full backup failed"
        fi
        bash "$0" binlog || log "ERROR: copying the binary logs failed"
        sleep 3600
    done
}

case "${1:-}" in
    full)   full_backup ;;
    binlog) binlog_backup ;;
    loop)   backup_loop ;;
    *)      echo "Usage: backup.sh full | binlog | loop"; exit 1 ;;
esac