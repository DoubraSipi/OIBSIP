package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Ignore;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "goals",
        indices = {@Index("ownerId"), @Index(value = {"ownerId", "archived"}),
                @Index("reminderAt"), @Index("syncStatus")})
public class GoalEntity {

    public static final String STATUS_LOCAL = "LOCAL_ONLY";
    public static final String STATUS_NOT_STARTED = "NOT_STARTED";
    public static final String STATUS_IN_PROGRESS = "IN_PROGRESS";
    public static final String STATUS_COMPLETED = "COMPLETED";
    public static final String STATUS_ON_HOLD = "ON_HOLD";

    @NonNull
    @PrimaryKey
    public String id;
    public String ownerId;
    public String ownerType;
    public String title;
    public String description;
    public String category;
    public String status;
    public long startDate;
    public long deadline;
    public boolean archived;
    public long createdAt;
    public long updatedAt;
    public long completedAt;
    public String syncStatus;
    public long lastSyncedAt;
    public long reminderAt;

    /** Transient display value, never persisted. */
    @Ignore
    public int percent;
}
