package com.oibsip.todoapp;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "profiles")
public class ProfileEntity {

    @NonNull
    @PrimaryKey
    public String id;
    public String ownerType;
    public String fullName;
    public String email;
    public long createdAt;
    public long updatedAt;
    public boolean synced;
}
