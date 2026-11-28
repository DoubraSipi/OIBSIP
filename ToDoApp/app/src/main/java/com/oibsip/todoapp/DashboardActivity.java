package com.oibsip.todoapp;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DashboardActivity extends EtoActivity {

    private static final String TAG = "DashboardActivity";
    private static final String KEY_NOTE_FILTERS_HIDDEN = "noteFiltersHidden";

    // Keyed by UID so a new dashboard instance does not re-read an unchanged profile.
    private static String cachedProfileUid;
    private static String cachedProfileName;

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private SignOutCoordinator signOutCoordinator;
    private FirebaseUser user;
    private String ownerId;
    private boolean guestMode;
    private AppDatabase database;
    private TaskAdapter adapter;
    private GoalAdapter goalAdapter;
    private PlanAdapter planAdapter;
    private NoteAdapter noteAdapter;
    private String noteQuery = "";
    private String noteCategory;
    private boolean notePinnedOnly;
    private boolean noteFiltersHidden;
    private boolean updatingNoteCategories;
    private String currentSection = "home";
    private TextView greetingText;
    private TextView nameText;
    private EditText searchField;
    private Spinner sortSpinner;
    private TextView totalsText;
    private TextView emptyText;
    private String filter = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_dashboard);
        database = AppDatabase.get(this);
        if (savedInstanceState != null) {
            noteFiltersHidden = savedInstanceState.getBoolean(KEY_NOTE_FILTERS_HIDDEN, false);
        }

        user = FirebaseAuth.getInstance().getCurrentUser();
        if (user != null) {
            ownerId = user.getUid();
            guestMode = false;
            setupUi(null);
            return;
        }

        guestMode = true;
        ownerId = TaskEntity.OWNER_GUEST;
        executor.execute(() -> {
            ProfileEntity profile = database.profileDao().get(TaskEntity.OWNER_GUEST);
            runOnUiThread(() -> {
                if (profile == null) {
                    goToGuestProfile();
                } else {
                    setupUi(profile);
                }
            });
        });
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putBoolean(KEY_NOTE_FILTERS_HIDDEN, noteFiltersHidden);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (database != null && ownerId != null) {
            showSection(currentSection);
        }
    }

    private void setupUi(ProfileEntity guestProfile) {
        greetingText = findViewById(R.id.textDashboardGreeting);
        nameText = findViewById(R.id.textUserName);
        TextView emailText = findViewById(R.id.textUserEmail);
        TextView banner = findViewById(R.id.textModeBanner);
        View guestActions = findViewById(R.id.guestActions);
        View signOut = findViewById(R.id.buttonSignOut);

        if (guestMode) {
            // Guest mode keeps its existing locally stored profile-name behaviour.
            nameText.setText(guestProfile.fullName);
            emailText.setText(guestProfile.email == null ? "" : guestProfile.email);
            banner.setText(R.string.guest_banner);
            ((TextView) findViewById(R.id.textMoreName)).setText(guestProfile.fullName);
            ((TextView) findViewById(R.id.textMoreEmail)).setText(
                    guestProfile.email == null ? "" : guestProfile.email);
            ((TextView) findViewById(R.id.textModeBannerMore)).setText(R.string.guest_banner);
            guestActions.setVisibility(View.VISIBLE);
            signOut.setVisibility(View.GONE);
        } else {
            emailText.setText(user.getEmail());
            banner.setText(R.string.account_banner);
            ((TextView) findViewById(R.id.textMoreName)).setText(
                    user.getDisplayName() == null ? "" : user.getDisplayName());
            ((TextView) findViewById(R.id.textMoreEmail)).setText(user.getEmail());
            ((TextView) findViewById(R.id.textModeBannerMore)).setText(R.string.account_banner);
            guestActions.setVisibility(View.GONE);
            signOut.setVisibility(View.VISIBLE);

            String fallbackName = cleanName(user.getDisplayName());
            applyAccountName(fallbackName);
            loadAccountName(user.getUid(), fallbackName);
        }

        searchField = findViewById(R.id.editSearch);
        sortSpinner = findViewById(R.id.spinnerSort);
        totalsText = findViewById(R.id.textTotals);
        emptyText = findViewById(R.id.textEmpty);

        adapter = new TaskAdapter(new TaskAdapter.Listener() {
            @Override
            public void onToggle(TaskEntity task, boolean completed) {
                TaskRules.applyCompletion(task, completed, System.currentTimeMillis());
                if (!guestMode) {
                    task.syncStatus = TaskEntity.STATUS_PENDING_UPLOAD;
                }
                executor.execute(() -> {
                    database.taskDao().update(task);
                    ReminderScheduler.sync(DashboardActivity.this, ReminderRules.TYPE_TASK,
                            task.id, task.ownerId, task.title, task.reminderAt,
                            !TaskRules.isCompleted(task));
                    loadTasks();
                });
            }

            @Override
            public void onEdit(TaskEntity task) {
                openEditor(task.id);
            }

            @Override
            public void onDelete(TaskEntity task) {
                executor.execute(() -> {
                    long now = System.currentTimeMillis();
                    ReminderScheduler.cancel(DashboardActivity.this,
                            ReminderRules.TYPE_TASK, task.id);
                    SyncActions.delete(database, SyncActions.TYPE_TASK, task.id, now);
                    database.noteDao().clearTaskLinks(ownerId, task.id, now);
                    loadTasks();
                });
            }
        });

        RecyclerView recycler = findViewById(R.id.recyclerTasks);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        goalAdapter = new GoalAdapter(new GoalAdapter.Listener() {
            @Override
            public void onOpen(GoalEntity goal) {
                openGoalDetail(goal.id);
            }

            @Override
            public void onDelete(GoalEntity goal) {
                confirmDeleteGoal(goal);
            }
        });
        RecyclerView goalRecycler = findViewById(R.id.recyclerGoals);
        goalRecycler.setLayoutManager(new LinearLayoutManager(this));
        goalRecycler.setAdapter(goalAdapter);
        ((android.widget.CheckBox) findViewById(R.id.checkShowArchived))
                .setOnCheckedChangeListener((button, checked) -> loadGoals());

        planAdapter = new PlanAdapter(new PlanAdapter.Listener() {
            @Override
            public void onOpen(PlanEntity plan) {
                openPlanDetail(plan.id);
            }

            @Override
            public void onDelete(PlanEntity plan) {
                confirmDeletePlan(plan);
            }
        });
        RecyclerView planRecycler = findViewById(R.id.recyclerPlans);
        planRecycler.setLayoutManager(new LinearLayoutManager(this));
        planRecycler.setAdapter(planAdapter);
        ((Spinner) findViewById(R.id.spinnerPlanFilter))
                .setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                               int position, long id) {
                        loadPlans();
                    }

                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {
                    }
                });
        ((android.widget.CheckBox) findViewById(R.id.checkShowArchivedPlans))
                .setOnCheckedChangeListener((button, checked) -> loadPlans());

        noteAdapter = new NoteAdapter(new NoteAdapter.Listener() {
            @Override
            public void onOpen(NoteEntity note) {
                openNoteEditor(note.id);
            }

            @Override
            public void onDelete(NoteEntity note) {
                confirmDeleteNote(note);
            }

            @Override
            public void onPin(NoteEntity note) {
                toggleNotePin(note);
            }
        });
        RecyclerView noteRecycler = findViewById(R.id.recyclerNotes);
        noteRecycler.setLayoutManager(new LinearLayoutManager(this));
        noteRecycler.setAdapter(noteAdapter);
        ((EditText) findViewById(R.id.editNoteSearch)).addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int before, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                noteQuery = s.toString();
                loadNotes();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        ((Spinner) findViewById(R.id.spinnerNoteCategory))
                .setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(android.widget.AdapterView<?> parent, View view,
                                               int position, long id) {
                        if (!updatingNoteCategories) {
                            noteCategory = position == 0 ? null
                                    : parent.getItemAtPosition(position).toString();
                            loadNotes();
                        }
                    }

                    @Override
                    public void onNothingSelected(android.widget.AdapterView<?> parent) {
                    }
                });
        ((android.widget.CheckBox) findViewById(R.id.checkPinnedOnly))
                .setOnCheckedChangeListener((button, checked) -> {
                    notePinnedOnly = checked;
                    loadNotes();
                });
        findViewById(R.id.buttonAddNote).setOnClickListener(view -> openNoteEditor(null));

        View noteFilters = findViewById(R.id.noteFilters);
        ImageView noteFiltersArrow = findViewById(R.id.imageNoteFiltersArrow);
        applyNoteFiltersVisibility(noteFilters, noteFiltersArrow);
        findViewById(R.id.buttonNoteFiltersToggle).setOnClickListener(view -> {
            noteFiltersHidden = !noteFiltersHidden;
            applyNoteFiltersVisibility(noteFilters, noteFiltersArrow);
        });

        searchField.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int before, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                loadTasks();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        sortSpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                loadTasks();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {
            }
        });

        findViewById(R.id.buttonFilterAll).setOnClickListener(view -> setFilter(TaskRules.FILTER_ALL));
        findViewById(R.id.buttonFilterToday).setOnClickListener(view -> setFilter(TaskRules.FILTER_TODAY));
        findViewById(R.id.buttonFilterUpcoming).setOnClickListener(view -> setFilter(TaskRules.FILTER_UPCOMING));
        findViewById(R.id.buttonFilterOverdue).setOnClickListener(view -> setFilter(TaskRules.FILTER_OVERDUE));
        findViewById(R.id.buttonFilterCompleted).setOnClickListener(view -> setFilter(TaskRules.FILTER_COMPLETED));
        findViewById(R.id.buttonAddTask).setOnClickListener(view -> openEditor(null));

        if (guestMode) {
            findViewById(R.id.buttonSyncSignUp).setOnClickListener(view -> openAuth(RegisterActivity.class));
            findViewById(R.id.buttonSyncSignIn).setOnClickListener(view -> openAuth(LoginActivity.class));
            findViewById(R.id.buttonEditProfile).setOnClickListener(view -> {
                Intent intent = new Intent(this, GuestProfileActivity.class);
                intent.putExtra(GuestProfileActivity.EXTRA_EDIT, true);
                startActivity(intent);
            });
        } else {
            signOut.setOnClickListener(view -> signOut());
        }

        executor.execute(() -> ReminderScheduler.rescheduleForOwner(getApplicationContext(), ownerId));
        setFilter(TaskRules.FILTER_ALL);
        setupNavigation();
    }

    private void applyNoteFiltersVisibility(View filters, ImageView arrow) {
        filters.setVisibility(noteFiltersHidden ? View.GONE : View.VISIBLE);
        arrow.setRotation(noteFiltersHidden ? 0f : 180f);
        arrow.setContentDescription(getString(noteFiltersHidden
                ? R.string.note_show_filters
                : R.string.note_hide_filters));
    }

    private void setupNavigation() {
        findViewById(R.id.navHome).setOnClickListener(view -> showSection("home"));
        findViewById(R.id.navTasks).setOnClickListener(view -> showSection("tasks"));
        findViewById(R.id.navGoals).setOnClickListener(view -> showSection("goals"));
        findViewById(R.id.navPlans).setOnClickListener(view -> showSection("plans"));
        findViewById(R.id.navNotes).setOnClickListener(view -> showSection("notes"));
        findViewById(R.id.navMore).setOnClickListener(view -> showSection("more"));
        findViewById(R.id.buttonHomeAddTask).setOnClickListener(view -> {
            showSection("tasks");
            openEditor(null);
        });
        findViewById(R.id.buttonHomeAddGoal).setOnClickListener(view -> {
            showSection("goals");
            openGoalEditor(null);
        });
        findViewById(R.id.buttonHomeAddPlan).setOnClickListener(view -> {
            showSection("plans");
            openPlanEditor(null);
        });
        findViewById(R.id.buttonHomeInsights).setOnClickListener(view -> showSection("insights"));
        findViewById(R.id.buttonMoreInsights).setOnClickListener(view -> showSection("insights"));
        findViewById(R.id.buttonInsightsBack).setOnClickListener(view -> showSection("home"));
        findViewById(R.id.buttonAddGoal).setOnClickListener(view -> openGoalEditor(null));
        findViewById(R.id.buttonAddPlan).setOnClickListener(view -> openPlanEditor(null));
        findViewById(R.id.buttonOpenSettings).setOnClickListener(view ->
                startActivity(new Intent(this, SettingsActivity.class)));
        showSection("home");
    }

    private void showSection(String section) {
        currentSection = section;
        setSectionVisibility(R.id.sectionHome, "home".equals(section));
        setSectionVisibility(R.id.sectionTasks, "tasks".equals(section));
        setSectionVisibility(R.id.sectionGoals, "goals".equals(section));
        setSectionVisibility(R.id.sectionPlans, "plans".equals(section));
        setSectionVisibility(R.id.sectionNotes, "notes".equals(section));
        setSectionVisibility(R.id.sectionInsights, "insights".equals(section));
        setSectionVisibility(R.id.sectionMore, "more".equals(section));
        tintNavItem(R.id.navHomeIcon, "home".equals(section));
        tintNavItem(R.id.navTasksIcon, "tasks".equals(section));
        tintNavItem(R.id.navGoalsIcon, "goals".equals(section));
        tintNavItem(R.id.navPlansIcon, "plans".equals(section));
        tintNavItem(R.id.navNotesIcon, "notes".equals(section));
        tintNavItem(R.id.navMoreIcon, "more".equals(section));
        ((android.widget.ScrollView) findViewById(R.id.dashboardScroll)).scrollTo(0, 0);

        if ("home".equals(section)) {
            loadHomeOverview();
        } else if ("tasks".equals(section)) {
            loadTasks();
        } else if ("goals".equals(section)) {
            loadGoals();
        } else if ("plans".equals(section)) {
            loadPlans();
        } else if ("notes".equals(section)) {
            loadNotes();
        } else if ("insights".equals(section)) {
            loadInsights();
        }
    }

    private void setSectionVisibility(int id, boolean visible) {
        findViewById(id).setVisibility(visible ? View.VISIBLE : View.GONE);
    }

    private void tintNavItem(int id, boolean selected) {
        ((android.widget.ImageView) findViewById(id)).setColorFilter(
                getResources().getColor(selected ? R.color.accent : R.color.textSecondary, null));
    }

    private void loadHomeOverview() {
        TextView dateText = findViewById(R.id.textHomeDate);
        Calendar today = Calendar.getInstance();
        dateText.setText(DateFormat.getDateInstance(DateFormat.FULL).format(today.getTime()));

        final long dayStart = startOfToday();
        final long now = System.currentTimeMillis();
        executor.execute(() -> {
            List<TaskEntity> tasks = database.taskDao().getTasks(ownerId);
            int dueToday = 0;
            int completedToday = 0;
            int pending = 0;
            int overdue = 0;
            for (TaskEntity task : tasks) {
                if (TaskRules.isCompleted(task)) {
                    long doneAt = task.completedAt > 0 ? task.completedAt : task.updatedAt;
                    if (doneAt >= dayStart) {
                        completedToday++;
                    }
                } else {
                    pending++;
                    if (TaskRules.isOverdue(task, now)) {
                        overdue++;
                    } else if (TaskRules.isToday(task, now)) {
                        dueToday++;
                    }
                }
            }
            final int fDue = dueToday;
            final int fCompleted = completedToday;
            final int fPending = pending;
            final int fOverdue = overdue;
            final List<TaskEntity> recent = new ArrayList<>(tasks);
            Collections.sort(recent, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
            final StringBuilder activity = new StringBuilder();
            int shown = 0;
            for (TaskEntity task : recent) {
                if (shown >= 3) {
                    break;
                }
                if (activity.length() > 0) {
                    activity.append("\n");
                }
                activity.append(task.completed ? "✓ " : "• ").append(task.title);
                shown++;
            }

            List<GoalEntity> goals = database.goalDao().getActiveGoals(ownerId);
            int progressSum = 0;
            for (GoalEntity goal : goals) {
                progressSum += GoalProgress.percent(goal,
                        database.targetDao().getForGoal(goal.id),
                        database.milestoneDao().getForGoal(goal.id));
            }
            final int fActiveGoals = goals.size();
            final int fOverallProgress = goals.isEmpty() ? 0 : progressSum / goals.size();
            final int fUpcomingMilestones = database.milestoneDao().getUpcoming(
                    ownerId, now, now + 7 * 86400000L).size();

            List<PlanEntity> plans = database.planDao().getAll(ownerId);
            int activePlans = 0;
            int visiblePlans = 0;
            int planProgressSum = 0;
            for (PlanEntity plan : plans) {
                if (plan.archived) {
                    continue;
                }
                visiblePlans++;
                if (PlanProgress.isActive(plan, now)) {
                    activePlans++;
                }
                planProgressSum += PlanProgress.percent(plan,
                        database.planStepDao().getForPlan(plan.id));
            }
            final int fActivePlans = activePlans;
            final int fPlanProgress = visiblePlans == 0 ? 0 : planProgressSum / visiblePlans;

            List<GoalEntity> recentGoals = new ArrayList<>(goals);
            Collections.sort(recentGoals, (a, b) -> Long.compare(b.updatedAt, a.updatedAt));
            shown = 0;
            for (GoalEntity goal : recentGoals) {
                if (shown >= 2) {
                    break;
                }
                if (activity.length() > 0) {
                    activity.append("\n");
                }
                activity.append("○ ").append(goal.title);
                shown++;
            }
            final String fActivity = activity.toString();

            runOnUiThread(() -> {
                ((TextView) findViewById(R.id.textDueToday)).setText(
                        getString(R.string.home_due_today) + ": " + fDue);
                ((TextView) findViewById(R.id.textCompletedToday)).setText(
                        getString(R.string.home_completed) + ": " + fCompleted);
                ((TextView) findViewById(R.id.textPendingToday)).setText(
                        getString(R.string.home_pending) + ": " + fPending);
                ((TextView) findViewById(R.id.textOverdueToday)).setText(
                        getString(R.string.home_overdue) + ": " + fOverdue);
                ((TextView) findViewById(R.id.textRecentActivity)).setText(
                        fActivity.isEmpty()
                                ? getString(R.string.home_no_recent_activity)
                                : fActivity);
                ((TextView) findViewById(R.id.textActiveGoals)).setText(
                        getString(R.string.home_active_goals) + ": "
                                + getString(R.string.home_goal_count, fActiveGoals));
                ((TextView) findViewById(R.id.textGoalProgress)).setText(
                        getString(R.string.home_goal_progress) + ": "
                                + getString(R.string.goal_percent, fOverallProgress));
                ((ProgressBar) findViewById(R.id.progressGoalOverall)).setProgress(fOverallProgress);
                ((TextView) findViewById(R.id.textUpcomingMilestones)).setText(
                        getString(R.string.home_upcoming_milestones) + ": "
                                + getString(R.string.home_milestone_count, fUpcomingMilestones));
                ((TextView) findViewById(R.id.textActivePlans)).setText(
                        getString(R.string.home_active_plans) + ": " + fActivePlans);
                ((TextView) findViewById(R.id.textPlanProgressOverall)).setText(
                        getString(R.string.home_plan_progress) + ": "
                                + getString(R.string.plan_percent, fPlanProgress));
                ((ProgressBar) findViewById(R.id.progressPlanOverall)).setProgress(fPlanProgress);
            });
        });
    }

    private static long startOfToday() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar.getTimeInMillis();
    }

    private void loadInsights() {
        final long now = System.currentTimeMillis();
        executor.execute(() -> {
            List<TaskEntity> tasks = database.taskDao().getTasks(ownerId);
            List<GoalEntity> goals = database.goalDao().getAllGoals(ownerId);
            List<TargetEntity> targets = database.targetDao().getForOwner(ownerId);
            List<MilestoneEntity> milestones = database.milestoneDao().getForOwner(ownerId);
            List<PlanEntity> plans = database.planDao().getAll(ownerId);
            List<PlanStepEntity> steps = database.planStepDao().getForOwner(ownerId);
            final InsightsData data = InsightsCalculator.calculate(
                    tasks, goals, targets, milestones, plans, steps, now);

            boolean hasTrend = data.weeklyCompleted > 0 || data.previousWeeklyCompleted > 0
                    || data.monthlyCompleted > 0 || data.previousMonthlyCompleted > 0;
            for (int value : data.dailyCompletions) {
                if (value > 0) {
                    hasTrend = true;
                }
            }
            final boolean fHasTrend = hasTrend;

            runOnUiThread(() -> {
                ((TextView) findViewById(R.id.textInsightsEmpty)).setVisibility(
                        data.hasAnyData ? View.GONE : View.VISIBLE);
                ((TextView) findViewById(R.id.textInsightTotalTasks)).setText(
                        getString(R.string.insights_total_tasks, data.totalTasks));
                ((TextView) findViewById(R.id.textInsightCompletedTasks)).setText(
                        getString(R.string.insights_completed_tasks, data.completedTasks));
                ((TextView) findViewById(R.id.textInsightPendingTasks)).setText(
                        getString(R.string.insights_pending_tasks, data.pendingTasks));
                ((TextView) findViewById(R.id.textInsightOverdueTasks)).setText(
                        getString(R.string.insights_overdue_tasks, data.overdueTasks));
                ((TextView) findViewById(R.id.textInsightTaskRate)).setText(
                        getString(R.string.insights_task_completion_rate, data.completionRate));
                ((ProgressBar) findViewById(R.id.progressInsightTaskRate)).setProgress(
                        data.completionRate);

                ((TextView) findViewById(R.id.textInsightActiveGoals)).setText(
                        getString(R.string.insights_active_goals, data.activeGoals));
                ((TextView) findViewById(R.id.textInsightCompletedGoals)).setText(
                        getString(R.string.insights_completed_goals, data.completedGoals));
                ((TextView) findViewById(R.id.textInsightUpcomingMilestones)).setText(
                        getString(R.string.insights_upcoming_milestones, data.upcomingMilestones));
                ((TextView) findViewById(R.id.textInsightGoalProgress)).setText(
                        getString(R.string.insights_goal_progress, data.goalProgress));
                ((ProgressBar) findViewById(R.id.progressInsightGoalProgress)).setProgress(
                        data.goalProgress);

                ((TextView) findViewById(R.id.textInsightActivePlans)).setText(
                        getString(R.string.insights_active_plans, data.activePlans));
                ((TextView) findViewById(R.id.textInsightCompletedPlans)).setText(
                        getString(R.string.insights_completed_plans, data.completedPlans));
                ((TextView) findViewById(R.id.textInsightPlanRate)).setText(
                        getString(R.string.insights_plan_completion_rate, data.planCompletionRate));
                ((ProgressBar) findViewById(R.id.progressInsightPlanRate)).setProgress(
                        data.planCompletionRate);

                ((TextView) findViewById(R.id.textInsightWeekly)).setText(
                        getString(R.string.insights_weekly, data.weeklyCompleted,
                                data.previousWeeklyCompleted));
                ((TextView) findViewById(R.id.textInsightMonthly)).setText(
                        getString(R.string.insights_monthly, data.monthlyCompleted,
                                data.previousMonthlyCompleted));
                ((TextView) findViewById(R.id.textInsightTrendEmpty)).setVisibility(
                        fHasTrend ? View.GONE : View.VISIBLE);
                ((TrendChartView) findViewById(R.id.chartDailyCompletions)).setVisibility(
                        fHasTrend ? View.VISIBLE : View.GONE);
                ((TrendChartView) findViewById(R.id.chartDailyCompletions)).setData(
                        data.dailyCompletions, data.dailyLabels);
            });
        });
    }

    private void loadGoals() {
        final boolean includeArchived =
                ((android.widget.CheckBox) findViewById(R.id.checkShowArchived)).isChecked();
        executor.execute(() -> {
            List<GoalEntity> goals = includeArchived
                    ? database.goalDao().getAllGoals(ownerId)
                    : database.goalDao().getActiveGoals(ownerId);
            for (GoalEntity goal : goals) {
                goal.percent = GoalProgress.percent(goal,
                        database.targetDao().getForGoal(goal.id),
                        database.milestoneDao().getForGoal(goal.id));
            }
            runOnUiThread(() -> {
                goalAdapter.submit(goals);
                findViewById(R.id.textGoalsEmpty).setVisibility(
                        goals.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void openGoalEditor(String goalId) {
        Intent intent = new Intent(this, GoalEditorActivity.class);
        intent.putExtra(GoalEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (goalId != null) {
            intent.putExtra(GoalEditorActivity.EXTRA_GOAL_ID, goalId);
        }
        startActivity(intent);
    }

    private void openGoalDetail(String goalId) {
        Intent intent = new Intent(this, GoalDetailActivity.class);
        intent.putExtra(GoalDetailActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(GoalDetailActivity.EXTRA_GOAL_ID, goalId);
        startActivity(intent);
    }

    private void confirmDeleteGoal(GoalEntity goal) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.goal_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.goal_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        long now = System.currentTimeMillis();
                        ReminderScheduler.cancel(DashboardActivity.this,
                                ReminderRules.TYPE_GOAL, goal.id);
                        for (MilestoneEntity milestone :
                                database.milestoneDao().getForGoal(goal.id)) {
                            ReminderScheduler.cancel(DashboardActivity.this,
                                    ReminderRules.TYPE_MILESTONE, milestone.id);
                        }
                        SyncActions.deleteGoalCascade(database, ownerId, goal.id, now);
                        runOnUiThread(() -> {
                            Toast.makeText(this, R.string.goal_deleted_message,
                                    Toast.LENGTH_SHORT).show();
                            loadGoals();
                        });
                    });
                })
                .show();
    }

    private void loadPlans() {
        final int filterIndex = ((Spinner) findViewById(R.id.spinnerPlanFilter))
                .getSelectedItemPosition();
        final boolean includeArchived =
                ((android.widget.CheckBox) findViewById(R.id.checkShowArchivedPlans)).isChecked();
        executor.execute(() -> {
            List<PlanEntity> all = database.planDao().getAll(ownerId);
            long now = System.currentTimeMillis();
            List<PlanEntity> result = new ArrayList<>();
            for (PlanEntity plan : all) {
                if (!includeArchived && plan.archived) {
                    continue;
                }
                boolean matches;
                switch (filterIndex) {
                    case 1:
                        matches = PlanProgress.isUpcoming(plan, now);
                        break;
                    case 2:
                        matches = PlanProgress.isCompleted(plan);
                        break;
                    case 3:
                        matches = true;
                        break;
                    default:
                        matches = PlanProgress.isActive(plan, now);
                        break;
                }
                if (!matches) {
                    continue;
                }
                plan.percent = PlanProgress.percent(plan,
                        database.planStepDao().getForPlan(plan.id));
                plan.statusLabel = planStatusLabel(plan, now);
                result.add(plan);
            }
            final List<PlanEntity> finalResult = result;
            runOnUiThread(() -> {
                planAdapter.submit(finalResult);
                TextView empty = findViewById(R.id.textPlansEmpty);
                empty.setText(filterIndex == 0 && !includeArchived
                        ? R.string.plan_empty : R.string.plan_no_results);
                empty.setVisibility(finalResult.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private String planStatusLabel(PlanEntity plan, long now) {
        StringBuilder label = new StringBuilder();
        if (plan.archived) {
            label.append(getString(R.string.plan_status_archived));
        } else if (PlanProgress.isCompleted(plan)) {
            label.append(getString(R.string.plan_status_completed));
        } else if (PlanProgress.isUpcoming(plan, now)) {
            label.append(getString(R.string.plan_status_upcoming));
        } else {
            label.append(getString(R.string.plan_status_active));
        }
        String[] types = getResources().getStringArray(R.array.plan_types);
        int typeIndex = PlanEditorActivity.typeIndex(plan.type);
        label.append("  |  ").append(types[Math.max(0, Math.min(types.length - 1, typeIndex))]);
        if (plan.goalId != null) {
            GoalEntity linkedGoal = database.goalDao().getById(plan.goalId);
            if (linkedGoal != null) {
                label.append("  |  ").append(linkedGoal.title);
            }
        }
        return label.toString();
    }

    private void openPlanEditor(String planId) {
        Intent intent = new Intent(this, PlanEditorActivity.class);
        intent.putExtra(PlanEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (planId != null) {
            intent.putExtra(PlanEditorActivity.EXTRA_PLAN_ID, planId);
        }
        startActivity(intent);
    }

    private void openPlanDetail(String planId) {
        Intent intent = new Intent(this, PlanDetailActivity.class);
        intent.putExtra(PlanDetailActivity.EXTRA_OWNER_ID, ownerId);
        intent.putExtra(PlanDetailActivity.EXTRA_PLAN_ID, planId);
        startActivity(intent);
    }

    private void confirmDeletePlan(PlanEntity plan) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.plan_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.plan_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        long now = System.currentTimeMillis();
                        ReminderScheduler.cancel(DashboardActivity.this,
                                ReminderRules.TYPE_PLAN, plan.id);
                        SyncActions.deletePlanCascade(database, ownerId, plan.id, now);
                        runOnUiThread(() -> {
                            Toast.makeText(this, R.string.plan_deleted_message,
                                    Toast.LENGTH_SHORT).show();
                            loadPlans();
                        });
                    });
                })
                .show();
    }

    private void loadNotes() {
        final String query = noteQuery;
        final String category = noteCategory;
        final boolean pinnedOnly = notePinnedOnly;
        executor.execute(() -> {
            List<NoteEntity> allNotes = database.noteDao().getAll(ownerId);
            List<String> categories = database.noteDao().getCategories(ownerId);
            final List<NoteEntity> result = NoteOrganization.filterAndSort(
                    allNotes, query, category, pinnedOnly);
            runOnUiThread(() -> {
                updateNoteCategorySpinner(categories, category);
                noteAdapter.submit(result);
                TextView empty = findViewById(R.id.textNotesEmpty);
                empty.setText(query == null || query.trim().isEmpty()
                        ? R.string.note_empty : R.string.note_no_results);
                empty.setVisibility(result.isEmpty() ? View.VISIBLE : View.GONE);
            });
        });
    }

    private void updateNoteCategorySpinner(List<String> categories, String selected) {
        List<String> values = new ArrayList<>();
        values.add(getString(R.string.note_all_categories));
        values.addAll(categories);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        updatingNoteCategories = true;
        Spinner spinner = findViewById(R.id.spinnerNoteCategory);
        spinner.setAdapter(adapter);
        spinner.setSelection(selected == null ? 0 : Math.max(0, values.indexOf(selected)));
        updatingNoteCategories = false;
    }

    private void openNoteEditor(String noteId) {
        Intent intent = new Intent(this, NoteEditorActivity.class);
        intent.putExtra(NoteEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (noteId != null) {
            intent.putExtra(NoteEditorActivity.EXTRA_NOTE_ID, noteId);
        }
        startActivity(intent);
    }

    private void confirmDeleteNote(NoteEntity note) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.note_delete_confirm)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.note_delete, (dialog, which) -> {
                    executor.execute(() -> {
                        SyncActions.delete(database, SyncActions.TYPE_NOTE, note.id,
                                System.currentTimeMillis());
                        runOnUiThread(() -> {
                            Toast.makeText(this, R.string.note_deleted_message,
                                    Toast.LENGTH_SHORT).show();
                            loadNotes();
                        });
                    });
                })
                .show();
    }

    private void toggleNotePin(NoteEntity note) {
        final boolean pinned = !note.pinned;
        executor.execute(() -> {
            database.noteDao().setPinned(note.id, pinned, System.currentTimeMillis());
            runOnUiThread(() -> {
                Toast.makeText(this, pinned
                                ? R.string.note_pinned_message : R.string.note_unpinned_message,
                        Toast.LENGTH_SHORT).show();
                loadNotes();
            });
        });
    }

    private void loadAccountName(String uid, String fallbackName) {
        if (uid == null || uid.trim().isEmpty()) {
            return;
        }
        if (uid.equals(cachedProfileUid) && cachedProfileName != null) {
            applyAccountName(cachedProfileName);
            return;
        }

        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(snapshot -> {
                    if (!isCurrentUser(uid)) {
                        return;
                    }
                    String firestoreName = snapshot == null
                            ? "" : cleanName(snapshot.getString("fullName"));
                    if (firestoreName.isEmpty()) {
                        // Nothing useful to cache; let the next dashboard open try again.
                        applyAccountName(fallbackName);
                        return;
                    }
                    cachedProfileUid = uid;
                    cachedProfileName = firestoreName;
                    applyAccountName(firestoreName);
                })
                .addOnFailureListener(error -> {
                    if (!isCurrentUser(uid)) {
                        return;
                    }
                    // Leave the fallback visible; the rest of the dashboard stays usable.
                    Log.w(TAG, "Could not read Firestore profile name", error);
                    applyAccountName(fallbackName);
                });
    }

    private void applyAccountName(String name) {
        runOnUiThread(() -> {
            if (greetingText == null || nameText == null) {
                return;
            }
            String displayName = cleanName(name);
            if (displayName.isEmpty()) {
                greetingText.setText(R.string.dashboard_title);
                nameText.setVisibility(View.GONE);
            } else {
                greetingText.setText(getString(R.string.dashboard_greeting_name, displayName));
                nameText.setVisibility(View.VISIBLE);
                nameText.setText(getString(R.string.signed_in_as) + " " + displayName);
                TextView moreName = findViewById(R.id.textMoreName);
                if (moreName != null) {
                    moreName.setText(displayName);
                }
            }
        });
    }

    private static String cleanName(String name) {
        return name == null ? "" : name.trim();
    }

    private static boolean isCurrentUser(String uid) {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        return current != null && uid.equals(current.getUid());
    }

    private void setFilter(String value) {
        filter = value;
        int[] buttons = {R.id.buttonFilterAll, R.id.buttonFilterToday,
                R.id.buttonFilterUpcoming, R.id.buttonFilterOverdue,
                R.id.buttonFilterCompleted};
        String[] values = {TaskRules.FILTER_ALL, TaskRules.FILTER_TODAY,
                TaskRules.FILTER_UPCOMING, TaskRules.FILTER_OVERDUE,
                TaskRules.FILTER_COMPLETED};
        for (int i = 0; i < buttons.length; i++) {
            boolean selected = values[i].equals(filter);
            Button button = findViewById(buttons[i]);
            button.setBackgroundResource(selected
                    ? R.drawable.bg_button_primary : R.drawable.bg_button_secondary);
            button.setTextColor(getResources().getColor(selected
                    ? R.color.textOnViolet : R.color.accent, null));
        }
        loadTasks();
    }

    private void openEditor(String taskId) {
        Intent intent = new Intent(this, TaskEditorActivity.class);
        intent.putExtra(TaskEditorActivity.EXTRA_OWNER_ID, ownerId);
        if (taskId != null) {
            intent.putExtra(TaskEditorActivity.EXTRA_TASK_ID, taskId);
        }
        startActivity(intent);
    }

    private void openAuth(Class<? extends Activity> target) {
        Intent intent = new Intent(this, target);
        intent.putExtra(RegisterActivity.EXTRA_MIGRATE, true);
        startActivity(intent);
    }

    private void loadTasks() {
        final String query = searchField.getText().toString().trim().toLowerCase(Locale.ROOT);
        final int sortIndex = sortSpinner.getSelectedItemPosition();
        final long now = System.currentTimeMillis();
        executor.execute(() -> {
            List<TaskEntity> all = database.taskDao().getTasks(ownerId);
            int activeCount = database.taskDao().activeCount(ownerId);
            int completedCount = database.taskDao().completedCount(ownerId);

            List<TaskEntity> result = new ArrayList<>();
            for (TaskEntity task : all) {
                if (!TaskRules.matchesFilter(filter, task, now)) {
                    continue;
                }
                if (!query.isEmpty()) {
                    String haystack = ((task.title == null ? "" : task.title) + " "
                            + (task.description == null ? "" : task.description) + " "
                            + (task.category == null ? "" : task.category)).toLowerCase(Locale.ROOT);
                    if (!haystack.contains(query)) {
                        continue;
                    }
                }
                result.add(task);
            }

            if (sortIndex == 1) {
                Collections.sort(result, Comparator.comparingLong(
                        (TaskEntity task) -> task.dueDate == 0 ? Long.MAX_VALUE : task.dueDate));
            } else if (sortIndex == 2) {
                Collections.sort(result, (left, right) -> {
                    int byPriority = Integer.compare(right.priority, left.priority);
                    return byPriority != 0 ? byPriority : Long.compare(right.createdAt, left.createdAt);
                });
            }

            final List<TaskEntity> finalResult = result;
            final int active = activeCount;
            final int completed = completedCount;
            final boolean filtered = !TaskRules.FILTER_ALL.equals(filter) || !query.isEmpty();
            runOnUiThread(() -> {
                adapter.submit(finalResult);
                totalsText.setText(getString(R.string.totals, active, completed));
                emptyText.setVisibility(finalResult.isEmpty() ? View.VISIBLE : View.GONE);
                emptyText.setText(finalResult.isEmpty()
                        ? (filtered ? R.string.no_results : R.string.no_tasks)
                        : R.string.no_tasks);
            });
        });
    }

    private void signOut() {
        FirebaseUser current = FirebaseAuth.getInstance().getCurrentUser();
        if (current == null) {
            goToWelcome();
            return;
        }
        signOutCoordinator = new SignOutCoordinator(this, database, current.getUid(), executor,
                new SignOutCoordinator.Callback() {
                    @Override
                    public void onSignedOut() {
                        cachedProfileUid = null;
                        cachedProfileName = null;
                        goToWelcome();
                    }

                    @Override
                    public void onCancelled() {
                        // The user stayed signed in; the cached profile is still valid.
                    }
                });
        signOutCoordinator.start();
    }

    @Override
    protected void onDestroy() {
        if (signOutCoordinator != null) {
            signOutCoordinator.cancel();
        }
        super.onDestroy();
    }

    private void goToGuestProfile() {
        Intent intent = new Intent(this, GuestProfileActivity.class);
        intent.putExtra(GuestProfileActivity.EXTRA_EDIT, false);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void goToWelcome() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
