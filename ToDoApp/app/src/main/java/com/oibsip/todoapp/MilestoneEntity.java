package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "milestones",
        foreignKeys = @ForeignKey(entity = GoalEntity.class,
                parentColumns = "id", childColumns = "goalId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("goalId"), @Index("ownerId"),
                @Index("reminderAt"), @Index("syncStatus")})
public class MilestoneEntity {

    @NonNull
    @PrimaryKey
    public String id;
    public String goalId;
    public String ownerId;
    public String title;
    public String description;
    public long dueDate;
    public boolean completed;
    public long completedAt;
    public long createdAt;
    public long updatedAt;
    public long reminderAt;
    public String syncStatus;
    public long lastSyncedAt;
}
