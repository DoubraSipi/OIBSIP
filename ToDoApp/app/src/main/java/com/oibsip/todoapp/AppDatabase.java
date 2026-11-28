package com.oibsip.todoapp;

import android.content.Context;
import android.database.Cursor;

import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

@Database(entities = {TaskEntity.class, ProfileEntity.class, GoalEntity.class,
        TargetEntity.class, MilestoneEntity.class, PlanEntity.class,
        PlanStepEntity.class, NoteEntity.class}, version = 7, exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

    static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            // Additive changes only: existing tasks and profiles are never rewritten.
            db.execSQL("ALTER TABLE tasks ADD COLUMN goalId TEXT");
            db.execSQL("ALTER TABLE tasks ADD COLUMN targetId TEXT");
            db.execSQL("ALTER TABLE tasks ADD COLUMN status TEXT DEFAULT 'PENDING'");
            db.execSQL("ALTER TABLE tasks ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE tasks ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_goalId ON tasks(goalId)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `goals` ("
                    + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT, "
                    + "`description` TEXT, `category` TEXT, `status` TEXT, "
                    + "`startDate` INTEGER, `deadline` INTEGER, `archived` INTEGER NOT NULL, "
                    + "`createdAt` INTEGER, `updatedAt` INTEGER, `completedAt` INTEGER, "
                    + "`syncStatus` TEXT, `lastSyncedAt` INTEGER, PRIMARY KEY(`id`))");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_goals_ownerId ON goals(ownerId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_goals_ownerId_archived ON goals(ownerId, archived)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `targets` ("
                    + "`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `ownerId` TEXT, "
                    + "`title` TEXT, `description` TEXT, `targetValue` REAL, `currentValue` REAL, "
                    + "`unit` TEXT, `deadline` INTEGER, `completed` INTEGER NOT NULL, "
                    + "`createdAt` INTEGER, `updatedAt` INTEGER, PRIMARY KEY(`id`), "
                    + "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON DELETE CASCADE)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_targets_goalId ON targets(goalId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_targets_ownerId ON targets(ownerId)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `milestones` ("
                    + "`id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `ownerId` TEXT, "
                    + "`title` TEXT, `description` TEXT, `dueDate` INTEGER, "
                    + "`completed` INTEGER NOT NULL, `completedAt` INTEGER, "
                    + "`createdAt` INTEGER, `updatedAt` INTEGER, PRIMARY KEY(`id`), "
                    + "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON DELETE CASCADE)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_goalId ON milestones(goalId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_ownerId ON milestones(ownerId)");
        }
    };

    static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            // Additive changes only: no existing row is rewritten or dropped.
            db.execSQL("ALTER TABLE tasks ADD COLUMN planId TEXT");
            db.execSQL("ALTER TABLE tasks ADD COLUMN planStepId TEXT");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_planId ON tasks(planId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_planStepId ON tasks(planStepId)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `plans` ("
                    + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT, "
                    + "`description` TEXT, `objective` TEXT, `type` TEXT, `goalId` TEXT, "
                    + "`priority` INTEGER NOT NULL, `startDate` INTEGER, `endDate` INTEGER, "
                    + "`archived` INTEGER NOT NULL, `createdAt` INTEGER, `updatedAt` INTEGER, "
                    + "`completedAt` INTEGER, `syncStatus` TEXT, `lastSyncedAt` INTEGER, "
                    + "PRIMARY KEY(`id`))");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plans_ownerId ON plans(ownerId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plans_goalId ON plans(goalId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plans_ownerId_archived ON plans(ownerId, archived)");

            db.execSQL("CREATE TABLE IF NOT EXISTS `plan_steps` ("
                    + "`id` TEXT NOT NULL, `planId` TEXT NOT NULL, `ownerId` TEXT, "
                    + "`title` TEXT, `description` TEXT, `priority` INTEGER NOT NULL, "
                    + "`dueDate` INTEGER, `completed` INTEGER NOT NULL, `completedAt` INTEGER, "
                    + "`taskId` TEXT, `position` INTEGER NOT NULL, `createdAt` INTEGER, "
                    + "`updatedAt` INTEGER, PRIMARY KEY(`id`), "
                    + "FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON DELETE CASCADE)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plan_steps_planId ON plan_steps(planId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plan_steps_ownerId ON plan_steps(ownerId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plan_steps_taskId ON plan_steps(taskId)");
        }
    };

    static final Migration MIGRATION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            // Additive only: no existing table or row is rewritten.
            db.execSQL("CREATE TABLE IF NOT EXISTS `notes` ("
                    + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT, "
                    + "`body` TEXT, `category` TEXT, `tags` TEXT, `pinned` INTEGER NOT NULL, "
                    + "`goalId` TEXT, `planId` TEXT, `taskId` TEXT, `createdAt` INTEGER, "
                    + "`updatedAt` INTEGER, `syncStatus` TEXT, `lastSyncedAt` INTEGER, "
                    + "PRIMARY KEY(`id`))");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_ownerId ON notes(ownerId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_goalId ON notes(goalId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_planId ON notes(planId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_taskId ON notes(taskId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_ownerId_pinned_updatedAt "
                    + "ON notes(ownerId, pinned, updatedAt)");
        }
    };

    static final Migration MIGRATION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            // Additive reminder and sync fields. No existing task, profile or module row is lost.
            db.execSQL("ALTER TABLE goals ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE plans ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE milestones ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0");

            db.execSQL("ALTER TABLE targets ADD COLUMN syncStatus TEXT DEFAULT 'LOCAL_ONLY'");
            db.execSQL("ALTER TABLE targets ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE milestones ADD COLUMN syncStatus TEXT DEFAULT 'LOCAL_ONLY'");
            db.execSQL("ALTER TABLE milestones ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE plan_steps ADD COLUMN syncStatus TEXT DEFAULT 'LOCAL_ONLY'");
            db.execSQL("ALTER TABLE plan_steps ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0");

            // Older Stage 2-6 records were created as LOCAL_ONLY even for signed-in owners.
            // Promote those so the first online sync uploads them; guest rows stay local until
            // the explicit guest-to-account migration runs.
            db.execSQL("UPDATE tasks SET syncStatus = CASE WHEN ownerType = 'account' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");
            db.execSQL("UPDATE goals SET syncStatus = CASE WHEN ownerType = 'account' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");
            db.execSQL("UPDATE plans SET syncStatus = CASE WHEN ownerType = 'account' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");
            db.execSQL("UPDATE notes SET syncStatus = CASE WHEN ownerType = 'account' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");
            db.execSQL("UPDATE targets SET syncStatus = CASE WHEN ownerId != 'guest' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");
            db.execSQL("UPDATE milestones SET syncStatus = CASE WHEN ownerId != 'guest' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");
            db.execSQL("UPDATE plan_steps SET syncStatus = CASE WHEN ownerId != 'guest' "
                    + "THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END "
                    + "WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY'");

            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_ownerId ON tasks(ownerId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_syncStatus ON tasks(syncStatus)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_tasks_reminderAt ON tasks(reminderAt)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_goals_reminderAt ON goals(reminderAt)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_goals_syncStatus ON goals(syncStatus)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plans_reminderAt ON plans(reminderAt)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plans_syncStatus ON plans(syncStatus)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_reminderAt ON milestones(reminderAt)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_syncStatus ON milestones(syncStatus)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_targets_syncStatus ON targets(syncStatus)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_plan_steps_syncStatus ON plan_steps(syncStatus)");
            db.execSQL("CREATE INDEX IF NOT EXISTS index_notes_syncStatus ON notes(syncStatus)");
        }
    };

    /**
     * Migrations already shipped with the app added defaults to the tasks columns. Room's entity
     * has no defaults for those fields, so SQLite cannot fix this with ALTER TABLE. Rebuild the
     * table from Room's expected schema, copy every row, and restore exactly the expected indexes.
     */
    static final Migration MIGRATION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            List<String> oldIndexes = new ArrayList<>();
            Cursor cursor = db.query("PRAGMA index_list('tasks')");
            try {
                int nameColumn = cursor.getColumnIndex("name");
                while (cursor.moveToNext()) {
                    String name = cursor.getString(nameColumn);
                    if (name != null && !name.startsWith("sqlite_autoindex_")) {
                        oldIndexes.add(name);
                    }
                }
            } finally {
                cursor.close();
            }
            for (String name : oldIndexes) {
                db.execSQL("DROP INDEX IF EXISTS `" + name.replace("`", "``") + "`");
            }

            db.execSQL("CREATE TABLE `tasks_new` ("
                    + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT, "
                    + "`description` TEXT, `category` TEXT, `priority` INTEGER NOT NULL, "
                    + "`dueDate` INTEGER NOT NULL, `completed` INTEGER NOT NULL, "
                    + "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, "
                    + "`syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, `goalId` TEXT, "
                    + "`targetId` TEXT, `status` TEXT, `completedAt` INTEGER NOT NULL, "
                    + "`reminderAt` INTEGER NOT NULL, `planId` TEXT, `planStepId` TEXT, "
                    + "PRIMARY KEY(`id`))");
            db.execSQL("INSERT INTO `tasks_new` ("
                    + "`id`, `ownerId`, `ownerType`, `title`, `description`, `category`, "
                    + "`priority`, `dueDate`, `completed`, `createdAt`, `updatedAt`, "
                    + "`syncStatus`, `lastSyncedAt`, `goalId`, `targetId`, `status`, "
                    + "`completedAt`, `reminderAt`, `planId`, `planStepId`) "
                    + "SELECT `id`, `ownerId`, `ownerType`, `title`, `description`, `category`, "
                    + "`priority`, `dueDate`, `completed`, `createdAt`, `updatedAt`, "
                    + "`syncStatus`, `lastSyncedAt`, `goalId`, `targetId`, `status`, "
                    + "`completedAt`, `reminderAt`, `planId`, `planStepId` FROM `tasks`");
            db.execSQL("DROP TABLE `tasks`");
            db.execSQL("ALTER TABLE `tasks_new` RENAME TO `tasks`");
            db.execSQL("CREATE INDEX `index_tasks_ownerId` ON `tasks` (`ownerId`)");
            db.execSQL("CREATE INDEX `index_tasks_syncStatus` ON `tasks` (`syncStatus`)");
            db.execSQL("CREATE INDEX `index_tasks_reminderAt` ON `tasks` (`reminderAt`)");
        }
    };

    /**
     * Version 6 still had schema drift on every table except tasks: older CREATE TABLE statements
     * left primitive columns nullable and ALTER TABLE added defaults that Room's entities do not
     * declare. SQLite cannot change those properties in place, so rebuild each table from Room's
     * generated DDL. Child tables are rebuilt twice: first without foreign keys so parent tables
     * can be replaced without cascading deletes, then again with the exact Room foreign keys.
     */
    static final Migration MIGRATION_6_7 = new Migration(6, 7) {
        @Override
        public void migrate(SupportSQLiteDatabase db) {
            // Phase 1: detach FK children from their parents while preserving every row.
            rebuildTable(db, "targets",
                    "CREATE TABLE `targets_new` ("
                            + "`id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, "
                            + "`title` TEXT, `description` TEXT, `targetValue` REAL NOT NULL, "
                            + "`currentValue` REAL NOT NULL, `unit` TEXT, "
                            + "`deadline` INTEGER NOT NULL, `completed` INTEGER NOT NULL, "
                            + "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, "
                            + "`syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, "
                            + "PRIMARY KEY(`id`))",
                    "INSERT INTO `targets_new` ("
                            + "`id`, `goalId`, `ownerId`, `title`, `description`, "
                            + "`targetValue`, `currentValue`, `unit`, `deadline`, `completed`, "
                            + "`createdAt`, `updatedAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `goalId`, `ownerId`, `title`, `description`, "
                            + "COALESCE(`targetValue`, 0), COALESCE(`currentValue`, 0), `unit`, "
                            + "COALESCE(`deadline`, 0), COALESCE(`completed`, 0), "
                            + "COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), "
                            + "`syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `targets`");
            rebuildTable(db, "milestones",
                    "CREATE TABLE `milestones_new` ("
                            + "`id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, "
                            + "`title` TEXT, `description` TEXT, `dueDate` INTEGER NOT NULL, "
                            + "`completed` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, "
                            + "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, "
                            + "`reminderAt` INTEGER NOT NULL, `syncStatus` TEXT, "
                            + "`lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    "INSERT INTO `milestones_new` ("
                            + "`id`, `goalId`, `ownerId`, `title`, `description`, `dueDate`, "
                            + "`completed`, `completedAt`, `createdAt`, `updatedAt`, "
                            + "`reminderAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `goalId`, `ownerId`, `title`, `description`, "
                            + "COALESCE(`dueDate`, 0), COALESCE(`completed`, 0), "
                            + "COALESCE(`completedAt`, 0), COALESCE(`createdAt`, 0), "
                            + "COALESCE(`updatedAt`, 0), COALESCE(`reminderAt`, 0), "
                            + "`syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `milestones`");
            rebuildTable(db, "plan_steps",
                    "CREATE TABLE `plan_steps_new` ("
                            + "`id` TEXT NOT NULL, `planId` TEXT, `ownerId` TEXT, "
                            + "`title` TEXT, `description` TEXT, `priority` INTEGER NOT NULL, "
                            + "`dueDate` INTEGER NOT NULL, `completed` INTEGER NOT NULL, "
                            + "`completedAt` INTEGER NOT NULL, `taskId` TEXT, "
                            + "`position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, "
                            + "`updatedAt` INTEGER NOT NULL, `syncStatus` TEXT, "
                            + "`lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    "INSERT INTO `plan_steps_new` ("
                            + "`id`, `planId`, `ownerId`, `title`, `description`, `priority`, "
                            + "`dueDate`, `completed`, `completedAt`, `taskId`, `position`, "
                            + "`createdAt`, `updatedAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `planId`, `ownerId`, `title`, `description`, "
                            + "COALESCE(`priority`, 0), COALESCE(`dueDate`, 0), "
                            + "COALESCE(`completed`, 0), COALESCE(`completedAt`, 0), `taskId`, "
                            + "COALESCE(`position`, 0), COALESCE(`createdAt`, 0), "
                            + "COALESCE(`updatedAt`, 0), `syncStatus`, "
                            + "COALESCE(`lastSyncedAt`, 0) FROM `plan_steps`");

            // Phase 2: replace parent tables. No child table references them at this point.
            rebuildTable(db, "profiles",
                    "CREATE TABLE `profiles_new` ("
                            + "`id` TEXT NOT NULL, `ownerType` TEXT, `fullName` TEXT, "
                            + "`email` TEXT, `createdAt` INTEGER NOT NULL, "
                            + "`updatedAt` INTEGER NOT NULL, `synced` INTEGER NOT NULL, "
                            + "PRIMARY KEY(`id`))",
                    "INSERT INTO `profiles_new` ("
                            + "`id`, `ownerType`, `fullName`, `email`, `createdAt`, "
                            + "`updatedAt`, `synced`) "
                            + "SELECT `id`, `ownerType`, `fullName`, `email`, "
                            + "COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), "
                            + "COALESCE(`synced`, 0) FROM `profiles`");
            rebuildTable(db, "goals",
                    "CREATE TABLE `goals_new` ("
                            + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, "
                            + "`title` TEXT, `description` TEXT, `category` TEXT, "
                            + "`status` TEXT, `startDate` INTEGER NOT NULL, "
                            + "`deadline` INTEGER NOT NULL, `archived` INTEGER NOT NULL, "
                            + "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, "
                            + "`completedAt` INTEGER NOT NULL, `syncStatus` TEXT, "
                            + "`lastSyncedAt` INTEGER NOT NULL, `reminderAt` INTEGER NOT NULL, "
                            + "PRIMARY KEY(`id`))",
                    "INSERT INTO `goals_new` ("
                            + "`id`, `ownerId`, `ownerType`, `title`, `description`, "
                            + "`category`, `status`, `startDate`, `deadline`, `archived`, "
                            + "`createdAt`, `updatedAt`, `completedAt`, `syncStatus`, "
                            + "`lastSyncedAt`, `reminderAt`) "
                            + "SELECT `id`, `ownerId`, `ownerType`, `title`, `description`, "
                            + "`category`, `status`, COALESCE(`startDate`, 0), "
                            + "COALESCE(`deadline`, 0), COALESCE(`archived`, 0), "
                            + "COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), "
                            + "COALESCE(`completedAt`, 0), `syncStatus`, "
                            + "COALESCE(`lastSyncedAt`, 0), COALESCE(`reminderAt`, 0) "
                            + "FROM `goals`",
                    "CREATE INDEX `index_goals_ownerId` ON `goals` (`ownerId`)",
                    "CREATE INDEX `index_goals_ownerId_archived` ON `goals` (`ownerId`, `archived`)",
                    "CREATE INDEX `index_goals_reminderAt` ON `goals` (`reminderAt`)",
                    "CREATE INDEX `index_goals_syncStatus` ON `goals` (`syncStatus`)");
            rebuildTable(db, "plans",
                    "CREATE TABLE `plans_new` ("
                            + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, "
                            + "`title` TEXT, `description` TEXT, `objective` TEXT, "
                            + "`type` TEXT, `goalId` TEXT, `priority` INTEGER NOT NULL, "
                            + "`startDate` INTEGER NOT NULL, `endDate` INTEGER NOT NULL, "
                            + "`archived` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, "
                            + "`updatedAt` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, "
                            + "`syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, "
                            + "`reminderAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    "INSERT INTO `plans_new` ("
                            + "`id`, `ownerId`, `ownerType`, `title`, `description`, "
                            + "`objective`, `type`, `goalId`, `priority`, `startDate`, "
                            + "`endDate`, `archived`, `createdAt`, `updatedAt`, "
                            + "`completedAt`, `syncStatus`, `lastSyncedAt`, `reminderAt`) "
                            + "SELECT `id`, `ownerId`, `ownerType`, `title`, `description`, "
                            + "`objective`, `type`, `goalId`, COALESCE(`priority`, 0), "
                            + "COALESCE(`startDate`, 0), COALESCE(`endDate`, 0), "
                            + "COALESCE(`archived`, 0), COALESCE(`createdAt`, 0), "
                            + "COALESCE(`updatedAt`, 0), COALESCE(`completedAt`, 0), "
                            + "`syncStatus`, COALESCE(`lastSyncedAt`, 0), "
                            + "COALESCE(`reminderAt`, 0) FROM `plans`",
                    "CREATE INDEX `index_plans_ownerId` ON `plans` (`ownerId`)",
                    "CREATE INDEX `index_plans_goalId` ON `plans` (`goalId`)",
                    "CREATE INDEX `index_plans_ownerId_archived` ON `plans` (`ownerId`, `archived`)",
                    "CREATE INDEX `index_plans_reminderAt` ON `plans` (`reminderAt`)",
                    "CREATE INDEX `index_plans_syncStatus` ON `plans` (`syncStatus`)");
            rebuildTable(db, "notes",
                    "CREATE TABLE `notes_new` ("
                            + "`id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, "
                            + "`title` TEXT, `body` TEXT, `category` TEXT, `tags` TEXT, "
                            + "`pinned` INTEGER NOT NULL, `goalId` TEXT, `planId` TEXT, "
                            + "`taskId` TEXT, `createdAt` INTEGER NOT NULL, "
                            + "`updatedAt` INTEGER NOT NULL, `syncStatus` TEXT, "
                            + "`lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                    "INSERT INTO `notes_new` ("
                            + "`id`, `ownerId`, `ownerType`, `title`, `body`, `category`, "
                            + "`tags`, `pinned`, `goalId`, `planId`, `taskId`, `createdAt`, "
                            + "`updatedAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `ownerId`, `ownerType`, `title`, `body`, "
                            + "`category`, `tags`, COALESCE(`pinned`, 0), `goalId`, `planId`, "
                            + "`taskId`, COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), "
                            + "`syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `notes`",
                    "CREATE INDEX `index_notes_ownerId` ON `notes` (`ownerId`)",
                    "CREATE INDEX `index_notes_goalId` ON `notes` (`goalId`)",
                    "CREATE INDEX `index_notes_planId` ON `notes` (`planId`)",
                    "CREATE INDEX `index_notes_taskId` ON `notes` (`taskId`)",
                    "CREATE INDEX `index_notes_ownerId_pinned_updatedAt` "
                            + "ON `notes` (`ownerId`, `pinned`, `updatedAt`)",
                    "CREATE INDEX `index_notes_syncStatus` ON `notes` (`syncStatus`)");

            // Phase 3: restore the exact foreign keys now that the parent tables are correct.
            rebuildTable(db, "targets",
                    "CREATE TABLE `targets_new` ("
                            + "`id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, "
                            + "`title` TEXT, `description` TEXT, `targetValue` REAL NOT NULL, "
                            + "`currentValue` REAL NOT NULL, `unit` TEXT, "
                            + "`deadline` INTEGER NOT NULL, `completed` INTEGER NOT NULL, "
                            + "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, "
                            + "`syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, "
                            + "PRIMARY KEY(`id`), FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) "
                            + "ON UPDATE NO ACTION ON DELETE CASCADE )",
                    "INSERT INTO `targets_new` ("
                            + "`id`, `goalId`, `ownerId`, `title`, `description`, "
                            + "`targetValue`, `currentValue`, `unit`, `deadline`, `completed`, "
                            + "`createdAt`, `updatedAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `goalId`, `ownerId`, `title`, `description`, "
                            + "COALESCE(`targetValue`, 0), COALESCE(`currentValue`, 0), `unit`, "
                            + "COALESCE(`deadline`, 0), COALESCE(`completed`, 0), "
                            + "COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), "
                            + "`syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `targets`",
                    "CREATE INDEX `index_targets_goalId` ON `targets` (`goalId`)",
                    "CREATE INDEX `index_targets_ownerId` ON `targets` (`ownerId`)",
                    "CREATE INDEX `index_targets_syncStatus` ON `targets` (`syncStatus`)");
            rebuildTable(db, "milestones",
                    "CREATE TABLE `milestones_new` ("
                            + "`id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, "
                            + "`title` TEXT, `description` TEXT, `dueDate` INTEGER NOT NULL, "
                            + "`completed` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, "
                            + "`createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, "
                            + "`reminderAt` INTEGER NOT NULL, `syncStatus` TEXT, "
                            + "`lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), "
                            + "FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) "
                            + "ON UPDATE NO ACTION ON DELETE CASCADE )",
                    "INSERT INTO `milestones_new` ("
                            + "`id`, `goalId`, `ownerId`, `title`, `description`, `dueDate`, "
                            + "`completed`, `completedAt`, `createdAt`, `updatedAt`, "
                            + "`reminderAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `goalId`, `ownerId`, `title`, `description`, "
                            + "COALESCE(`dueDate`, 0), COALESCE(`completed`, 0), "
                            + "COALESCE(`completedAt`, 0), COALESCE(`createdAt`, 0), "
                            + "COALESCE(`updatedAt`, 0), COALESCE(`reminderAt`, 0), "
                            + "`syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `milestones`",
                    "CREATE INDEX `index_milestones_goalId` ON `milestones` (`goalId`)",
                    "CREATE INDEX `index_milestones_ownerId` ON `milestones` (`ownerId`)",
                    "CREATE INDEX `index_milestones_reminderAt` ON `milestones` (`reminderAt`)",
                    "CREATE INDEX `index_milestones_syncStatus` ON `milestones` (`syncStatus`)");
            rebuildTable(db, "plan_steps",
                    "CREATE TABLE `plan_steps_new` ("
                            + "`id` TEXT NOT NULL, `planId` TEXT, `ownerId` TEXT, "
                            + "`title` TEXT, `description` TEXT, `priority` INTEGER NOT NULL, "
                            + "`dueDate` INTEGER NOT NULL, `completed` INTEGER NOT NULL, "
                            + "`completedAt` INTEGER NOT NULL, `taskId` TEXT, "
                            + "`position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, "
                            + "`updatedAt` INTEGER NOT NULL, `syncStatus` TEXT, "
                            + "`lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`), "
                            + "FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) "
                            + "ON UPDATE NO ACTION ON DELETE CASCADE )",
                    "INSERT INTO `plan_steps_new` ("
                            + "`id`, `planId`, `ownerId`, `title`, `description`, `priority`, "
                            + "`dueDate`, `completed`, `completedAt`, `taskId`, `position`, "
                            + "`createdAt`, `updatedAt`, `syncStatus`, `lastSyncedAt`) "
                            + "SELECT `id`, `planId`, `ownerId`, `title`, `description`, "
                            + "COALESCE(`priority`, 0), COALESCE(`dueDate`, 0), "
                            + "COALESCE(`completed`, 0), COALESCE(`completedAt`, 0), `taskId`, "
                            + "COALESCE(`position`, 0), COALESCE(`createdAt`, 0), "
                            + "COALESCE(`updatedAt`, 0), `syncStatus`, "
                            + "COALESCE(`lastSyncedAt`, 0) FROM `plan_steps`",
                    "CREATE INDEX `index_plan_steps_planId` ON `plan_steps` (`planId`)",
                    "CREATE INDEX `index_plan_steps_ownerId` ON `plan_steps` (`ownerId`)",
                    "CREATE INDEX `index_plan_steps_taskId` ON `plan_steps` (`taskId`)",
                    "CREATE INDEX `index_plan_steps_syncStatus` ON `plan_steps` (`syncStatus`)");
        }
    };

    private static void rebuildTable(SupportSQLiteDatabase db, String table,
                                     String createTableSql, String copySql,
                                     String... indexSqls) {
        dropNonAutoIndexes(db, table);
        db.execSQL(createTableSql);
        db.execSQL(copySql);
        db.execSQL("DROP TABLE `" + table + "`");
        db.execSQL("ALTER TABLE `" + table + "_new` RENAME TO `" + table + "`");
        for (String indexSql : indexSqls) {
            db.execSQL(indexSql);
        }
    }

    private static void dropNonAutoIndexes(SupportSQLiteDatabase db, String table) {
        Cursor cursor = db.query("PRAGMA index_list(`" + table + "`)");
        try {
            int nameColumn = cursor.getColumnIndex("name");
            while (cursor.moveToNext()) {
                String name = cursor.getString(nameColumn);
                if (name != null && !name.startsWith("sqlite_autoindex_")) {
                    db.execSQL("DROP INDEX IF EXISTS `" + name.replace("`", "``") + "`");
                }
            }
        } finally {
            cursor.close();
        }
    }

    private static volatile AppDatabase INSTANCE;

    public abstract TaskDao taskDao();

    public abstract ProfileDao profileDao();

    public abstract GoalDao goalDao();

    public abstract TargetDao targetDao();

    public abstract MilestoneDao milestoneDao();

    public abstract PlanDao planDao();

    public abstract PlanStepDao planStepDao();

    public abstract NoteDao noteDao();

    public static AppDatabase get(Context context) {
        if (INSTANCE == null) {
            synchronized (AppDatabase.class) {
                if (INSTANCE == null) {
                    INSTANCE = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    "oibsip_todo.db")
                            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4,
                                    MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                            .build();
                }
            }
        }
        return INSTANCE;
    }
}
