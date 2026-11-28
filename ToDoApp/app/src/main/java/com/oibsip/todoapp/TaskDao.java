package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface TaskDao {

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND syncStatus != 'PENDING_DELETE' ORDER BY createdAt DESC")
    List<TaskEntity> getTasks(String ownerId);

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND reminderAt > :now "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY reminderAt ASC")
    List<TaskEntity> getPendingReminders(String ownerId, long now);

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND goalId = :goalId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY createdAt DESC")
    List<TaskEntity> getForGoal(String ownerId, String goalId);

    @Query("SELECT * FROM tasks WHERE ownerId = :ownerId AND planId = :planId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY createdAt DESC")
    List<TaskEntity> getForPlan(String ownerId, String planId);

    @Query("SELECT * FROM tasks WHERE id = :id")
    TaskEntity getById(String id);

    @Query("SELECT COUNT(*) FROM tasks WHERE ownerId = :ownerId AND completed = 0 "
            + "AND syncStatus != 'PENDING_DELETE'")
    int activeCount(String ownerId);

    @Query("SELECT COUNT(*) FROM tasks WHERE ownerId = :ownerId AND completed = 1 "
            + "AND syncStatus != 'PENDING_DELETE'")
    int completedCount(String ownerId);

    @Query("SELECT * FROM tasks WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<TaskEntity> getPendingTasks();

    @Query("SELECT COUNT(*) FROM tasks WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(TaskEntity task);

    @Update
    void update(TaskEntity task);

    @Query("DELETE FROM tasks WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM tasks WHERE ownerId = :ownerId")
    void deleteOwnerTasks(String ownerId);

    @Query("UPDATE tasks SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE tasks SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE tasks SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("UPDATE tasks SET ownerId = :uid, ownerType = 'account', syncStatus = 'SYNCED', lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestTasks(String uid, long now);

    @Query("UPDATE tasks SET planId = :planId, planStepId = :stepId, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :taskId")
    void setPlanLink(String taskId, String planId, String stepId, long now);

    @Query("UPDATE tasks SET planId = NULL, planStepId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :taskId")
    void clearPlanLink(String taskId, long now);

    @Query("UPDATE tasks SET planId = NULL, planStepId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND planId = :planId")
    void clearPlanLinksForPlan(String ownerId, String planId, long now);

    @Query("UPDATE tasks SET goalId = NULL, targetId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND goalId = :goalId")
    void clearGoalLinks(String ownerId, String goalId, long now);

    @Query("UPDATE tasks SET targetId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND targetId = :targetId")
    void clearTargetLinks(String ownerId, String targetId, long now);

    @Query("UPDATE tasks SET goalId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND goalId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudGoalTasks(String ownerId, String originalId, String copyId);

    @Query("UPDATE tasks SET planId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND planId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudPlanTasks(String ownerId, String originalId, String copyId);

    @Query("UPDATE tasks SET targetId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND targetId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudTargetTasks(String ownerId, String originalId, String copyId);

    @Query("UPDATE tasks SET planStepId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND planStepId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudStepTasks(String ownerId, String originalId, String copyId);
}
