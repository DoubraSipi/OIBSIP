package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface TargetDao {

    @Query("SELECT * FROM targets WHERE goalId = :goalId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY createdAt ASC")
    List<TargetEntity> getForGoal(String goalId);

    @Query("SELECT * FROM targets WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY createdAt ASC")
    List<TargetEntity> getForOwner(String ownerId);

    @Query("SELECT * FROM targets WHERE id = :id")
    TargetEntity getById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(TargetEntity target);

    @Update
    void update(TargetEntity target);

    @Query("UPDATE targets SET currentValue = :value, completed = :completed, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :id")
    void updateProgress(String id, double value, boolean completed, long now);

    @Query("DELETE FROM targets WHERE id = :id")
    void deleteById(String id);

    @Query("SELECT * FROM targets WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<TargetEntity> getPendingTargets();

    @Query("SELECT COUNT(*) FROM targets WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Query("UPDATE targets SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE targets SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE targets SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("DELETE FROM targets WHERE ownerId = :ownerId")
    void deleteOwnerTargets(String ownerId);

    @Query("UPDATE targets SET ownerId = :uid, syncStatus = 'SYNCED', "
            + "lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestTargets(String uid, long now);

    @Query("UPDATE targets SET goalId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND goalId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudGoalTargets(String ownerId, String originalId, String copyId);
}
