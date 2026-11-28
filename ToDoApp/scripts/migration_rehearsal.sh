#!/usr/bin/env bash
# Rehearses every supported Room upgrade path (1..6 -> 7) on throwaway SQLite databases.
# It proves legacy rows survive, signed-in rows are staged for upload, guest rows stay local,
# and the final physical schema exactly matches Room's exported schema for version 7.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
SQL_FILE="$SCRIPT_DIR/migration_rehearsal.sql"
SCHEMA_JSON="$SCRIPT_DIR/../app/schemas/com.oibsip.todoapp.AppDatabase/7.json"
TMP_DIR="$(mktemp -d /tmp/opencode/eto-migration-XXXXXX)"
trap 'rm -rf "$TMP_DIR"' EXIT

for tool in sqlite3 python3; do
  if ! command -v "$tool" >/dev/null 2>&1; then
    echo "$tool is required for the migration rehearsal" >&2
    exit 1
  fi
done

if [[ ! -f "$SCHEMA_JSON" ]]; then
  echo "Missing exported Room schema: $SCHEMA_JSON" >&2
  exit 1
fi

extract_section() {
  local section="$1"
  awk -v section="$section" '
    $0 == "-- @SECTION " section { include = 1; next }
    /^-- @SECTION / { include = 0 }
    include { print }
  ' "$SQL_FILE"
}

build_rehearsal() {
  local start_version="$1"
  local script="$TMP_DIR/from-$start_version.sql"
  {
    echo 'PRAGMA foreign_keys = ON;'
    echo
    extract_section seed
    local version
    for ((version = 1; version < start_version; version++)); do
      extract_section "migration_${version}_$((version + 1))"
    done
    for ((version = start_version; version <= 6; version++)); do
      extract_section "migration_${version}_$((version + 1))"
    done
  } > "$script"
}

