package com.oibsip.todoapp;

import android.content.Context;

import androidx.work.Worker;
import androidx.work.WorkerParameters;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

/**
 * Local-first synchronisation. Pending local writes are pushed first, then cloud documents are
 * pulled. A locally pending record is never silently replaced: its cloud counterpart is kept as a
 * separate local copy, and cloud-owned descendants are redirected to that copy so relationships
 * stay internally consistent.
 */
public class SyncWorker extends Worker {

    private static final long WRITE_TIMEOUT_SECONDS = 30;
    private static final long READ_TIMEOUT_SECONDS = 60;

    public SyncWorker(Context context, WorkerParameters parameters) {
        super(context, parameters);
    }

    @Override
    public Result doWork() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            return Result.success();
        }

        String uid = user.getUid();
        int attempt = getRunAttemptCount();
        AppDatabase database = AppDatabase.get(getApplicationContext());
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        DocumentReference profileRef = firestore.collection("users").document(uid);

        try {
            // Parents are processed before children so a conflict-copy parent exists before its
            // cloud-owned descendants are moved to it.
            Map<String, String> conflictIds = new HashMap<>();
            pushAndPull(profileRef.collection("goals"), database.goalDao().getPendingGoals(),
                    goalAdapter(database, uid), uid, conflictIds);
            pushAndPull(profileRef.collection("plans"), database.planDao().getPendingPlans(),
                    planAdapter(database, uid), uid, conflictIds);
            pushAndPull(profileRef.collection("targets"), database.targetDao().getPendingTargets(),
                    targetAdapter(database, uid), uid, conflictIds);
            pushAndPull(profileRef.collection("milestones"),
                    database.milestoneDao().getPendingMilestones(),
                    milestoneAdapter(database, uid), uid, conflictIds);
            pushAndPull(profileRef.collection("tasks"), database.taskDao().getPendingTasks(),
                    taskAdapter(database, uid), uid, conflictIds);
            pushAndPull(profileRef.collection("planSteps"), database.planStepDao().getPendingSteps(),
                    stepAdapter(database, uid), uid, conflictIds);
            pushAndPull(profileRef.collection("notes"), database.noteDao().getPendingNotes(),
                    noteAdapter(database, uid), uid, conflictIds);

            DocumentSnapshot profileDoc = Tasks.await(
                    profileRef.get(), WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (profileDoc.exists()) {
                ProfileEntity profile = new ProfileEntity();
                profile.id = uid;
                profile.ownerType = "account";
                profile.fullName = value(profileDoc, "fullName");
                profile.email = value(profileDoc, "email");
                profile.createdAt = longValue(profileDoc, "createdAt");
                profile.updatedAt = longValue(profileDoc, "updatedAt");
                profile.synced = true;
                database.profileDao().insert(profile);
            }

            boolean pendingRemains = SyncActions.pendingCount(database, uid) > 0;
            return SyncRetryRules.shouldRetry(true, pendingRemains, attempt)
                    ? Result.retry() : Result.success();
        } catch (Exception error) {
            return SyncRetryRules.shouldRetry(true, true, attempt)
                    ? Result.retry() : Result.failure();
        }
    }

    private <T> void pushAndPull(CollectionReference collection, List<T> pending,
                                 SyncAdapter<T> adapter, String uid,
                                 Map<String, String> conflictIds) throws Exception {
        pushPending(collection, pending, adapter, uid);
        pullCloud(collection, adapter, uid, conflictIds);
    }

    private <T> void pushPending(CollectionReference collection, List<T> pending,
                                 SyncAdapter<T> adapter, String uid) throws Exception {
        long now = System.currentTimeMillis();
        for (T record : pending) {
            if (record == null || !uid.equals(adapter.ownerId(record))) {
                continue;
            }
            String id = adapter.id(record);
            if (id == null || id.isEmpty()) {
                continue;
            }
            DocumentReference reference = collection.document(id);
            String status = adapter.syncStatus(record);
            if (SyncState.PENDING_DELETE.equals(status)) {
                Tasks.await(reference.delete(), WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                adapter.delete(id);
            } else if (SyncState.PENDING_UPLOAD.equals(status)) {
                Tasks.await(reference.set(adapter.toMap(record), SetOptions.merge()),
                        WRITE_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                adapter.markSynced(id, now);
            }
        }
    }

    private <T> void pullCloud(CollectionReference collection, SyncAdapter<T> adapter,
                               String uid, Map<String, String> conflictIds) throws Exception {
        QuerySnapshot snapshot = Tasks.await(
                collection.get(), READ_TIMEOUT_SECONDS, TimeUnit.SECONDS);
        long now = System.currentTimeMillis();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            T cloud = adapter.remap(adapter.fromDocument(doc, uid), conflictIds);
            T local = adapter.find(doc.getId());
            if (local == null) {
                adapter.insert(cloud);
                continue;
            }
            long cloudUpdatedAt = adapter.updatedAt(cloud);
            if (cloudUpdatedAt <= adapter.lastSyncedAt(local)) {
                continue;
            }
            String originalId = doc.getId();
            String status = adapter.syncStatus(local);
            if (ConflictRelations.isCloudOwned(status)) {
                adapter.insert(cloud);
            } else if (SyncState.isPending(status)) {
                // Keep both sides. The copy receives a new id and all later cloud-owned children
                // are redirected to it; pending local children remain with the local parent.
                T copy = adapter.conflictCopy(cloud, now, conflictIds);
                adapter.insert(copy);
                adapter.reassignCloudChildren(originalId, adapter.id(copy));
                adapter.markCloudSeen(originalId, cloudUpdatedAt);
            }
        }
    }

    private interface SyncAdapter<T> {
        String id(T record);

        String ownerId(T record);

        String syncStatus(T record);

        long updatedAt(T record);

        long lastSyncedAt(T record);

        Map<String, Object> toMap(T record);

        T fromDocument(DocumentSnapshot doc, String uid);

        T remap(T record, Map<String, String> conflictIds);

        T find(String id);

        void insert(T record);

        void delete(String id);

        void markSynced(String id, long now);

        void markCloudSeen(String id, long cloudUpdatedAt);

        T conflictCopy(T cloud, long now, Map<String, String> conflictIds);

        void reassignCloudChildren(String originalId, String copyId);
    }

    private static SyncAdapter<TaskEntity> taskAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<TaskEntity>() {
            @Override
            public String id(TaskEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(TaskEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(TaskEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(TaskEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(TaskEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(TaskEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public TaskEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromDocumentLong(doc, ownerUid);
            }

            @Override
            public TaskEntity remap(TaskEntity record, Map<String, String> conflictIds) {
                return ConflictRelations.remapTask(record, conflictIds);
            }

            @Override
            public TaskEntity find(String id) {
                return database.taskDao().getById(id);
            }

            @Override
            public void insert(TaskEntity record) {
                database.taskDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.taskDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.taskDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.taskDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public TaskEntity conflictCopy(TaskEntity cloud, long now,
                                           Map<String, String> conflictIds) {
                String originalId = cloud.id;
                TaskEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_TASK, originalId, copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                database.planStepDao().reassignCloudTaskSteps(uid, originalId, copyId);
                database.noteDao().reassignCloudTaskNotes(uid, originalId, copyId);
            }
        };
    }

    private static SyncAdapter<GoalEntity> goalAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<GoalEntity>() {
            @Override
            public String id(GoalEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(GoalEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(GoalEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(GoalEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(GoalEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(GoalEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public GoalEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromGoalDocument(doc, ownerUid);
            }

            @Override
            public GoalEntity remap(GoalEntity record, Map<String, String> conflictIds) {
                return record;
            }

            @Override
            public GoalEntity find(String id) {
                return database.goalDao().getById(id);
            }

            @Override
            public void insert(GoalEntity record) {
                database.goalDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.goalDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.goalDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.goalDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public GoalEntity conflictCopy(GoalEntity cloud, long now,
                                           Map<String, String> conflictIds) {
                String originalId = cloud.id;
                GoalEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_GOAL, originalId, copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                database.taskDao().reassignCloudGoalTasks(uid, originalId, copyId);
                database.planDao().reassignCloudGoalPlans(uid, originalId, copyId);
                database.targetDao().reassignCloudGoalTargets(uid, originalId, copyId);
                database.milestoneDao().reassignCloudGoalMilestones(uid, originalId, copyId);
                database.noteDao().reassignCloudGoalNotes(uid, originalId, copyId);
            }
        };
    }

    private static SyncAdapter<TargetEntity> targetAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<TargetEntity>() {
            @Override
            public String id(TargetEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(TargetEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(TargetEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(TargetEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(TargetEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(TargetEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public TargetEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromTargetDocument(doc, ownerUid);
            }

            @Override
            public TargetEntity remap(TargetEntity record, Map<String, String> conflictIds) {
                return ConflictRelations.remapTarget(record, conflictIds);
            }

            @Override
            public TargetEntity find(String id) {
                return database.targetDao().getById(id);
            }

            @Override
            public void insert(TargetEntity record) {
                database.targetDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.targetDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.targetDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.targetDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public TargetEntity conflictCopy(TargetEntity cloud, long now,
                                             Map<String, String> conflictIds) {
                String originalId = cloud.id;
                TargetEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_TARGET, originalId,
                        copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                database.taskDao().reassignCloudTargetTasks(uid, originalId, copyId);
            }
        };
    }

    private static SyncAdapter<MilestoneEntity> milestoneAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<MilestoneEntity>() {
            @Override
            public String id(MilestoneEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(MilestoneEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(MilestoneEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(MilestoneEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(MilestoneEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(MilestoneEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public MilestoneEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromMilestoneDocument(doc, ownerUid);
            }

            @Override
            public MilestoneEntity remap(MilestoneEntity record, Map<String, String> conflictIds) {
                return ConflictRelations.remapMilestone(record, conflictIds);
            }

            @Override
            public MilestoneEntity find(String id) {
                return database.milestoneDao().getById(id);
            }

            @Override
            public void insert(MilestoneEntity record) {
                database.milestoneDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.milestoneDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.milestoneDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.milestoneDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public MilestoneEntity conflictCopy(MilestoneEntity cloud, long now,
                                                Map<String, String> conflictIds) {
                String originalId = cloud.id;
                MilestoneEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_MILESTONE, originalId,
                        copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                // Milestones have no child records.
            }
        };
    }

    private static SyncAdapter<PlanEntity> planAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<PlanEntity>() {
            @Override
            public String id(PlanEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(PlanEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(PlanEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(PlanEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(PlanEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(PlanEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public PlanEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromPlanDocument(doc, ownerUid);
            }

            @Override
            public PlanEntity remap(PlanEntity record, Map<String, String> conflictIds) {
                return ConflictRelations.remapPlan(record, conflictIds);
            }

            @Override
            public PlanEntity find(String id) {
                return database.planDao().getById(id);
            }

            @Override
            public void insert(PlanEntity record) {
                database.planDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.planDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.planDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.planDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public PlanEntity conflictCopy(PlanEntity cloud, long now,
                                           Map<String, String> conflictIds) {
                String originalId = cloud.id;
                PlanEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_PLAN, originalId, copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                database.taskDao().reassignCloudPlanTasks(uid, originalId, copyId);
                database.planStepDao().reassignCloudPlanSteps(uid, originalId, copyId);
                database.noteDao().reassignCloudPlanNotes(uid, originalId, copyId);
            }
        };
    }

    private static SyncAdapter<PlanStepEntity> stepAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<PlanStepEntity>() {
            @Override
            public String id(PlanStepEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(PlanStepEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(PlanStepEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(PlanStepEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(PlanStepEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(PlanStepEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public PlanStepEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromStepDocument(doc, ownerUid);
            }

            @Override
            public PlanStepEntity remap(PlanStepEntity record, Map<String, String> conflictIds) {
                return ConflictRelations.remapStep(record, conflictIds);
            }

            @Override
            public PlanStepEntity find(String id) {
                return database.planStepDao().getById(id);
            }

            @Override
            public void insert(PlanStepEntity record) {
                database.planStepDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.planStepDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.planStepDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.planStepDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public PlanStepEntity conflictCopy(PlanStepEntity cloud, long now,
                                               Map<String, String> conflictIds) {
                String originalId = cloud.id;
                PlanStepEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_STEP, originalId, copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                database.taskDao().reassignCloudStepTasks(uid, originalId, copyId);
            }
        };
    }

    private static SyncAdapter<NoteEntity> noteAdapter(AppDatabase database, String uid) {
        return new SyncAdapter<NoteEntity>() {
            @Override
            public String id(NoteEntity record) {
                return record.id;
            }

            @Override
            public String ownerId(NoteEntity record) {
                return record.ownerId;
            }

            @Override
            public String syncStatus(NoteEntity record) {
                return record.syncStatus;
            }

            @Override
            public long updatedAt(NoteEntity record) {
                return record.updatedAt;
            }

            @Override
            public long lastSyncedAt(NoteEntity record) {
                return record.lastSyncedAt;
            }

            @Override
            public Map<String, Object> toMap(NoteEntity record) {
                return FirestoreMapper.toMap(uid, record);
            }

            @Override
            public NoteEntity fromDocument(DocumentSnapshot doc, String ownerUid) {
                return FirestoreMapper.fromNoteDocument(doc, ownerUid);
            }

            @Override
            public NoteEntity remap(NoteEntity record, Map<String, String> conflictIds) {
                return ConflictRelations.remapNote(record, conflictIds);
            }

            @Override
            public NoteEntity find(String id) {
                return database.noteDao().getById(id);
            }

            @Override
            public void insert(NoteEntity record) {
                database.noteDao().insert(record);
            }

            @Override
            public void delete(String id) {
                database.noteDao().deleteById(id);
            }

            @Override
            public void markSynced(String id, long now) {
                database.noteDao().markSynced(id, now);
            }

            @Override
            public void markCloudSeen(String id, long cloudUpdatedAt) {
                database.noteDao().markCloudSeen(id, cloudUpdatedAt);
            }

            @Override
            public NoteEntity conflictCopy(NoteEntity cloud, long now,
                                           Map<String, String> conflictIds) {
                String originalId = cloud.id;
                NoteEntity copy = cloud;
                copy.id = UUID.randomUUID().toString();
                ConflictRelations.remember(conflictIds, SyncActions.TYPE_NOTE, originalId, copy.id);
                copy.title = ConflictRelations.conflictTitle(copy.title, now);
                copy.syncStatus = SyncState.LOCAL;
                copy.createdAt = now;
                copy.updatedAt = now;
                copy.lastSyncedAt = 0L;
                return copy;
            }

            @Override
            public void reassignCloudChildren(String originalId, String copyId) {
                // Notes have no child records.
            }
        };
    }

    private static String value(DocumentSnapshot doc, String key) {
        Object raw = doc.get(key);
        return raw == null ? "" : String.valueOf(raw);
    }

    private static long longValue(DocumentSnapshot doc, String key) {
        Object raw = doc.get(key);
        return raw instanceof Number ? ((Number) raw).longValue() : 0L;
    }
}
