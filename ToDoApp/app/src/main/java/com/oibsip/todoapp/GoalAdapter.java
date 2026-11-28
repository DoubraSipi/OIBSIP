package com.oibsip.todoapp;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class GoalAdapter extends RecyclerView.Adapter<GoalAdapter.ViewHolder> {

    public interface Listener {
        void onOpen(GoalEntity goal);

        void onDelete(GoalEntity goal);
    }

    private final List<GoalEntity> goals = new ArrayList<>();
    private final Listener listener;

    public GoalAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<GoalEntity> items) {
        goals.clear();
        goals.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_goal, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        GoalEntity goal = goals.get(position);
        Context context = holder.itemView.getContext();
        holder.title.setText(goal.title);

        StringBuilder meta = new StringBuilder();
        if (goal.category != null && !goal.category.isEmpty()) {
            meta.append(goal.category);
        }
        if (goal.status != null) {
            if (meta.length() > 0) {
                meta.append("  |  ");
            }
            meta.append(statusLabel(context, goal.status));
        }
        if (goal.deadline > 0) {
            if (meta.length() > 0) {
                meta.append("  |  ");
            }
            meta.append(android.text.format.DateFormat.getDateFormat(context)
                    .format(new java.util.Date(goal.deadline)));
        }
        holder.meta.setText(meta.toString());

        int percent = goal.percent;
        holder.progress.setProgress(percent);
        holder.percent.setText(context.getString(R.string.goal_percent, percent));
        holder.open.setOnClickListener(view -> listener.onOpen(goal));
        holder.delete.setOnClickListener(view -> listener.onDelete(goal));
    }

    @Override
    public int getItemCount() {
        return goals.size();
    }

    static String statusLabel(Context context, String status) {
        if (GoalEntity.STATUS_IN_PROGRESS.equals(status)) {
            return context.getString(R.string.goal_status_in_progress);
        }
        if (GoalEntity.STATUS_COMPLETED.equals(status)) {
            return context.getString(R.string.goal_status_completed);
        }
        if (GoalEntity.STATUS_ON_HOLD.equals(status)) {
            return context.getString(R.string.goal_status_on_hold);
        }
        return context.getString(R.string.goal_status_not_started);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView meta;
        final ProgressBar progress;
        final TextView percent;
        final Button open;
        final Button delete;

        ViewHolder(View view) {
            super(view);
            title = view.findViewById(R.id.textGoalTitle);
            meta = view.findViewById(R.id.textGoalMeta);
            progress = view.findViewById(R.id.progressGoal);
            percent = view.findViewById(R.id.textGoalPercent);
            open = view.findViewById(R.id.buttonOpenGoal);
            delete = view.findViewById(R.id.buttonDeleteGoal);
        }
    }
}
