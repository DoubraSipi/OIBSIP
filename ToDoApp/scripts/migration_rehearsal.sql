PRAGMA foreign_keys = ON;

-- @SECTION seed
-- v1 schema: original tasks and profiles only.
CREATE TABLE tasks (
    id TEXT NOT NULL PRIMARY KEY,
    ownerId TEXT,
    ownerType TEXT,
    title TEXT,
    description TEXT,
    category TEXT,
    priority INTEGER NOT NULL,
    dueDate INTEGER,
    completed INTEGER NOT NULL,
    createdAt INTEGER,
    updatedAt INTEGER,
    syncStatus TEXT,
    lastSyncedAt INTEGER
);
CREATE TABLE profiles (
    id TEXT NOT NULL PRIMARY KEY,
    ownerType TEXT,
    fullName TEXT,
    email TEXT,
    createdAt INTEGER,
    updatedAt INTEGER,
    synced INTEGER NOT NULL
);
INSERT INTO tasks VALUES ('t1','uid-1','account','Legacy account task','desc','Work',1,0,0,100,100,'LOCAL_ONLY',0);
INSERT INTO tasks VALUES ('t2','guest','guest','Legacy guest task','desc','Personal',0,0,0,100,100,'LOCAL_ONLY',0);
INSERT INTO tasks VALUES ('t3','uid-1','account','Already synced task','desc','Work',1,0,0,100,100,'SYNCED',99);
INSERT INTO profiles VALUES ('uid-1','account','Ada','ada@example.com',100,100,1);
INSERT INTO profiles VALUES ('guest','guest','Guest','',100,100,0);

-- @SECTION migration_1_2
-- MIGRATION_1_2
ALTER TABLE tasks ADD COLUMN goalId TEXT;
ALTER TABLE tasks ADD COLUMN targetId TEXT;
ALTER TABLE tasks ADD COLUMN status TEXT DEFAULT 'PENDING';
ALTER TABLE tasks ADD COLUMN completedAt INTEGER NOT NULL DEFAULT 0;
ALTER TABLE tasks ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0;
CREATE INDEX IF NOT EXISTS index_tasks_goalId ON tasks(goalId);
CREATE TABLE IF NOT EXISTS `goals` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `description` TEXT, `category` TEXT, `status` TEXT,
    `startDate` INTEGER, `deadline` INTEGER, `archived` INTEGER NOT NULL,
    `createdAt` INTEGER, `updatedAt` INTEGER, `completedAt` INTEGER,
    `syncStatus` TEXT, `lastSyncedAt` INTEGER, PRIMARY KEY(`id`));
