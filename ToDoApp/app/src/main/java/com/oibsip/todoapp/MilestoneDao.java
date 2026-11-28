package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface MilestoneDao {

    @Query("SELECT * FROM milestones WHERE goalId = :goalId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY dueDate ASC, createdAt ASC")
    List<MilestoneEntity> getForGoal(String goalId);

    @Query("SELECT * FROM milestones WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY dueDate ASC, createdAt ASC")
    List<MilestoneEntity> getForOwner(String ownerId);

    @Query("SELECT * FROM milestones WHERE ownerId = :ownerId AND completed = 0 "
            + "AND dueDate > :from AND dueDate <= :to "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY dueDate ASC")
    List<MilestoneEntity> getUpcoming(String ownerId, long from, long to);

    @Query("SELECT * FROM milestones WHERE ownerId = :ownerId AND completed = 0 "
            + "AND reminderAt > :now AND syncStatus != 'PENDING_DELETE' ORDER BY reminderAt ASC")
    List<MilestoneEntity> getPendingReminders(String ownerId, long now);

    @Query("SELECT * FROM milestones WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<MilestoneEntity> getPendingMilestones();

    @Query("SELECT COUNT(*) FROM milestones WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Query("SELECT * FROM milestones WHERE id = :id")
    MilestoneEntity getById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(MilestoneEntity milestone);

    @Update
    void update(MilestoneEntity milestone);

    @Query("DELETE FROM milestones WHERE id = :id")
    void deleteById(String id);

    @Query("UPDATE milestones SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE milestones SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE milestones SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("DELETE FROM milestones WHERE ownerId = :ownerId")
    void deleteOwnerMilestones(String ownerId);

    @Query("UPDATE milestones SET ownerId = :uid, syncStatus = 'SYNCED', "
            + "lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestMilestones(String uid, long now);

    @Query("UPDATE milestones SET goalId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND goalId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudGoalMilestones(String ownerId, String originalId, String copyId);
}
