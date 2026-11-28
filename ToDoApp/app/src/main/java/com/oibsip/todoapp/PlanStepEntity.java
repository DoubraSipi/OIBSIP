package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(tableName = "plan_steps",
        foreignKeys = @ForeignKey(entity = PlanEntity.class,
                parentColumns = "id", childColumns = "planId", onDelete = ForeignKey.CASCADE),
        indices = {@Index("planId"), @Index("ownerId"), @Index("taskId"),
                @Index("syncStatus")})
public class PlanStepEntity {

    @NonNull
    @PrimaryKey
    public String id;
    public String planId;
    public String ownerId;
    public String title;
    public String description;
    public int priority;
    public long dueDate;
    public boolean completed;
    public long completedAt;
    public String taskId;
    public int position;
    public long createdAt;
    public long updatedAt;
    public String syncStatus;
    public long lastSyncedAt;
}
