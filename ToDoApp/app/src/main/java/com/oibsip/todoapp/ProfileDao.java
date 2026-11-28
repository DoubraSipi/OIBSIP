package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

@Dao
public interface ProfileDao {

    @Query("SELECT * FROM profiles WHERE id = :id")
    ProfileEntity get(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(ProfileEntity profile);

    @Update
    void update(ProfileEntity profile);

    @Query("DELETE FROM profiles WHERE id = :id")
    void deleteById(String id);

    @Query("UPDATE profiles SET id = :uid, ownerType = 'account', synced = 1, updatedAt = :now WHERE id = 'guest'")
    void reassignGuestProfile(String uid, long now);
}
