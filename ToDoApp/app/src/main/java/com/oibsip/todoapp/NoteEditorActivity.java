package com.oibsip.todoapp;

import android.app.AlertDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Creates and edits notes, with optional goal, plan and task associations. */
public class NoteEditorActivity extends EtoActivity {

    public static final String EXTRA_OWNER_ID = "extra_owner_id";
    public static final String EXTRA_NOTE_ID = "extra_note_id";
    public static final String EXTRA_GOAL_ID = "extra_goal_id";
    public static final String EXTRA_PLAN_ID = "extra_plan_id";
    public static final String EXTRA_TASK_ID = "extra_task_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String ownerId;
    private String noteId;
    private NoteEntity currentNote;
    private EditText titleField;
    private EditText bodyField;
    private EditText categoryField;
    private EditText tagsField;
    private CheckBox pinnedCheck;
    private Spinner goalSpinner;
    private Spinner planSpinner;
    private Spinner taskSpinner;
    private TextView errorText;
    private final List<GoalEntity> goals = new ArrayList<>();
    private final List<PlanEntity> plans = new ArrayList<>();
    private final List<TaskEntity> tasks = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_note_editor);

        ownerId = getIntent().getStringExtra(EXTRA_OWNER_ID);
        noteId = getIntent().getStringExtra(EXTRA_NOTE_ID);
        if (ownerId == null || ownerId.trim().isEmpty()) {
            ownerId = TaskEntity.OWNER_GUEST;
        }

        titleField = findViewById(R.id.editNoteTitle);
        bodyField = findViewById(R.id.editNoteBody);
        categoryField = findViewById(R.id.editNoteCategory);
        tagsField = findViewById(R.id.editNoteTags);
        pinnedCheck = findViewById(R.id.checkNotePinned);
        goalSpinner = findViewById(R.id.spinnerNoteGoal);
        planSpinner = findViewById(R.id.spinnerNotePlan);
        taskSpinner = findViewById(R.id.spinnerNoteTask);
        errorText = findViewById(R.id.textNoteError);

        findViewById(R.id.buttonSaveNote).setOnClickListener(view -> save());
        findViewById(R.id.textNoteEditorBack).setOnClickListener(view -> finish());

        if (noteId != null) {
            ((TextView) findViewById(R.id.textNoteEditorTitle)).setText(R.string.note_edit);
            View delete = findViewById(R.id.buttonDeleteNote);
            delete.setVisibility(View.VISIBLE);
            delete.setOnClickListener(view -> confirmDelete());
        }
        loadNoteAndAssociations();
    }

    private void loadNoteAndAssociations() {
        executor.execute(() -> {
            AppDatabase database = AppDatabase.get(this);
            NoteEntity note = noteId == null ? null : database.noteDao().getById(noteId);
            if (noteId != null && (note == null || !ownerId.equals(note.ownerId))) {
                runOnUiThread(this::finish);
                return;
            }
            List<GoalEntity> ownerGoals = database.goalDao().getAllGoals(ownerId);
            List<PlanEntity> ownerPlans = database.planDao().getAll(ownerId);
            List<TaskEntity> ownerTasks = database.taskDao().getTasks(ownerId);
            runOnUiThread(() -> {
                goals.clear();
                goals.addAll(ownerGoals);
                plans.clear();
                plans.addAll(ownerPlans);
                tasks.clear();
                tasks.addAll(ownerTasks);
                populateSpinners(note);
                if (note != null) {
                    applyNote(note);
                }
            });
        });
    }

    private void applyNote(NoteEntity note) {
        currentNote = note;
        titleField.setText(note.title);
        bodyField.setText(note.body);
        categoryField.setText(note.category);
        tagsField.setText(note.tags);
        pinnedCheck.setChecked(note.pinned);
    }

    private void populateSpinners(NoteEntity note) {
        List<String> owners = new ArrayList<>();
        owners.add(getString(R.string.note_no_goal));
        for (GoalEntity goal : goals) {
            owners.add(goal.title);
        }
        goalSpinner.setAdapter(adapter(owners));
        goalSpinner.setSelection(indexOf(owners, note != null ? note.goalId
                : getIntent().getStringExtra(EXTRA_GOAL_ID), goals));

        List<String> planLabels = new ArrayList<>();
        planLabels.add(getString(R.string.note_no_plan));
        for (PlanEntity plan : plans) {
            planLabels.add(plan.title);
        }
        planSpinner.setAdapter(adapter(planLabels));
        planSpinner.setSelection(indexOf(planLabels, note != null ? note.planId
                : getIntent().getStringExtra(EXTRA_PLAN_ID), plans));

        List<String> taskLabels = new ArrayList<>();
        taskLabels.add(getString(R.string.note_no_task));
        for (TaskEntity task : tasks) {
            taskLabels.add(task.title);
        }
        taskSpinner.setAdapter(adapter(taskLabels));
        taskSpinner.setSelection(indexOf(taskLabels, note != null ? note.taskId
                : getIntent().getStringExtra(EXTRA_TASK_ID), tasks));
    }

    private ArrayAdapter<String> adapter(List<String> values) {
        ArrayAdapter<String> result = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        result.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return result;
    }

    private static int indexOf(List<String> labels, String id, List<?> records) {
        if (id == null) {
            return 0;
        }
        for (int i = 0; i < records.size(); i++) {
            Object record = records.get(i);
            String recordId = record instanceof GoalEntity ? ((GoalEntity) record).id
                    : record instanceof PlanEntity ? ((PlanEntity) record).id
                    : ((TaskEntity) record).id;
            if (id.equals(recordId)) {
                return i + 1;
            }
        }
        return 0;
    }

    private String selectedId(Spinner spinner, List<?> records) {
        int position = spinner.getSelectedItemPosition();
        if (position <= 0 || position > records.size()) {
            return null;
        }
        Object record = records.get(position - 1);
        return record instanceof GoalEntity ? ((GoalEntity) record).id
                : record instanceof PlanEntity ? ((PlanEntity) record).id
                : ((TaskEntity) record).id;
    }

    private void save() {
        String title = titleField.getText().toString().trim();
        if (title.isEmpty()) {
            errorText.setText(R.string.note_title_required);
            errorText.setVisibility(View.VISIBLE);
            return;
        }
        final String finalTitle = title;
        final String body = bodyField.getText().toString().trim();
        final String category = categoryField.getText().toString().trim();
        final String tags = tagsField.getText().toString().trim();
        final boolean pinned = pinnedCheck.isChecked();
        final String goalId = selectedId(goalSpinner, goals);
        final String planId = selectedId(planSpinner, plans);
        final String taskId = selectedId(taskSpinner, tasks);
        final long now = System.currentTimeMillis();

        executor.execute(() -> {
            NoteEntity note = currentNote;
            if (note == null) {
                note = new NoteEntity();
                note.id = UUID.randomUUID().toString();
                note.ownerId = ownerId;
                note.ownerType = TaskEntity.OWNER_GUEST.equals(ownerId) ? "guest" : "account";
                note.createdAt = now;
            }
            note.title = finalTitle;
            note.body = body;
            note.category = category.isEmpty() ? null : category;
            note.tags = tags.isEmpty() ? null : tags;
            note.pinned = pinned;
            note.goalId = goalId;
            note.planId = planId;
            note.taskId = taskId;
            note.updatedAt = now;
            note.syncStatus = SyncActions.statusForUpdate(ownerId, note.syncStatus);
            AppDatabase.get(this).noteDao().insert(note);
            runOnUiThread(() -> {
                Toast.makeText(this, R.string.note_saved_message, Toast.LENGTH_SHORT).show();
                finish();
            });
        });
    }

    private void confirmDelete() {
        new AlertDialog.Builder(this)
                .setMessage(R.string.note_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.note_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        SyncActions.delete(AppDatabase.get(this), SyncActions.TYPE_NOTE, noteId,
                                System.currentTimeMillis());
                        runOnUiThread(() -> {
                            Toast.makeText(this, R.string.note_deleted_message,
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        });
                    });
                })
                .show();
    }
}
