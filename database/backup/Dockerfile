# The official mysql:8.4 image has no mysqlbinlog, which point-in-time recovery needs.
# Ubuntu 26.04 has all tools for MySQL 8.4: mysql + mysqldump (client), mysqlbinlog (server-core).
FROM ubuntu:26.04

# tzdata: without it TZ=Europe/Amsterdam is ignored and recovery times would be wrong
RUN apt-get update \
    && apt-get install -y --no-install-recommends mysql-client-core mysql-server-core tzdata \
    && rm -rf /var/lib/apt/lists/*