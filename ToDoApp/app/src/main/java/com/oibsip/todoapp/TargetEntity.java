package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "targets",
        foreignKeys = @ForeignKey(entity = GoalEntity.class,
                parentColumns = "id", childColumns = "goalId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("goalId"), @Index("ownerId"), @Index("syncStatus")})
public class TargetEntity {

    @NonNull
    @PrimaryKey
    public String id;
    public String goalId;
    public String ownerId;
    public String title;
    public String description;
    public double targetValue;
    public double currentValue;
    public String unit;
    public long deadline;
    public boolean completed;
    public long createdAt;
    public long updatedAt;
    public String syncStatus;
    public long lastSyncedAt;
}