CREATE INDEX IF NOT EXISTS index_goals_ownerId ON goals(ownerId);
CREATE INDEX IF NOT EXISTS index_goals_ownerId_archived ON goals(ownerId, archived);
CREATE TABLE IF NOT EXISTS `targets` (
    `id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `ownerId` TEXT,
    `title` TEXT, `description` TEXT, `targetValue` REAL, `currentValue` REAL,
    `unit` TEXT, `deadline` INTEGER, `completed` INTEGER NOT NULL,
    `createdAt` INTEGER, `updatedAt` INTEGER, PRIMARY KEY(`id`),
    FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON DELETE CASCADE);
CREATE INDEX IF NOT EXISTS index_targets_goalId ON targets(goalId);
CREATE INDEX IF NOT EXISTS index_targets_ownerId ON targets(ownerId);
CREATE TABLE IF NOT EXISTS `milestones` (
    `id` TEXT NOT NULL, `goalId` TEXT NOT NULL, `ownerId` TEXT,
    `title` TEXT, `description` TEXT, `dueDate` INTEGER,
    `completed` INTEGER NOT NULL, `completedAt` INTEGER,
    `createdAt` INTEGER, `updatedAt` INTEGER, PRIMARY KEY(`id`),
    FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON DELETE CASCADE);
CREATE INDEX IF NOT EXISTS index_milestones_goalId ON milestones(goalId);
CREATE INDEX IF NOT EXISTS index_milestones_ownerId ON milestones(ownerId);
INSERT INTO goals VALUES ('g1','uid-1','account','Legacy goal','desc','Health','IN_PROGRESS',100,200,0,100,100,0,'LOCAL_ONLY',0);
INSERT INTO targets VALUES ('tg1','g1','uid-1','Legacy target','desc',10,2,'kg',200,0,100,100);
INSERT INTO milestones VALUES ('m1','g1','uid-1','Legacy milestone','desc',150,0,0,100,100);

-- @SECTION migration_2_3
-- MIGRATION_2_3
ALTER TABLE tasks ADD COLUMN planId TEXT;
ALTER TABLE tasks ADD COLUMN planStepId TEXT;
CREATE INDEX IF NOT EXISTS index_tasks_planId ON tasks(planId);
CREATE INDEX IF NOT EXISTS index_tasks_planStepId ON tasks(planStepId);
CREATE TABLE IF NOT EXISTS `plans` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `description` TEXT, `objective` TEXT, `type` TEXT, `goalId` TEXT,
    `priority` INTEGER NOT NULL, `startDate` INTEGER, `endDate` INTEGER,
    `archived` INTEGER NOT NULL, `createdAt` INTEGER, `updatedAt` INTEGER,
    `completedAt` INTEGER, `syncStatus` TEXT, `lastSyncedAt` INTEGER,
    PRIMARY KEY(`id`));
CREATE INDEX IF NOT EXISTS index_plans_ownerId ON plans(ownerId);
CREATE INDEX IF NOT EXISTS index_plans_goalId ON plans(goalId);
CREATE INDEX IF NOT EXISTS index_plans_ownerId_archived ON plans(ownerId, archived);
CREATE TABLE IF NOT EXISTS `plan_steps` (
    `id` TEXT NOT NULL, `planId` TEXT NOT NULL, `ownerId` TEXT,
    `title` TEXT, `description` TEXT, `priority` INTEGER NOT NULL,
    `dueDate` INTEGER, `completed` INTEGER NOT NULL, `completedAt` INTEGER,
    `taskId` TEXT, `position` INTEGER NOT NULL, `createdAt` INTEGER,
    `updatedAt` INTEGER, PRIMARY KEY(`id`),
    FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON DELETE CASCADE);
CREATE INDEX IF NOT EXISTS index_plan_steps_planId ON plan_steps(planId);
CREATE INDEX IF NOT EXISTS index_plan_steps_ownerId ON plan_steps(ownerId);
CREATE INDEX IF NOT EXISTS index_plan_steps_taskId ON plan_steps(taskId);
INSERT INTO plans VALUES ('p1','uid-1','account','Legacy plan','desc','obj','DAILY','g1',1,100,300,0,100,100,0,'LOCAL_ONLY',0);
INSERT INTO plan_steps VALUES ('s1','p1','uid-1','Legacy step','desc',1,150,0,0,'t1',0,100,100);

-- @SECTION migration_3_4
-- MIGRATION_3_4
CREATE TABLE IF NOT EXISTS `notes` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `body` TEXT, `category` TEXT, `tags` TEXT, `pinned` INTEGER NOT NULL,
    `goalId` TEXT, `planId` TEXT, `taskId` TEXT, `createdAt` INTEGER,
    `updatedAt` INTEGER, `syncStatus` TEXT, `lastSyncedAt` INTEGER,
    PRIMARY KEY(`id`));
CREATE INDEX IF NOT EXISTS index_notes_ownerId ON notes(ownerId);
CREATE INDEX IF NOT EXISTS index_notes_goalId ON notes(goalId);
CREATE INDEX IF NOT EXISTS index_notes_planId ON notes(planId);
CREATE INDEX IF NOT EXISTS index_notes_taskId ON notes(taskId);
CREATE INDEX IF NOT EXISTS index_notes_ownerId_pinned_updatedAt ON notes(ownerId, pinned, updatedAt);
INSERT INTO notes VALUES ('n1','uid-1','account','Legacy note','body','Ideas','tag',0,'g1','p1','t1',100,100,'LOCAL_ONLY',0);

-- @SECTION migration_4_5
-- MIGRATION_4_5
ALTER TABLE goals ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0;
ALTER TABLE plans ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0;
ALTER TABLE milestones ADD COLUMN reminderAt INTEGER NOT NULL DEFAULT 0;
ALTER TABLE targets ADD COLUMN syncStatus TEXT DEFAULT 'LOCAL_ONLY';
ALTER TABLE targets ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0;
ALTER TABLE milestones ADD COLUMN syncStatus TEXT DEFAULT 'LOCAL_ONLY';
ALTER TABLE milestones ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0;
ALTER TABLE plan_steps ADD COLUMN syncStatus TEXT DEFAULT 'LOCAL_ONLY';
ALTER TABLE plan_steps ADD COLUMN lastSyncedAt INTEGER NOT NULL DEFAULT 0;
UPDATE tasks SET syncStatus = CASE WHEN ownerType = 'account' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
UPDATE goals SET syncStatus = CASE WHEN ownerType = 'account' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
UPDATE plans SET syncStatus = CASE WHEN ownerType = 'account' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
UPDATE notes SET syncStatus = CASE WHEN ownerType = 'account' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
UPDATE targets SET syncStatus = CASE WHEN ownerId != 'guest' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
UPDATE milestones SET syncStatus = CASE WHEN ownerId != 'guest' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
UPDATE plan_steps SET syncStatus = CASE WHEN ownerId != 'guest' THEN 'PENDING_UPLOAD' ELSE 'LOCAL_ONLY' END WHERE syncStatus IS NULL OR syncStatus = 'LOCAL_ONLY';
CREATE INDEX IF NOT EXISTS index_tasks_ownerId ON tasks(ownerId);
CREATE INDEX IF NOT EXISTS index_tasks_syncStatus ON tasks(syncStatus);
CREATE INDEX IF NOT EXISTS index_tasks_reminderAt ON tasks(reminderAt);
CREATE INDEX IF NOT EXISTS index_goals_reminderAt ON goals(reminderAt);
CREATE INDEX IF NOT EXISTS index_goals_syncStatus ON goals(syncStatus);
CREATE INDEX IF NOT EXISTS index_plans_reminderAt ON plans(reminderAt);
CREATE INDEX IF NOT EXISTS index_plans_syncStatus ON plans(syncStatus);
CREATE INDEX IF NOT EXISTS index_milestones_reminderAt ON milestones(reminderAt);
CREATE INDEX IF NOT EXISTS index_milestones_syncStatus ON milestones(syncStatus);
CREATE INDEX IF NOT EXISTS index_targets_syncStatus ON targets(syncStatus);
CREATE INDEX IF NOT EXISTS index_plan_steps_syncStatus ON plan_steps(syncStatus);
CREATE INDEX IF NOT EXISTS index_notes_syncStatus ON notes(syncStatus);

-- @SECTION migration_5_6
-- MIGRATION_5_6: shipped migrations left defaults on tasks columns. SQLite cannot drop
-- defaults, so rebuild tasks with Room's exact expected schema and copy every row.
DROP INDEX IF EXISTS index_tasks_ownerId;
DROP INDEX IF EXISTS index_tasks_syncStatus;
DROP INDEX IF EXISTS index_tasks_reminderAt;
DROP INDEX IF EXISTS index_tasks_goalId;
DROP INDEX IF EXISTS index_tasks_targetId;
DROP INDEX IF EXISTS index_tasks_planId;
DROP INDEX IF EXISTS index_tasks_planStepId;
CREATE TABLE `tasks_new` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `description` TEXT, `category` TEXT, `priority` INTEGER NOT NULL,
    `dueDate` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
    `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, `goalId` TEXT,
    `targetId` TEXT, `status` TEXT, `completedAt` INTEGER NOT NULL,
    `reminderAt` INTEGER NOT NULL, `planId` TEXT, `planStepId` TEXT,
    PRIMARY KEY(`id`));
