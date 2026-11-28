package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface PlanStepDao {

    @Query("SELECT * FROM plan_steps WHERE planId = :planId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY position ASC, createdAt ASC")
    List<PlanStepEntity> getForPlan(String planId);

    @Query("SELECT * FROM plan_steps WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY position ASC, createdAt ASC")
    List<PlanStepEntity> getForOwner(String ownerId);

    @Query("SELECT * FROM plan_steps WHERE id = :id")
    PlanStepEntity getById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(PlanStepEntity step);

    @Update
    void update(PlanStepEntity step);

    @Query("DELETE FROM plan_steps WHERE id = :id")
    void deleteById(String id);

    @Query("SELECT * FROM plan_steps WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<PlanStepEntity> getPendingSteps();

    @Query("SELECT COUNT(*) FROM plan_steps WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Query("UPDATE plan_steps SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE plan_steps SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE plan_steps SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("DELETE FROM plan_steps WHERE ownerId = :ownerId")
    void deleteOwnerPlanSteps(String ownerId);

    @Query("UPDATE plan_steps SET ownerId = :uid, syncStatus = 'SYNCED', "
            + "lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestPlanSteps(String uid, long now);

    @Query("UPDATE plan_steps SET planId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND planId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudPlanSteps(String ownerId, String originalId, String copyId);

    @Query("UPDATE plan_steps SET taskId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND taskId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudTaskSteps(String ownerId, String originalId, String copyId);
}