assert_data() {
  local db="$1"
  local start_version="$2"
  local actual
  actual="$(sqlite3 -noheader "$db" <<'SQL'
SELECT
  (SELECT COUNT(*) FROM tasks),
  (SELECT COUNT(*) FROM profiles),
  (SELECT COUNT(*) FROM goals),
  (SELECT COUNT(*) FROM targets),
  (SELECT COUNT(*) FROM milestones),
  (SELECT COUNT(*) FROM plans),
  (SELECT COUNT(*) FROM plan_steps),
  (SELECT COUNT(*) FROM notes),
  (SELECT syncStatus FROM tasks WHERE id = 't1'),
  (SELECT syncStatus FROM tasks WHERE id = 't2'),
  (SELECT syncStatus FROM tasks WHERE id = 't3'),
  (SELECT lastSyncedAt FROM tasks WHERE id = 't3'),
  (SELECT syncStatus FROM targets WHERE id = 'tg1'),
  (SELECT syncStatus FROM milestones WHERE id = 'm1'),
  (SELECT syncStatus FROM plan_steps WHERE id = 's1'),
  (SELECT reminderAt FROM goals WHERE id = 'g1'),
  (SELECT lastSyncedAt FROM goals WHERE id = 'g1'),
  (SELECT COUNT(*) FROM tasks WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE'))
    + (SELECT COUNT(*) FROM goals WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE'))
    + (SELECT COUNT(*) FROM targets WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE'))
    + (SELECT COUNT(*) FROM milestones WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE'))
    + (SELECT COUNT(*) FROM plans WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE'))
    + (SELECT COUNT(*) FROM plan_steps WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE'))
    + (SELECT COUNT(*) FROM notes WHERE ownerId = 'uid-1' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE')),
  (SELECT COUNT(*) FROM tasks WHERE ownerId = 'guest' AND syncStatus IN ('PENDING_UPLOAD','PENDING_DELETE')),
  (SELECT COUNT(*) FROM sqlite_master WHERE type = 'index' AND name LIKE 'index_%');
SQL
  )"
  local expected='3|2|1|1|1|1|1|1|PENDING_UPLOAD|LOCAL_ONLY|SYNCED|99|PENDING_UPLOAD|PENDING_UPLOAD|PENDING_UPLOAD|0|0|7|0|29'
  if [[ "$actual" != "$expected" ]]; then
    echo "[$start_version -> 7] Unexpected data summary: $actual" >&2
    echo "Expected: $expected" >&2
    exit 1
  fi

  local legacy_task
  legacy_task="$(sqlite3 -noheader "$db" <<'SQL'
SELECT id || ':' || IFNULL(ownerId, 'NULL') || ':' || IFNULL(ownerType, 'NULL')
       || ':' || IFNULL(title, 'NULL') || ':' || IFNULL(status, 'NULL')
       || ':' || priority || ':' || dueDate || ':' || completed || ':'
       || createdAt || ':' || updatedAt || ':' || IFNULL(syncStatus, 'NULL')
       || ':' || lastSyncedAt || ':' || IFNULL(goalId, 'NULL') || ':'
       || IFNULL(targetId, 'NULL') || ':' || completedAt || ':' || reminderAt
       || ':' || IFNULL(planId, 'NULL') || ':' || IFNULL(planStepId, 'NULL')
FROM tasks WHERE id = 't1';
SQL
  )"
  local expected_legacy_task='t1:uid-1:account:Legacy account task:PENDING:1:0:0:100:100:PENDING_UPLOAD:0:NULL:NULL:0:0:NULL:NULL'
  if [[ "$legacy_task" != "$expected_legacy_task" ]]; then
    echo "[$start_version -> 7] Legacy task changed: $legacy_task" >&2
    echo "Expected: $expected_legacy_task" >&2
    exit 1
  fi

  local goal target milestone plan step note
  goal="$(sqlite3 -noheader "$db" "SELECT id || ':' || IFNULL(ownerId,'NULL') || ':' || IFNULL(ownerType,'NULL') || ':' || IFNULL(title,'NULL') || ':' || IFNULL(description,'NULL') || ':' || IFNULL(category,'NULL') || ':' || IFNULL(status,'NULL') || ':' || startDate || ':' || deadline || ':' || archived || ':' || createdAt || ':' || updatedAt || ':' || completedAt || ':' || IFNULL(syncStatus,'NULL') || ':' || lastSyncedAt || ':' || reminderAt FROM goals WHERE id = 'g1';")"
  target="$(sqlite3 -noheader "$db" "SELECT id || ':' || IFNULL(goalId,'NULL') || ':' || IFNULL(ownerId,'NULL') || ':' || IFNULL(title,'NULL') || ':' || IFNULL(description,'NULL') || ':' || targetValue || ':' || currentValue || ':' || IFNULL(unit,'NULL') || ':' || deadline || ':' || completed || ':' || createdAt || ':' || updatedAt || ':' || IFNULL(syncStatus,'NULL') || ':' || lastSyncedAt FROM targets WHERE id = 'tg1';")"
  milestone="$(sqlite3 -noheader "$db" "SELECT id || ':' || IFNULL(goalId,'NULL') || ':' || IFNULL(ownerId,'NULL') || ':' || IFNULL(title,'NULL') || ':' || IFNULL(description,'NULL') || ':' || dueDate || ':' || completed || ':' || completedAt || ':' || createdAt || ':' || updatedAt || ':' || reminderAt || ':' || IFNULL(syncStatus,'NULL') || ':' || lastSyncedAt FROM milestones WHERE id = 'm1';")"
  plan="$(sqlite3 -noheader "$db" "SELECT id || ':' || IFNULL(ownerId,'NULL') || ':' || IFNULL(ownerType,'NULL') || ':' || IFNULL(title,'NULL') || ':' || IFNULL(description,'NULL') || ':' || IFNULL(objective,'NULL') || ':' || IFNULL(type,'NULL') || ':' || IFNULL(goalId,'NULL') || ':' || priority || ':' || startDate || ':' || endDate || ':' || archived || ':' || createdAt || ':' || updatedAt || ':' || completedAt || ':' || IFNULL(syncStatus,'NULL') || ':' || lastSyncedAt || ':' || reminderAt FROM plans WHERE id = 'p1';")"
  step="$(sqlite3 -noheader "$db" "SELECT id || ':' || IFNULL(planId,'NULL') || ':' || IFNULL(ownerId,'NULL') || ':' || IFNULL(title,'NULL') || ':' || IFNULL(description,'NULL') || ':' || priority || ':' || dueDate || ':' || completed || ':' || completedAt || ':' || IFNULL(taskId,'NULL') || ':' || position || ':' || createdAt || ':' || updatedAt || ':' || IFNULL(syncStatus,'NULL') || ':' || lastSyncedAt FROM plan_steps WHERE id = 's1';")"
  note="$(sqlite3 -noheader "$db" "SELECT id || ':' || IFNULL(ownerId,'NULL') || ':' || IFNULL(ownerType,'NULL') || ':' || IFNULL(title,'NULL') || ':' || IFNULL(body,'NULL') || ':' || IFNULL(category,'NULL') || ':' || IFNULL(tags,'NULL') || ':' || pinned || ':' || IFNULL(goalId,'NULL') || ':' || IFNULL(planId,'NULL') || ':' || IFNULL(taskId,'NULL') || ':' || createdAt || ':' || updatedAt || ':' || IFNULL(syncStatus,'NULL') || ':' || lastSyncedAt FROM notes WHERE id = 'n1';")"

  assert_equal "$start_version" "goal" "$goal" 'g1:uid-1:account:Legacy goal:desc:Health:IN_PROGRESS:100:200:0:100:100:0:PENDING_UPLOAD:0:0'
  assert_equal "$start_version" "target" "$target" 'tg1:g1:uid-1:Legacy target:desc:10.0:2.0:kg:200:0:100:100:PENDING_UPLOAD:0'
  assert_equal "$start_version" "milestone" "$milestone" 'm1:g1:uid-1:Legacy milestone:desc:150:0:0:100:100:0:PENDING_UPLOAD:0'
  assert_equal "$start_version" "plan" "$plan" 'p1:uid-1:account:Legacy plan:desc:obj:DAILY:g1:1:100:300:0:100:100:0:PENDING_UPLOAD:0:0'
  assert_equal "$start_version" "plan step" "$step" 's1:p1:uid-1:Legacy step:desc:1:150:0:0:t1:0:100:100:PENDING_UPLOAD:0'
  assert_equal "$start_version" "note" "$note" 'n1:uid-1:account:Legacy note:body:Ideas:tag:0:g1:p1:t1:100:100:PENDING_UPLOAD:0'
}

assert_equal() {
  local start_version="$1" label="$2" actual="$3" expected="$4"
  if [[ "$actual" != "$expected" ]]; then
    echo "[$start_version -> 7] $label changed: $actual" >&2
    echo "Expected: $expected" >&2
    exit 1
  fi
}

assert_schema() {
  python3 - "$1" "$SCHEMA_JSON" <<'PY'
import json
import re
import sqlite3
import sys

db_path, schema_path = sys.argv[1], sys.argv[2]
with open(schema_path, encoding="utf-8") as handle:
    schema = json.load(handle)

database = schema["database"]
if database.get("version") != 7:
    raise SystemExit(f"Expected Room schema version 7, found {database.get('version')}")

conn = sqlite3.connect(db_path)
entities = {entity["tableName"]: entity for entity in database["entities"]}
db_tables = {
    row[0]
    for row in conn.execute("SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'sqlite_%'")
}
if db_tables != set(entities):
    raise SystemExit(f"Table set mismatch: extra={sorted(db_tables - set(entities))} missing={sorted(set(entities) - db_tables)}")


def norm_sql(sql, table):
    sql = sql.replace("${TABLE_NAME}", table).replace("IF NOT EXISTS", "")
    return re.sub(r"\s+", " ", sql).strip().rstrip(";").casefold()


for table, entity in sorted(entities.items()):
    primary_key = entity.get("primaryKey", {})
    if primary_key.get("autoGenerate"):
        raise SystemExit(f"{table}: autoGenerate primary key is not expected")
    pk_columns = primary_key.get("columnNames", [])
    pk_positions = {name: index + 1 for index, name in enumerate(pk_columns)}

    expected_columns = []
    for field in entity["fields"]:
        if field.get("defaultValue") is not None:
            raise SystemExit(f"{table}.{field['columnName']}: Room expects no default, JSON has {field['defaultValue']!r}")
        expected_columns.append((
            field["columnName"],
            field["affinity"],
            1 if field.get("notNull") else 0,
            None,
            pk_positions.get(field["columnName"], 0),
        ))
    actual_columns = [
        (row[1], row[2], row[3], row[4], row[5])
        for row in conn.execute(f"PRAGMA table_info(`{table}`)")
    ]
    if actual_columns != expected_columns:
        raise SystemExit(f"{table}: column mismatch\n expected={expected_columns}\n actual={actual_columns}")

    expected_fks = sorted(
        (
            tuple(fk["columns"]),
            fk["table"],
            tuple(fk["referencedColumns"]),
            fk.get("onUpdate", "NO ACTION"),
            fk.get("onDelete", "NO ACTION"),
        )
        for fk in entity.get("foreignKeys", [])
    )
    fk_groups = {}
    for row in conn.execute(f"PRAGMA foreign_key_list(`{table}`)"):
        fk_groups.setdefault(row[0], []).append(row)
    actual_fks = []
    for rows in fk_groups.values():
        first = rows[0]
        actual_fks.append((
            tuple(row[3] for row in rows),
            first[2],
            tuple(row[4] for row in rows),
            first[5],
            first[6],
        ))
    if sorted(actual_fks) != expected_fks:
        raise SystemExit(f"{table}: foreign key mismatch\n expected={expected_fks}\n actual={sorted(actual_fks)}")

    expected_indexes = sorted(
        (
            index["name"],
            bool(index.get("unique")),
            tuple(index["columnNames"]),
            norm_sql(index["createSql"], table),
        )
        for index in entity.get("indices", [])
    )
    actual_indexes = []
    for row in conn.execute(f"PRAGMA index_list(`{table}`)"):
        name = row[1]
        if name.startswith("sqlite_autoindex_"):
            continue
        columns = tuple(info[2] for info in conn.execute(f"PRAGMA index_info(`{name}`)"))
        sql_row = conn.execute(
            "SELECT sql FROM sqlite_master WHERE type = 'index' AND name = ?", (name,)
        ).fetchone()
        actual_indexes.append((name, bool(row[2]), columns, norm_sql(sql_row[0], table)))
    if sorted(actual_indexes) != expected_indexes:
        raise SystemExit(f"{table}: index mismatch\n expected={expected_indexes}\n actual={sorted(actual_indexes)}")

violations = list(conn.execute("PRAGMA foreign_key_check"))
if violations:
    raise SystemExit(f"Foreign key violations after migration: {violations}")
conn.close()
print(f"Schema contract: {len(entities)} tables, columns, defaults, PKs, FKs and indexes match {schema_path}")
PY
}

for start_version in 1 2 3 4 5 6; do
  db="$TMP_DIR/from-$start_version.db"
  build_rehearsal "$start_version"
  sqlite3 "$db" < "$TMP_DIR/from-$start_version.sql"
  assert_data "$db" "$start_version"
  assert_schema "$db"
  echo "Upgrade $start_version -> 7: data preserved, schema matches Room."
done

echo "Migration rehearsal assertions passed for all supported upgrade paths."
