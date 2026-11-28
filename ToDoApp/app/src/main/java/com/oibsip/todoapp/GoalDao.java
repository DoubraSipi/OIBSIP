package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface GoalDao {

    @Query("SELECT * FROM goals WHERE ownerId = :ownerId AND archived = 0 "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<GoalEntity> getActiveGoals(String ownerId);

    @Query("SELECT * FROM goals WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<GoalEntity> getAllGoals(String ownerId);

    @Query("SELECT * FROM goals WHERE ownerId = :ownerId AND archived = 0 "
            + "AND reminderAt > :now AND syncStatus != 'PENDING_DELETE' ORDER BY reminderAt ASC")
    List<GoalEntity> getPendingReminders(String ownerId, long now);

    @Query("SELECT * FROM goals WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<GoalEntity> getPendingGoals();

    @Query("SELECT COUNT(*) FROM goals WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Query("SELECT * FROM goals WHERE id = :id")
    GoalEntity getById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(GoalEntity goal);

    @Update
    void update(GoalEntity goal);

    @Query("UPDATE goals SET archived = :archived, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :id")
    void setArchived(String id, boolean archived, long now);

    @Query("DELETE FROM goals WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM goals WHERE ownerId = :ownerId")
    void deleteOwnerGoals(String ownerId);

    @Query("UPDATE goals SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE goals SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE goals SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("UPDATE goals SET ownerId = :uid, ownerType = 'account', "
            + "syncStatus = 'SYNCED', lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestGoals(String uid, long now);
}
