package com.oibsip.todoapp;

import android.content.Context;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Transaction;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Moves a guest's local records into an account without duplicating existing cloud documents. */
public final class MigrationManager {

    public interface Callback {
        void onProgress(int done, int total);

        void onSuccess(int count);

        void onFailure(String message);
    }

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final String GUEST = TaskEntity.OWNER_GUEST;
    private static final Object CANCEL_LOCK = new Object();
    private static final Set<String> CANCELLED_UIDS =
            Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    private MigrationManager() {
    }

    /** Prevents an in-flight migration from relabelling guest rows after the user signs out. */
    static void cancel(String uid) {
        if (uid == null) {
            return;
        }
        synchronized (CANCEL_LOCK) {
            CANCELLED_UIDS.add(uid);
        }
    }

    static void resume(String uid) {
        if (uid == null) {
            return;
        }
        synchronized (CANCEL_LOCK) {
            CANCELLED_UIDS.remove(uid);
        }
    }

    private static boolean isCancelled(String uid) {
        synchronized (CANCEL_LOCK) {
            return CANCELLED_UIDS.contains(uid);
        }
    }

    public static void migrate(final Context context, final String uid, final Callback callback) {
        resume(uid);
        EXECUTOR.execute(() -> {
            if (isCancelled(uid)) {
                return;
            }
            AppDatabase database = AppDatabase.get(context);
            ProfileEntity guestProfile = database.profileDao().get(GUEST);
            List<TaskEntity> guestTasks = database.taskDao().getTasks(GUEST);
            List<GoalEntity> guestGoals = database.goalDao().getAllGoals(GUEST);
            List<TargetEntity> guestTargets = database.targetDao().getForOwner(GUEST);
            List<MilestoneEntity> guestMilestones = database.milestoneDao().getForOwner(GUEST);
            List<PlanEntity> guestPlans = database.planDao().getAll(GUEST);
            List<PlanStepEntity> guestSteps = database.planStepDao().getForOwner(GUEST);
            List<NoteEntity> guestNotes = database.noteDao().getAll(GUEST);
            final long now = System.currentTimeMillis();

            FirebaseFirestore firestore = FirebaseFirestore.getInstance();
            final DocumentReference profileRef = firestore.collection("users").document(uid);
            final List<PendingWrite> writes = new ArrayList<>();

            if (guestProfile != null) {
                writes.add(new PendingWrite(profileRef,
                        FirestoreMapper.toMap(uid, guestProfile)));
            }
            addWrites(profileRef.collection("tasks"), guestTasks, record ->
                    FirestoreMapper.toMap(uid, record), writes);
            addWrites(profileRef.collection("goals"), guestGoals, record ->
                    FirestoreMapper.toMap(uid, record), writes);
            addWrites(profileRef.collection("targets"), guestTargets, record ->
                    FirestoreMapper.toMap(uid, record), writes);
            addWrites(profileRef.collection("milestones"), guestMilestones, record ->
                    FirestoreMapper.toMap(uid, record), writes);
            addWrites(profileRef.collection("plans"), guestPlans, record ->
                    FirestoreMapper.toMap(uid, record), writes);
            addWrites(profileRef.collection("planSteps"), guestSteps, record ->
                    FirestoreMapper.toMap(uid, record), writes);
            addWrites(profileRef.collection("notes"), guestNotes, record ->
                    FirestoreMapper.toMap(uid, record), writes);

            final int total = writes.size();
            if (total == 0) {
                callback.onProgress(0, 0);
                callback.onSuccess(0);
                return;
            }
            try {
                Tasks.await(firestore.runTransaction((Transaction.Function<Void>) transaction -> {
                    // Firestore requires every read to happen before any write.
                    for (PendingWrite write : writes) {
                        write.exists = transaction.get(write.reference).exists();
                    }
                    int done = 0;
                    for (PendingWrite write : writes) {
                        if (!write.exists) {
                            transaction.set(write.reference, write.data);
                        }
                        done++;
                        callback.onProgress(done, total);
                    }
                    return null;
                }), 120, TimeUnit.SECONDS);

                // Local ownership is changed only after the cloud transfer succeeds and only if
                // the user has not cancelled sign-out in the meantime.
                synchronized (CANCEL_LOCK) {
                    if (CANCELLED_UIDS.contains(uid)) {
                        return;
                    }
                    ReminderScheduler.cancelAllForOwner(context, GUEST);
                    database.taskDao().reassignGuestTasks(uid, now);
                    database.goalDao().reassignGuestGoals(uid, now);
                    database.targetDao().reassignGuestTargets(uid, now);
                    database.milestoneDao().reassignGuestMilestones(uid, now);
                    database.planDao().reassignGuestPlans(uid, now);
                    database.planStepDao().reassignGuestPlanSteps(uid, now);
                    database.noteDao().reassignGuestNotes(uid, now);
                    if (guestProfile != null) {
                        database.profileDao().reassignGuestProfile(uid, now);
                    }
                    ReminderScheduler.rescheduleForOwner(context, uid);
                }
                callback.onSuccess(total);
            } catch (Exception error) {
                callback.onFailure(context.getString(R.string.error_network));
            }
        });
    }

    private interface Mapper<T> {
        Map<String, Object> map(T record);
    }

    private static <T> void addWrites(CollectionReference collection, List<T> records,
                                      Mapper<T> mapper, List<PendingWrite> writes) {
        for (T record : records) {
            String id = recordId(record);
            if (id != null && !id.isEmpty()) {
                writes.add(new PendingWrite(collection.document(id), mapper.map(record)));
            }
        }
    }

    private static String recordId(Object record) {
        if (record instanceof TaskEntity) {
            return ((TaskEntity) record).id;
        }
        if (record instanceof GoalEntity) {
            return ((GoalEntity) record).id;
        }
        if (record instanceof TargetEntity) {
            return ((TargetEntity) record).id;
        }
        if (record instanceof MilestoneEntity) {
            return ((MilestoneEntity) record).id;
        }
        if (record instanceof PlanEntity) {
            return ((PlanEntity) record).id;
        }
        if (record instanceof PlanStepEntity) {
            return ((PlanStepEntity) record).id;
        }
        if (record instanceof NoteEntity) {
            return ((NoteEntity) record).id;
        }
        return null;
    }

    private static final class PendingWrite {
        private final DocumentReference reference;
        private final Map<String, Object> data;
        private boolean exists;

        private PendingWrite(DocumentReference reference, Map<String, Object> data) {
            this.reference = reference;
            this.data = data;
        }
    }
}
