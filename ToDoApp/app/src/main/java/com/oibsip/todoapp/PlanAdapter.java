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

public class PlanAdapter extends RecyclerView.Adapter<PlanAdapter.ViewHolder> {

    public interface Listener {
        void onOpen(PlanEntity plan);

        void onDelete(PlanEntity plan);
    }

    private final List<PlanEntity> plans = new ArrayList<>();
    private final Listener listener;

    public PlanAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<PlanEntity> items) {
        plans.clear();
        plans.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_plan, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        PlanEntity plan = plans.get(position);
        Context context = holder.itemView.getContext();
        holder.title.setText(plan.title);
        holder.meta.setText(plan.statusLabel == null ? "" : plan.statusLabel);
        holder.progress.setProgress(plan.percent);
        holder.percent.setText(context.getString(R.string.plan_percent, plan.percent));
        holder.open.setOnClickListener(view -> listener.onOpen(plan));
        holder.delete.setOnClickListener(view -> listener.onDelete(plan));
    }

    @Override
    public int getItemCount() {
        return plans.size();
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
            title = view.findViewById(R.id.textPlanTitle);
            meta = view.findViewById(R.id.textPlanMeta);
            progress = view.findViewById(R.id.progressPlan);
            percent = view.findViewById(R.id.textPlanPercent);
            open = view.findViewById(R.id.buttonOpenPlan);
            delete = view.findViewById(R.id.buttonDeletePlan);
        }
    }
}
