package com.oibsip.todoapp;

import androidx.room.migration.Migration;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * Verifies that the exported Room schema and the registered migration chain agree on the exact
 * shape of every table. The physical-device failures were caused by defaults and nullability left
 * by already shipped migrations; each replacement table must match Room's generated schema.
 */
public class RoomMigrationSchemaTest {

    private static final String SCHEMA_FILE = "schemas/com.oibsip.todoapp.AppDatabase/7.json";
    private static final String DATABASE_FILE = "src/main/java/com/oibsip/todoapp/AppDatabase.java";
    private static final String IMPL_FILE =
            "build/generated/ap_generated_sources/debug/out/com/oibsip/todoapp/AppDatabase_Impl.java";

    private static final Map<String, List<String>> EXPECTED_COLUMNS = new HashMap<>();
    private static final Map<String, List<String>> EXPECTED_INDEXES = new HashMap<>();
    private static final Map<String, List<String>> EXPECTED_FOREIGN_KEYS = new HashMap<>();

    static {
        EXPECTED_COLUMNS.put("tasks", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "ownerId:TEXT:0:undefined:0",
                "ownerType:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "description:TEXT:0:undefined:0",
                "category:TEXT:0:undefined:0",
                "priority:INTEGER:1:undefined:0",
                "dueDate:INTEGER:1:undefined:0",
                "completed:INTEGER:1:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0",
                "goalId:TEXT:0:undefined:0",
                "targetId:TEXT:0:undefined:0",
                "status:TEXT:0:undefined:0",
                "completedAt:INTEGER:1:undefined:0",
                "reminderAt:INTEGER:1:undefined:0",
                "planId:TEXT:0:undefined:0",
                "planStepId:TEXT:0:undefined:0"));
        EXPECTED_COLUMNS.put("profiles", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "ownerType:TEXT:0:undefined:0",
                "fullName:TEXT:0:undefined:0",
                "email:TEXT:0:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "synced:INTEGER:1:undefined:0"));
        EXPECTED_COLUMNS.put("goals", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "ownerId:TEXT:0:undefined:0",
                "ownerType:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "description:TEXT:0:undefined:0",
                "category:TEXT:0:undefined:0",
                "status:TEXT:0:undefined:0",
                "startDate:INTEGER:1:undefined:0",
                "deadline:INTEGER:1:undefined:0",
                "archived:INTEGER:1:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "completedAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0",
                "reminderAt:INTEGER:1:undefined:0"));
        EXPECTED_COLUMNS.put("targets", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "goalId:TEXT:0:undefined:0",
                "ownerId:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "description:TEXT:0:undefined:0",
                "targetValue:REAL:1:undefined:0",
                "currentValue:REAL:1:undefined:0",
                "unit:TEXT:0:undefined:0",
                "deadline:INTEGER:1:undefined:0",
                "completed:INTEGER:1:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0"));
        EXPECTED_COLUMNS.put("milestones", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "goalId:TEXT:0:undefined:0",
                "ownerId:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "description:TEXT:0:undefined:0",
                "dueDate:INTEGER:1:undefined:0",
                "completed:INTEGER:1:undefined:0",
                "completedAt:INTEGER:1:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "reminderAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0"));
        EXPECTED_COLUMNS.put("plans", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "ownerId:TEXT:0:undefined:0",
                "ownerType:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "description:TEXT:0:undefined:0",
                "objective:TEXT:0:undefined:0",
                "type:TEXT:0:undefined:0",
                "goalId:TEXT:0:undefined:0",
                "priority:INTEGER:1:undefined:0",
                "startDate:INTEGER:1:undefined:0",
                "endDate:INTEGER:1:undefined:0",
                "archived:INTEGER:1:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "completedAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0",
                "reminderAt:INTEGER:1:undefined:0"));
        EXPECTED_COLUMNS.put("plan_steps", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "planId:TEXT:0:undefined:0",
                "ownerId:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "description:TEXT:0:undefined:0",
                "priority:INTEGER:1:undefined:0",
                "dueDate:INTEGER:1:undefined:0",
                "completed:INTEGER:1:undefined:0",
                "completedAt:INTEGER:1:undefined:0",
                "taskId:TEXT:0:undefined:0",
                "position:INTEGER:1:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0"));
        EXPECTED_COLUMNS.put("notes", Arrays.asList(
                "id:TEXT:1:undefined:1",
                "ownerId:TEXT:0:undefined:0",
                "ownerType:TEXT:0:undefined:0",
                "title:TEXT:0:undefined:0",
                "body:TEXT:0:undefined:0",
                "category:TEXT:0:undefined:0",
                "tags:TEXT:0:undefined:0",
                "pinned:INTEGER:1:undefined:0",
                "goalId:TEXT:0:undefined:0",
                "planId:TEXT:0:undefined:0",
                "taskId:TEXT:0:undefined:0",
                "createdAt:INTEGER:1:undefined:0",
                "updatedAt:INTEGER:1:undefined:0",
                "syncStatus:TEXT:0:undefined:0",
                "lastSyncedAt:INTEGER:1:undefined:0"));

        EXPECTED_INDEXES.put("tasks", Arrays.asList(
                "index_tasks_ownerId:false:ownerId",
                "index_tasks_reminderAt:false:reminderAt",
                "index_tasks_syncStatus:false:syncStatus"));
        EXPECTED_INDEXES.put("profiles", Collections.emptyList());
        EXPECTED_INDEXES.put("goals", Arrays.asList(
                "index_goals_ownerId:false:ownerId",
                "index_goals_ownerId_archived:false:ownerId,archived",
                "index_goals_reminderAt:false:reminderAt",
                "index_goals_syncStatus:false:syncStatus"));
        EXPECTED_INDEXES.put("targets", Arrays.asList(
                "index_targets_goalId:false:goalId",
                "index_targets_ownerId:false:ownerId",
                "index_targets_syncStatus:false:syncStatus"));
        EXPECTED_INDEXES.put("milestones", Arrays.asList(
                "index_milestones_goalId:false:goalId",
                "index_milestones_ownerId:false:ownerId",
                "index_milestones_reminderAt:false:reminderAt",
                "index_milestones_syncStatus:false:syncStatus"));
        EXPECTED_INDEXES.put("plans", Arrays.asList(
                "index_plans_goalId:false:goalId",
                "index_plans_ownerId:false:ownerId",
                "index_plans_ownerId_archived:false:ownerId,archived",
                "index_plans_reminderAt:false:reminderAt",
                "index_plans_syncStatus:false:syncStatus"));
        EXPECTED_INDEXES.put("plan_steps", Arrays.asList(
                "index_plan_steps_planId:false:planId",
                "index_plan_steps_ownerId:false:ownerId",
                "index_plan_steps_syncStatus:false:syncStatus",
                "index_plan_steps_taskId:false:taskId"));
        EXPECTED_INDEXES.put("notes", Arrays.asList(
                "index_notes_goalId:false:goalId",
                "index_notes_ownerId:false:ownerId",
                "index_notes_ownerId_pinned_updatedAt:false:ownerId,pinned,updatedAt",
                "index_notes_planId:false:planId",
                "index_notes_syncStatus:false:syncStatus",
                "index_notes_taskId:false:taskId"));

        EXPECTED_FOREIGN_KEYS.put("targets", Collections.singletonList(
                "goalId->goals(id) ON UPDATE NO ACTION ON DELETE CASCADE"));
        EXPECTED_FOREIGN_KEYS.put("milestones", Collections.singletonList(
                "goalId->goals(id) ON UPDATE NO ACTION ON DELETE CASCADE"));
        EXPECTED_FOREIGN_KEYS.put("plan_steps", Collections.singletonList(
                "planId->plans(id) ON UPDATE NO ACTION ON DELETE CASCADE"));
    }

    @Test
    public void exportedSchemaIsVersionSevenAndRegistersTheForwardMigration() throws Exception {
        JSONObject database = exportedDatabase();
        assertEquals(7, database.getInt("version"));
        assertFalse(database.getString("identityHash").isEmpty());

        String source = readProjectFile(DATABASE_FILE);
        assertTrue(source.contains("version = 7, exportSchema = true"));
        assertTrue(source.contains("MIGRATION_5_6, MIGRATION_6_7)"));

        assertEquals(6, AppDatabase.MIGRATION_6_7.startVersion);
        assertEquals(7, AppDatabase.MIGRATION_6_7.endVersion);
        assertTrue(AppDatabase.MIGRATION_6_7 instanceof Migration);

        String generatedImpl = readProjectFile(IMPL_FILE);
        assertTrue(generatedImpl.contains(database.getString("identityHash")));
    }

    @Test
    public void everyTableHasRoomExactColumnsDefaultsAndPrimaryKey() throws Exception {
        Map<String, JSONObject> entities = entitiesByTableName();
        assertEquals(EXPECTED_COLUMNS.keySet(), entities.keySet());

        for (Map.Entry<String, JSONObject> entry : entities.entrySet()) {
            String table = entry.getKey();
            JSONObject entity = entry.getValue();
            JSONObject primaryKey = entity.getJSONObject("primaryKey");
            assertFalse(table + " has an autoGenerate primary key",
                    primaryKey.getBoolean("autoGenerate"));
            assertEquals(table, Collections.singletonList("id"),
                    stringList(primaryKey.getJSONArray("columnNames")));

            Map<String, Integer> pkPositions = new HashMap<>();
            JSONArray pkColumns = primaryKey.getJSONArray("columnNames");
            for (int i = 0; i < pkColumns.length(); i++) {
                pkPositions.put(String.valueOf(pkColumns.get(i)), i + 1);
            }

            List<String> actual = new ArrayList<>();
            JSONArray fields = entity.getJSONArray("fields");
            for (int i = 0; i < fields.length(); i++) {
                JSONObject field = fields.getJSONObject(i);
                actual.add(columnSignature(field, pkPositions));
            }
            assertEquals(table + " columns", EXPECTED_COLUMNS.get(table), actual);
            assertFalse(table + " CREATE SQL must not contain DEFAULT",
                    entity.getString("createSql").toUpperCase(Locale.US).contains("DEFAULT"));
        }
    }

    @Test
    public void everyTableHasRoomExactIndexesAndForeignKeys() throws Exception {
        Map<String, JSONObject> entities = entitiesByTableName();
        assertEquals(EXPECTED_INDEXES.keySet(), entities.keySet());

        for (Map.Entry<String, JSONObject> entry : entities.entrySet()) {
            String table = entry.getKey();
            JSONObject entity = entry.getValue();

            List<String> indexes = new ArrayList<>();
            JSONArray indices = entity.optJSONArray("indices");
            if (indices != null) {
                for (int i = 0; i < indices.length(); i++) {
                    JSONObject index = indices.getJSONObject(i);
                    indexes.add(index.getString("name")
                            + ":" + index.getBoolean("unique")
                            + ":" + String.join(",", stringList(index.getJSONArray("columnNames"))));
                }
            }
            Collections.sort(indexes);
            List<String> expectedIndexes = new ArrayList<>(EXPECTED_INDEXES.get(table));
            Collections.sort(expectedIndexes);
            assertEquals(table + " indexes", expectedIndexes, indexes);

            List<String> foreignKeys = new ArrayList<>();
            JSONArray keys = entity.optJSONArray("foreignKeys");
            if (keys != null) {
                for (int i = 0; i < keys.length(); i++) {
                    JSONObject key = keys.getJSONObject(i);
                    foreignKeys.add(String.join(",", stringList(key.getJSONArray("columns")))
                            + "->" + key.getString("table")
                            + "(" + String.join(",", stringList(key.getJSONArray("referencedColumns"))) + ")"
                            + " ON UPDATE " + key.getString("onUpdate")
                            + " ON DELETE " + key.getString("onDelete"));
                }
            }
            Collections.sort(foreignKeys);
            assertEquals(table + " foreign keys",
                    EXPECTED_FOREIGN_KEYS.containsKey(table)
                            ? EXPECTED_FOREIGN_KEYS.get(table)
                            : Collections.emptyList(),
                    foreignKeys);
        }
    }

    private static JSONObject exportedDatabase() throws Exception {
        JSONObject schema = new JSONObject(readProjectFile(SCHEMA_FILE));
        assertEquals(1, schema.getInt("formatVersion"));
        return schema.getJSONObject("database");
    }

    private static Map<String, JSONObject> entitiesByTableName() throws Exception {
        JSONArray entities = exportedDatabase().getJSONArray("entities");
        Map<String, JSONObject> result = new HashMap<>();
        for (int i = 0; i < entities.length(); i++) {
            JSONObject entity = entities.getJSONObject(i);
            result.put(entity.getString("tableName"), entity);
        }
        return result;
    }

    private static String columnSignature(JSONObject field, Map<String, Integer> pkPositions)
            throws Exception {
        Object defaultValue = field.opt("defaultValue");
        String defaultText = defaultValue == null || defaultValue == JSONObject.NULL
                ? "undefined"
                : "default=" + defaultValue;
        String column = field.getString("columnName");
        return column
                + ":" + field.getString("affinity")
                + ":" + (field.optBoolean("notNull", false) ? "1" : "0")
                + ":" + defaultText
                + ":" + pkPositions.getOrDefault(column, 0);
    }

    private static List<String> stringList(JSONArray array) throws Exception {
        List<String> values = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            values.add(String.valueOf(array.get(i)));
        }
        return values;
    }

    private static String readProjectFile(String relativePath) throws Exception {
        File file = findProjectFile(relativePath);
        assertTrue("Missing " + relativePath + " (looked in " + new File("").getAbsolutePath() + ")",
                file.isFile());
        return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
    }

    private static File findProjectFile(String relativePath) {
        String workingDirectory = System.getProperty("user.dir");
        List<File> candidates = Arrays.asList(
                new File(relativePath),
                new File("app", relativePath),
                new File(workingDirectory, relativePath),
                new File(workingDirectory, "app/" + relativePath));
        for (File candidate : candidates) {
            if (candidate.isFile()) {
                return candidate;
            }
        }
        return candidates.get(0);
    }
}
