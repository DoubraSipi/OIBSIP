package com.oibsip.todoapp;

import android.app.Application;

import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.ExistingWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.OneTimeWorkRequest;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;

import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

public class TodoApplication extends Application {

    public static final String SYNC_WORK_NAME = "oibsip-todo-sync";
    public static final String SYNC_NOW_WORK_NAME = "oibsip-todo-sync-now";

    @Override
    public void onCreate() {
        super.onCreate();
        scheduleSync();
        rescheduleReminders();
    }

    private void rescheduleReminders() {
        Executors.newSingleThreadExecutor().execute(() -> {
            FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
            String ownerId = user == null ? TaskEntity.OWNER_GUEST : user.getUid();
            ReminderScheduler.rescheduleForOwner(this, ownerId);
        });
    }

    private void scheduleSync() {
        Constraints constraints = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build();

        PeriodicWorkRequest request = new PeriodicWorkRequest.Builder(
                SyncWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build();

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
                SYNC_WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request);

        OneTimeWorkRequest immediate = new OneTimeWorkRequest.Builder(SyncWorker.class)
                .setConstraints(constraints)
                .build();
        WorkManager.getInstance(this).enqueueUniqueWork(
                SYNC_NOW_WORK_NAME, ExistingWorkPolicy.KEEP, immediate);
    }
}