INSERT INTO `tasks_new` (
    `id`, `ownerId`, `ownerType`, `title`, `description`, `category`,
    `priority`, `dueDate`, `completed`, `createdAt`, `updatedAt`,
    `syncStatus`, `lastSyncedAt`, `goalId`, `targetId`, `status`,
    `completedAt`, `reminderAt`, `planId`, `planStepId`)
SELECT
    `id`, `ownerId`, `ownerType`, `title`, `description`, `category`,
    `priority`, `dueDate`, `completed`, `createdAt`, `updatedAt`,
    `syncStatus`, `lastSyncedAt`, `goalId`, `targetId`, `status`,
    `completedAt`, `reminderAt`, `planId`, `planStepId` FROM `tasks`;
DROP TABLE `tasks`;
ALTER TABLE `tasks_new` RENAME TO `tasks`;
CREATE INDEX `index_tasks_ownerId` ON `tasks` (`ownerId`);
CREATE INDEX `index_tasks_syncStatus` ON `tasks` (`syncStatus`);
CREATE INDEX `index_tasks_reminderAt` ON `tasks` (`reminderAt`);

-- @SECTION migration_6_7
-- Version 6 still had drift on every table except tasks. Rebuild each table from Room's
-- generated DDL. Child tables are rebuilt once without FKs so parents can be replaced safely,
-- then again with their exact FKs. NULLs in columns that Room requires to be NOT NULL are
-- normalised to 0; every other value is copied unchanged.
-- Phase 1: detach FK children.
DROP INDEX IF EXISTS index_targets_goalId;
DROP INDEX IF EXISTS index_targets_ownerId;
DROP INDEX IF EXISTS index_targets_syncStatus;
DROP INDEX IF EXISTS index_milestones_goalId;
DROP INDEX IF EXISTS index_milestones_ownerId;
DROP INDEX IF EXISTS index_milestones_reminderAt;
DROP INDEX IF EXISTS index_milestones_syncStatus;
DROP INDEX IF EXISTS index_plan_steps_planId;
DROP INDEX IF EXISTS index_plan_steps_ownerId;
DROP INDEX IF EXISTS index_plan_steps_taskId;
DROP INDEX IF EXISTS index_plan_steps_syncStatus;
CREATE TABLE `targets_new` (
    `id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, `title` TEXT,
    `description` TEXT, `targetValue` REAL NOT NULL, `currentValue` REAL NOT NULL,
    `unit` TEXT, `deadline` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
    `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`));
INSERT INTO `targets_new` (
    `id`, `goalId`, `ownerId`, `title`, `description`, `targetValue`,
    `currentValue`, `unit`, `deadline`, `completed`, `createdAt`, `updatedAt`,
    `syncStatus`, `lastSyncedAt`)
SELECT
    `id`, `goalId`, `ownerId`, `title`, `description`, COALESCE(`targetValue`, 0),
    COALESCE(`currentValue`, 0), `unit`, COALESCE(`deadline`, 0),
    COALESCE(`completed`, 0), COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0),
    `syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `targets`;
DROP TABLE `targets`;
ALTER TABLE `targets_new` RENAME TO `targets`;
CREATE TABLE `milestones_new` (
    `id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, `title` TEXT,
    `description` TEXT, `dueDate` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
    `completedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
    `updatedAt` INTEGER NOT NULL, `reminderAt` INTEGER NOT NULL,
    `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`));
