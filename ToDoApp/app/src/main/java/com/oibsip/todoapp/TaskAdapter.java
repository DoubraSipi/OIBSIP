package com.oibsip.todoapp;

import android.text.format.DateFormat;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class TaskAdapter extends RecyclerView.Adapter<TaskAdapter.ViewHolder> {

    public interface Listener {
        void onToggle(TaskEntity task, boolean completed);

        void onEdit(TaskEntity task);

        void onDelete(TaskEntity task);
    }

    private final List<TaskEntity> tasks = new ArrayList<>();
    private final Listener listener;

    public TaskAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<TaskEntity> items) {
        tasks.clear();
        tasks.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_task, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        TaskEntity task = tasks.get(position);
        holder.title.setText(task.title);

        StringBuilder meta = new StringBuilder();
        if (task.category != null && !task.category.isEmpty()) {
            meta.append(task.category);
            meta.append("  |  ");
        }
        meta.append(statusLabel(holder.itemView, task));
        meta.append("  |  ");
        meta.append(priorityLabel(holder.itemView, task.priority));
        if (task.dueDate > 0) {
            meta.append("  |  ");
            meta.append(DateFormat.getDateFormat(holder.itemView.getContext()).format(new Date(task.dueDate)));
        }
        if (task.reminderAt > 0) {
            meta.append("  |  ");
            meta.append(holder.itemView.getContext().getString(R.string.reminder_meta,
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,
                            java.text.DateFormat.SHORT)
                            .format(new Date(task.reminderAt))));
        }

        holder.meta.setText(meta.toString());
        holder.completed.setOnCheckedChangeListener(null);
        holder.completed.setChecked(TaskRules.isCompleted(task));
        holder.completed.setOnClickListener(view -> {
            boolean next = !TaskRules.isCompleted(task);
            holder.completed.setChecked(next);
            listener.onToggle(task, next);
        });
        holder.edit.setOnClickListener(view -> listener.onEdit(task));
        holder.delete.setOnClickListener(view -> listener.onDelete(task));
    }

    @Override
    public int getItemCount() {
        return tasks.size();
    }

    private String priorityLabel(View view, int priority) {
        switch (TaskRules.clampPriority(priority)) {
            case TaskRules.PRIORITY_URGENT:
                return view.getContext().getString(R.string.priority_urgent);
            case TaskRules.PRIORITY_HIGH:
                return view.getContext().getString(R.string.priority_high);
            case TaskRules.PRIORITY_MEDIUM:
                return view.getContext().getString(R.string.priority_medium);
            default:
                return view.getContext().getString(R.string.priority_low);
        }
    }

    private String statusLabel(View view, TaskEntity task) {
        int label;
        switch (TaskRules.isCompleted(task) ? 2 : TaskRules.statusIndex(task.status)) {
            case 1:
                label = R.string.task_status_in_progress;
                break;
            case 2:
                label = R.string.task_status_completed;
                break;
            default:
                label = R.string.task_status_pending;
                break;
        }
        return view.getContext().getString(label);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final CheckBox completed;
        final TextView title;
        final TextView meta;
        final Button edit;
        final Button delete;

        ViewHolder(View view) {
            super(view);
            completed = view.findViewById(R.id.checkTaskCompleted);
            title = view.findViewById(R.id.textTaskTitle);
            meta = view.findViewById(R.id.textTaskMeta);
            edit = view.findViewById(R.id.buttonEditTask);
            delete = view.findViewById(R.id.buttonDeleteTask);
        }
    }
}
