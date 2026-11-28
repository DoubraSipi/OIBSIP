package com.oibsip.todoapp;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class NoteAdapter extends RecyclerView.Adapter<NoteAdapter.ViewHolder> {

    public interface Listener {
        void onOpen(NoteEntity note);

        void onDelete(NoteEntity note);

        void onPin(NoteEntity note);
    }

    private final List<NoteEntity> notes = new ArrayList<>();
    private final Listener listener;

    public NoteAdapter(Listener listener) {
        this.listener = listener;
    }

    public void submit(List<NoteEntity> items) {
        notes.clear();
        notes.addAll(items);
        notifyDataSetChanged();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_note, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        NoteEntity note = notes.get(position);
        Context context = holder.itemView.getContext();
        holder.title.setText(note.title);
        holder.body.setText(note.body == null || note.body.isEmpty()
                ? "" : note.body);
        StringBuilder meta = new StringBuilder();
        if (note.pinned) {
            meta.append(context.getString(R.string.note_pin));
        }
        String association = associationLabel(context, note);
        if (!association.isEmpty()) {
            if (meta.length() > 0) {
                meta.append("  |  ");
            }
            meta.append(association);
        }
        if (note.category != null && !note.category.isEmpty()) {
            if (meta.length() > 0) {
                meta.append("  |  ");
            }
            meta.append(note.category);
        }
        if (note.tags != null && !note.tags.isEmpty()) {
            if (meta.length() > 0) {
                meta.append("  |  ");
            }
            meta.append(note.tags);
        }
        if (note.updatedAt > 0) {
            if (meta.length() > 0) {
                meta.append("  |  ");
            }
            meta.append(context.getString(R.string.note_updated,
                    android.text.format.DateFormat.getDateFormat(context)
                            .format(new Date(note.updatedAt))));
        }
        holder.meta.setText(meta.toString());
        holder.pin.setText(note.pinned ? R.string.note_unpin : R.string.note_pin);
        holder.open.setOnClickListener(view -> listener.onOpen(note));
        holder.delete.setOnClickListener(view -> listener.onDelete(note));
        holder.pin.setOnClickListener(view -> listener.onPin(note));
    }

    @Override
    public int getItemCount() {
        return notes.size();
    }

    static String associationLabel(Context context, NoteEntity note) {
        if (note.goalId != null) {
            return context.getString(R.string.note_linked_to,
                    context.getString(R.string.note_goal));
        }
        if (note.planId != null) {
            return context.getString(R.string.note_linked_to,
                    context.getString(R.string.note_plan));
        }
        if (note.taskId != null) {
            return context.getString(R.string.note_linked_to,
                    context.getString(R.string.note_task));
        }
        return context.getString(R.string.note_independent);
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final TextView title;
        final TextView body;
        final TextView meta;
        final Button pin;
        final Button open;
        final Button delete;

        ViewHolder(View view) {
            super(view);
            title = view.findViewById(R.id.textNoteTitle);
            body = view.findViewById(R.id.textNoteBody);
            meta = view.findViewById(R.id.textNoteMeta);
            pin = view.findViewById(R.id.buttonPinNote);
            open = view.findViewById(R.id.buttonOpenNote);
            delete = view.findViewById(R.id.buttonDeleteNote);
        }
    }
}