INSERT INTO `milestones_new` (
    `id`, `goalId`, `ownerId`, `title`, `description`, `dueDate`, `completed`,
    `completedAt`, `createdAt`, `updatedAt`, `reminderAt`, `syncStatus`,
    `lastSyncedAt`)
SELECT
    `id`, `goalId`, `ownerId`, `title`, `description`, COALESCE(`dueDate`, 0),
    COALESCE(`completed`, 0), COALESCE(`completedAt`, 0),
    COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0),
    COALESCE(`reminderAt`, 0), `syncStatus`, COALESCE(`lastSyncedAt`, 0)
FROM `milestones`;
DROP TABLE `milestones`;
ALTER TABLE `milestones_new` RENAME TO `milestones`;
CREATE TABLE `plan_steps_new` (
    `id` TEXT NOT NULL, `planId` TEXT, `ownerId` TEXT, `title` TEXT,
    `description` TEXT, `priority` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL,
    `completed` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `taskId` TEXT,
    `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
    `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL,
    PRIMARY KEY(`id`));
INSERT INTO `plan_steps_new` (
    `id`, `planId`, `ownerId`, `title`, `description`, `priority`, `dueDate`,
    `completed`, `completedAt`, `taskId`, `position`, `createdAt`, `updatedAt`,
    `syncStatus`, `lastSyncedAt`)
