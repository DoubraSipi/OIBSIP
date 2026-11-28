package com.oibsip.todoapp;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface NoteDao {

    @Query("SELECT * FROM notes WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY pinned DESC, updatedAt DESC")
    List<NoteEntity> getAll(String ownerId);

    @Query("SELECT * FROM notes WHERE ownerId = :ownerId AND goalId = :goalId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<NoteEntity> getForGoal(String ownerId, String goalId);

    @Query("SELECT * FROM notes WHERE ownerId = :ownerId AND planId = :planId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<NoteEntity> getForPlan(String ownerId, String planId);

    @Query("SELECT * FROM notes WHERE ownerId = :ownerId AND taskId = :taskId "
            + "AND syncStatus != 'PENDING_DELETE' ORDER BY updatedAt DESC")
    List<NoteEntity> getForTask(String ownerId, String taskId);

    @Query("SELECT DISTINCT category FROM notes WHERE ownerId = :ownerId "
            + "AND syncStatus != 'PENDING_DELETE' "
            + "AND category IS NOT NULL AND category != '' ORDER BY category ASC")
    List<String> getCategories(String ownerId);

    @Query("SELECT * FROM notes WHERE id = :id")
    NoteEntity getById(String id);

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(NoteEntity note);

    @Update
    void update(NoteEntity note);

    @Query("UPDATE notes SET pinned = :pinned, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE id = :id")
    void setPinned(String id, boolean pinned, long now);

    @Query("UPDATE notes SET goalId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND goalId = :goalId")
    void clearGoalLinks(String ownerId, String goalId, long now);

    @Query("UPDATE notes SET planId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND planId = :planId")
    void clearPlanLinks(String ownerId, String planId, long now);

    @Query("UPDATE notes SET taskId = NULL, updatedAt = :now, "
            + "syncStatus = CASE WHEN syncStatus = 'SYNCED' THEN 'PENDING_UPLOAD' "
            + "ELSE syncStatus END WHERE ownerId = :ownerId AND taskId = :taskId")
    void clearTaskLinks(String ownerId, String taskId, long now);

    @Query("DELETE FROM notes WHERE id = :id")
    void deleteById(String id);

    @Query("DELETE FROM notes WHERE ownerId = :ownerId")
    void deleteOwnerNotes(String ownerId);

    @Query("SELECT * FROM notes WHERE syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    List<NoteEntity> getPendingNotes();

    @Query("SELECT COUNT(*) FROM notes WHERE ownerId = :ownerId "
            + "AND syncStatus IN ('PENDING_UPLOAD', 'PENDING_DELETE')")
    int countPending(String ownerId);

    @Query("UPDATE notes SET syncStatus = 'SYNCED', lastSyncedAt = :now WHERE id = :id")
    void markSynced(String id, long now);

    @Query("UPDATE notes SET lastSyncedAt = :cloudUpdatedAt WHERE id = :id")
    void markCloudSeen(String id, long cloudUpdatedAt);

    @Query("UPDATE notes SET syncStatus = 'PENDING_DELETE', updatedAt = :now WHERE id = :id")
    void markPendingDelete(String id, long now);

    @Query("UPDATE notes SET ownerId = :uid, ownerType = 'account', "
            + "syncStatus = 'SYNCED', lastSyncedAt = :now WHERE ownerId = 'guest'")
    void reassignGuestNotes(String uid, long now);

    @Query("UPDATE notes SET goalId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND goalId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudGoalNotes(String ownerId, String originalId, String copyId);

    @Query("UPDATE notes SET planId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND planId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudPlanNotes(String ownerId, String originalId, String copyId);

    @Query("UPDATE notes SET taskId = :copyId, syncStatus = 'LOCAL_ONLY' "
            + "WHERE ownerId = :ownerId AND taskId = :originalId "
            + "AND syncStatus IN ('SYNCED', 'LOCAL_ONLY')")
    void reassignCloudTaskNotes(String ownerId, String originalId, String copyId);
}
