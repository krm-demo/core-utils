#!/bin/bash
# The demo of db-tool (#308): connect to a PostgreSQL and look at the statements it ran most, recorded by th-tool.
#
# A database on a cloud VM (EC2, Compute Engine) is reached through an SSH tunnel, so its port stays closed:
#   ssh -N -L 55432:localhost:5432 <user>@<host> &
# and then the URL is the same as here, jdbc:postgresql://127.0.0.1:55432/<database>.
# The recording in this folder was made on a throwaway local PostgreSQL 14 with the extension pg_stat_statements
# (shared_preload_libraries = 'pg_stat_statements'), on port 55432.
#
# The filters leave out what db-tool itself sends: SET application_name, BEGIN READ ONLY and ROLLBACK.
#
# Run:  DB_TOOL_PASSWORD=... db-tool/examples/pg-stat-statements/demo.sh | th-tool record --play -o demo.svg
set -euo pipefail
DB_TOOL="${DB_TOOL:-db-tool}"
export DB_TOOL_URL="${DB_TOOL_URL:-jdbc:postgresql://127.0.0.1:55432/postgres}" DB_TOOL_USER="${DB_TOOL_USER:-demo}"

typed() {   # shows a command as if it were typed
    printf '\033[1;32m$\033[0m '
    local text="$1" i
    for ((i = 0; i < ${#text}; i++)); do printf '%s' "${text:i:1}"; sleep 0.02; done
    printf '\n'
    sleep 0.4
}

typed 'export DB_TOOL_URL=jdbc:postgresql://127.0.0.1:55432/postgres DB_TOOL_USER=demo   # the password: $DB_TOOL_PASSWORD'
sleep 0.6
typed 'db-tool query "select current_user, current_database(), current_setting('"'"'server_version'"'"')"'
"$DB_TOOL" query --color always "select current_user, current_database(), current_setting('server_version') as version"
sleep 1.5
STATEMENTS="select calls, round(mean_exec_time::numeric, 2) as mean_ms, rows, left(regexp_replace(query, '\s+', ' ', 'g'), 48) as query from pg_stat_statements where dbid = (select oid from pg_database where datname = current_database()) and query not like '%pg_stat_statements%' and query not like 'SET application_name%' and query not like 'BEGIN%' and query <> 'ROLLBACK' order by calls desc, mean_exec_time desc limit 8"
typed 'db-tool query "select calls, mean_exec_time, rows, query from pg_stat_statements order by calls desc limit 8"'
"$DB_TOOL" query --color always "$STATEMENTS"
sleep 3
typed 'db-tool query -o statements.html "..."   # the same as a page: sorting, filters'
"$DB_TOOL" query -o "${OUT:-.}/statements.html" "$STATEMENTS"
sleep 1
typed 'db-tool query -o statements.svg --page-rows 4 --order-by MEAN_MS:desc "..."'
"$DB_TOOL" query -o "${OUT:-.}/statements.svg" --page-rows 4 --order-by mean_ms:desc --title "pg_stat_statements" "$STATEMENTS"
sleep 2