SELECT
    `id`, `planId`, `ownerId`, `title`, `description`, COALESCE(`priority`, 0),
    COALESCE(`dueDate`, 0), COALESCE(`completed`, 0), COALESCE(`completedAt`, 0),
    `taskId`, COALESCE(`position`, 0), COALESCE(`createdAt`, 0),
    COALESCE(`updatedAt`, 0), `syncStatus`, COALESCE(`lastSyncedAt`, 0)
FROM `plan_steps`;
DROP TABLE `plan_steps`;
ALTER TABLE `plan_steps_new` RENAME TO `plan_steps`;

-- Phase 2: replace parent tables while no child table references them.
DROP INDEX IF EXISTS index_goals_ownerId;
DROP INDEX IF EXISTS index_goals_ownerId_archived;
DROP INDEX IF EXISTS index_goals_reminderAt;
DROP INDEX IF EXISTS index_goals_syncStatus;
DROP INDEX IF EXISTS index_plans_ownerId;
DROP INDEX IF EXISTS index_plans_goalId;
DROP INDEX IF EXISTS index_plans_ownerId_archived;
DROP INDEX IF EXISTS index_plans_reminderAt;
DROP INDEX IF EXISTS index_plans_syncStatus;
DROP INDEX IF EXISTS index_notes_ownerId;
DROP INDEX IF EXISTS index_notes_goalId;
DROP INDEX IF EXISTS index_notes_planId;
DROP INDEX IF EXISTS index_notes_taskId;
DROP INDEX IF EXISTS index_notes_ownerId_pinned_updatedAt;
DROP INDEX IF EXISTS index_notes_syncStatus;
CREATE TABLE `profiles_new` (
    `id` TEXT NOT NULL, `ownerType` TEXT, `fullName` TEXT, `email` TEXT,
    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
    `synced` INTEGER NOT NULL, PRIMARY KEY(`id`));
INSERT INTO `profiles_new` (
    `id`, `ownerType`, `fullName`, `email`, `createdAt`, `updatedAt`, `synced`)
SELECT
    `id`, `ownerType`, `fullName`, `email`, COALESCE(`createdAt`, 0),
    COALESCE(`updatedAt`, 0), COALESCE(`synced`, 0) FROM `profiles`;
DROP TABLE `profiles`;
ALTER TABLE `profiles_new` RENAME TO `profiles`;
CREATE TABLE `goals_new` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `description` TEXT, `category` TEXT, `status` TEXT, `startDate` INTEGER NOT NULL,
    `deadline` INTEGER NOT NULL, `archived` INTEGER NOT NULL,
    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
    `completedAt` INTEGER NOT NULL, `syncStatus` TEXT,
    `lastSyncedAt` INTEGER NOT NULL, `reminderAt` INTEGER NOT NULL,
    PRIMARY KEY(`id`));
INSERT INTO `goals_new` (
    `id`, `ownerId`, `ownerType`, `title`, `description`, `category`, `status`,
    `startDate`, `deadline`, `archived`, `createdAt`, `updatedAt`, `completedAt`,
    `syncStatus`, `lastSyncedAt`, `reminderAt`)
SELECT
    `id`, `ownerId`, `ownerType`, `title`, `description`, `category`, `status`,
    COALESCE(`startDate`, 0), COALESCE(`deadline`, 0), COALESCE(`archived`, 0),
    COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), COALESCE(`completedAt`, 0),
    `syncStatus`, COALESCE(`lastSyncedAt`, 0), COALESCE(`reminderAt`, 0) FROM `goals`;
DROP TABLE `goals`;
ALTER TABLE `goals_new` RENAME TO `goals`;
CREATE INDEX `index_goals_ownerId` ON `goals` (`ownerId`);
CREATE INDEX `index_goals_ownerId_archived` ON `goals` (`ownerId`, `archived`);
CREATE INDEX `index_goals_reminderAt` ON `goals` (`reminderAt`);
CREATE INDEX `index_goals_syncStatus` ON `goals` (`syncStatus`);
CREATE TABLE `plans_new` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `description` TEXT, `objective` TEXT, `type` TEXT, `goalId` TEXT,
    `priority` INTEGER NOT NULL, `startDate` INTEGER NOT NULL,
    `endDate` INTEGER NOT NULL, `archived` INTEGER NOT NULL,
    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
    `completedAt` INTEGER NOT NULL, `syncStatus` TEXT,
    `lastSyncedAt` INTEGER NOT NULL, `reminderAt` INTEGER NOT NULL,
    PRIMARY KEY(`id`));
