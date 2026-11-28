package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "plans",
        indices = {@Index("ownerId"), @Index("goalId"),
                @Index(value = {"ownerId", "archived"}),
                @Index("reminderAt"), @Index("syncStatus")})
public class PlanEntity {

    public static final String STATUS_LOCAL = "LOCAL_ONLY";

    public static final String TYPE_DAILY = "DAILY";
    public static final String TYPE_WEEKLY = "WEEKLY";
    public static final String TYPE_MONTHLY = "MONTHLY";
    public static final String TYPE_LONG_TERM = "LONG_TERM";
    public static final String TYPE_CUSTOM = "CUSTOM";

    @NonNull
    @PrimaryKey
    public String id;
    public String ownerId;
    public String ownerType;
    public String title;
    public String description;
    public String objective;
    public String type;
    public String goalId;
    public int priority;
    public long startDate;
    public long endDate;
    public boolean archived;
    public long createdAt;
    public long updatedAt;
    public long completedAt;
    public String syncStatus;
    public long lastSyncedAt;
    public long reminderAt;

    /** Transient display values, never persisted. */
    @Ignore
    public int percent;

    @Ignore
    public String statusLabel;
}
