package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "tasks",
        indices = {@Index("ownerId"), @Index("syncStatus"), @Index("reminderAt")})
public class TaskEntity {

    public static final String OWNER_GUEST = "guest";
    public static final String STATUS_LOCAL = "LOCAL_ONLY";
    public static final String STATUS_PENDING_UPLOAD = "PENDING_UPLOAD";
    public static final String STATUS_PENDING_DELETE = "PENDING_DELETE";
    public static final String STATUS_SYNCED = "SYNCED";

    @NonNull
    @PrimaryKey
    public String id;
    public String ownerId;
    public String ownerType;
    public String title;
    public String description;
    public String category;
    public int priority;
    public long dueDate;
    public boolean completed;
    public long createdAt;
    public long updatedAt;
    public String syncStatus;
    public long lastSyncedAt;

    // Stage 2 relationship/status fields. Existing rows are backfilled by migration 1 -> 2.
    public String goalId;
    public String targetId;
    public String status;
    public long completedAt;
    public long reminderAt;

    // Stage 3 plan relationships. Backfilled by migration 2 -> 3.
    public String planId;
    public String planStepId;
}