INSERT INTO `plans_new` (
    `id`, `ownerId`, `ownerType`, `title`, `description`, `objective`, `type`,
    `goalId`, `priority`, `startDate`, `endDate`, `archived`, `createdAt`,
    `updatedAt`, `completedAt`, `syncStatus`, `lastSyncedAt`, `reminderAt`)
SELECT
    `id`, `ownerId`, `ownerType`, `title`, `description`, `objective`, `type`,
    `goalId`, COALESCE(`priority`, 0), COALESCE(`startDate`, 0),
    COALESCE(`endDate`, 0), COALESCE(`archived`, 0), COALESCE(`createdAt`, 0),
    COALESCE(`updatedAt`, 0), COALESCE(`completedAt`, 0), `syncStatus`,
    COALESCE(`lastSyncedAt`, 0), COALESCE(`reminderAt`, 0) FROM `plans`;
DROP TABLE `plans`;
ALTER TABLE `plans_new` RENAME TO `plans`;
CREATE INDEX `index_plans_ownerId` ON `plans` (`ownerId`);
CREATE INDEX `index_plans_goalId` ON `plans` (`goalId`);
CREATE INDEX `index_plans_ownerId_archived` ON `plans` (`ownerId`, `archived`);
CREATE INDEX `index_plans_reminderAt` ON `plans` (`reminderAt`);
CREATE INDEX `index_plans_syncStatus` ON `plans` (`syncStatus`);
CREATE TABLE `notes_new` (
    `id` TEXT NOT NULL, `ownerId` TEXT, `ownerType` TEXT, `title` TEXT,
    `body` TEXT, `category` TEXT, `tags` TEXT, `pinned` INTEGER NOT NULL,
    `goalId` TEXT, `planId` TEXT, `taskId` TEXT, `createdAt` INTEGER NOT NULL,
    `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT,
    `lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`));
INSERT INTO `notes_new` (
    `id`, `ownerId`, `ownerType`, `title`, `body`, `category`, `tags`, `pinned`,
    `goalId`, `planId`, `taskId`, `createdAt`, `updatedAt`, `syncStatus`,
    `lastSyncedAt`)
SELECT
    `id`, `ownerId`, `ownerType`, `title`, `body`, `category`, `tags`,
    COALESCE(`pinned`, 0), `goalId`, `planId`, `taskId`,
    COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0), `syncStatus`,
    COALESCE(`lastSyncedAt`, 0) FROM `notes`;
DROP TABLE `notes`;
ALTER TABLE `notes_new` RENAME TO `notes`;
CREATE INDEX `index_notes_ownerId` ON `notes` (`ownerId`);
CREATE INDEX `index_notes_goalId` ON `notes` (`goalId`);
CREATE INDEX `index_notes_planId` ON `notes` (`planId`);
CREATE INDEX `index_notes_taskId` ON `notes` (`taskId`);
CREATE INDEX `index_notes_ownerId_pinned_updatedAt` ON `notes` (`ownerId`, `pinned`, `updatedAt`);
CREATE INDEX `index_notes_syncStatus` ON `notes` (`syncStatus`);

-- Phase 3: restore exact foreign keys after the parents are rebuilt.
CREATE TABLE `targets_new` (
    `id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, `title` TEXT,
    `description` TEXT, `targetValue` REAL NOT NULL, `currentValue` REAL NOT NULL,
    `unit` TEXT, `deadline` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
    `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL,
    `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`),
    FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
INSERT INTO `targets_new` (
    `id`, `goalId`, `ownerId`, `title`, `description`, `targetValue`,
    `currentValue`, `unit`, `deadline`, `completed`, `createdAt`, `updatedAt`,
    `syncStatus`, `lastSyncedAt`)
SELECT
    `id`, `goalId`, `ownerId`, `title`, `description`, COALESCE(`targetValue`, 0),
    COALESCE(`currentValue`, 0), `unit`, COALESCE(`deadline`, 0),
    COALESCE(`completed`, 0), COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0),
    `syncStatus`, COALESCE(`lastSyncedAt`, 0) FROM `targets`;
DROP TABLE `targets`;
ALTER TABLE `targets_new` RENAME TO `targets`;
CREATE INDEX `index_targets_goalId` ON `targets` (`goalId`);
CREATE INDEX `index_targets_ownerId` ON `targets` (`ownerId`);
CREATE INDEX `index_targets_syncStatus` ON `targets` (`syncStatus`);
CREATE TABLE `milestones_new` (
    `id` TEXT NOT NULL, `goalId` TEXT, `ownerId` TEXT, `title` TEXT,
    `description` TEXT, `dueDate` INTEGER NOT NULL, `completed` INTEGER NOT NULL,
    `completedAt` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
    `updatedAt` INTEGER NOT NULL, `reminderAt` INTEGER NOT NULL,
    `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL, PRIMARY KEY(`id`),
    FOREIGN KEY(`goalId`) REFERENCES `goals`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
INSERT INTO `milestones_new` (
    `id`, `goalId`, `ownerId`, `title`, `description`, `dueDate`, `completed`,
    `completedAt`, `createdAt`, `updatedAt`, `reminderAt`, `syncStatus`,
    `lastSyncedAt`)
SELECT
    `id`, `goalId`, `ownerId`, `title`, `description`, COALESCE(`dueDate`, 0),
    COALESCE(`completed`, 0), COALESCE(`completedAt`, 0),
    COALESCE(`createdAt`, 0), COALESCE(`updatedAt`, 0),
    COALESCE(`reminderAt`, 0), `syncStatus`, COALESCE(`lastSyncedAt`, 0)
FROM `milestones`;
DROP TABLE `milestones`;
ALTER TABLE `milestones_new` RENAME TO `milestones`;
CREATE INDEX `index_milestones_goalId` ON `milestones` (`goalId`);
CREATE INDEX `index_milestones_ownerId` ON `milestones` (`ownerId`);
CREATE INDEX `index_milestones_reminderAt` ON `milestones` (`reminderAt`);
CREATE INDEX `index_milestones_syncStatus` ON `milestones` (`syncStatus`);
CREATE TABLE `plan_steps_new` (
    `id` TEXT NOT NULL, `planId` TEXT, `ownerId` TEXT, `title` TEXT,
    `description` TEXT, `priority` INTEGER NOT NULL, `dueDate` INTEGER NOT NULL,
    `completed` INTEGER NOT NULL, `completedAt` INTEGER NOT NULL, `taskId` TEXT,
    `position` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL,
    `updatedAt` INTEGER NOT NULL, `syncStatus` TEXT, `lastSyncedAt` INTEGER NOT NULL,
    PRIMARY KEY(`id`),
    FOREIGN KEY(`planId`) REFERENCES `plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE );
INSERT INTO `plan_steps_new` (
    `id`, `planId`, `ownerId`, `title`, `description`, `priority`, `dueDate`,
    `completed`, `completedAt`, `taskId`, `position`, `createdAt`, `updatedAt`,
    `syncStatus`, `lastSyncedAt`)
SELECT
    `id`, `planId`, `ownerId`, `title`, `description`, COALESCE(`priority`, 0),
    COALESCE(`dueDate`, 0), COALESCE(`completed`, 0), COALESCE(`completedAt`, 0),
    `taskId`, COALESCE(`position`, 0), COALESCE(`createdAt`, 0),
    COALESCE(`updatedAt`, 0), `syncStatus`, COALESCE(`lastSyncedAt`, 0)
FROM `plan_steps`;
DROP TABLE `plan_steps`;
ALTER TABLE `plan_steps_new` RENAME TO `plan_steps`;
CREATE INDEX `index_plan_steps_planId` ON `plan_steps` (`planId`);
CREATE INDEX `index_plan_steps_ownerId` ON `plan_steps` (`ownerId`);
CREATE INDEX `index_plan_steps_taskId` ON `plan_steps` (`taskId`);
CREATE INDEX `index_plan_steps_syncStatus` ON `plan_steps` (`syncStatus`);
