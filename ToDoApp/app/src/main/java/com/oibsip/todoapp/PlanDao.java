package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface PlanDao {

    @Query("SELECT * FROM plans WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<PlanEntity> getAll(String ownerId);

    @Query("SELECT * FROM plans WHERE ownerId = :ownerId AND goalId = :goalId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<PlanEntity> getForGoal(String ownerId, String goalId);

    @Query("SELECT * FROM plans WHERE ownerId = :ownerId AND archived = 0 "
            + "AND completedAt = 0 AND reminderAt > :now "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY reminderAt ASC")
    List<PlanEntity> getPendingReminders(String ownerId, long now);

    @Query("SELECT * FROM plans WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<PlanEntity> getPendingPlans();

    @Query("SELECT COUNT(*) FROM plans WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Query("SELECT * FROM plans WHERE id = :id")
    PlanEntity getById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(PlanEntity plan);

    @Update
    void update(PlanEntity plan);

    @Query("UPDATE plans SET archived = :archived, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :id")
    void setArchived(String id, boolean archived, long now);

    @Query("UPDATE plans SET completedAt = :completedAt, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :id")
    void setCompletedAt(String id, long completedAt, long now);

    @Query("UPDATE plans SET goalId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND goalId = :goalId")
    void clearGoalLinks(String ownerId, String goalId, long now);

    @Query("DELETE FROM plans WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM plans WHERE ownerId = :ownerId")
    void deleteOwnerPlans(String ownerId);

    @Query("UPDATE plans SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE plans SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE plans SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("UPDATE plans SET ownerId = :uid, ownerType = 'account', "
            + "syncStatus = 'SYNCED', lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestPlans(String uid, long now);

    @Query("UPDATE plans SET goalId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND goalId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudGoalPlans(String ownerId, String originalId, String copyId);
}
