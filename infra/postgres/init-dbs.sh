#!/bin/sh
set -e

create_service_db() {
    db_name="$1"
    db_user="$2"
    db_pass="$3"

    psql -v ON_ERROR_STOP=1 \
        --username "$POSTGRES_USER" \
        --dbname "$POSTGRES_DB" \
        -v db_name="$db_name" \
        -v db_user="$db_user" \
        -v db_pass="$db_pass" <<'EOSQL'
CREATE USER :"db_user" WITH PASSWORD :'db_pass';
CREATE DATABASE :"db_name" OWNER :"db_user";
REVOKE ALL ON DATABASE :"db_name" FROM PUBLIC;
GRANT ALL PRIVILEGES ON DATABASE :"db_name" TO :"db_user";
EOSQL
}

create_service_db "palinsesto_db" "$PALINSESTO_DB_USER" "$PALINSESTO_DB_PASS"
create_service_db "eventi_db" "$EVENTI_DB_USER" "$EVENTI_DB_PASS"
create_service_db "biglietteria_db" "$BIGLIETTERIA_DB_USER" "$BIGLIETTERIA_DB_PASS"
