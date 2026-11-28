package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/** A note may be independent or linked to a goal, plan or task. */
@Entity(tableName = "notes",
        indices = {@Index("ownerId"), @Index("goalId"), @Index("planId"),
                @Index("taskId"), @Index(value = {"ownerId", "pinned", "updatedAt"}),
                @Index("syncStatus")})
public class NoteEntity {

    public static final String STATUS_LOCAL = "LOCAL_ONLY";

    @NonNull
    @PrimaryKey
    public String id;
    public String ownerId;
    public String ownerType;
    public String title;
    public String body;
    public String category;
    public String tags;
    public boolean pinned;

    // Optional associations; a note may have zero or one of each.
    public String goalId;
    public String planId;
    public String taskId;

    public long createdAt;
    public long updatedAt;
    public String syncStatus;
    public long lastSyncedAt;
}
