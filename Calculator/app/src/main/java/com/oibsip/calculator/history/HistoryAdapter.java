package com.oibsip.calculator.history;

import android.text.format.DateUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.oibsip.calculator.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders calculation history rows.
 */
public final class HistoryAdapter extends BaseAdapter {

    private final LayoutInflater inflater;
    private final List<HistoryEntry> entries = new ArrayList<>();

    public HistoryAdapter(LayoutInflater inflater) {
        this.inflater = inflater;
    }

    public void setEntries(List<HistoryEntry> newEntries) {
        entries.clear();
        if (newEntries != null) {
            entries.addAll(newEntries);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return entries.size();
    }

    @Override
    public HistoryEntry getItem(int position) {
        return entries.get(position);
    }

    @Override
    public long getItemId(int position) {
        return position;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View view = convertView;
        ViewHolder holder;
        if (view == null) {
            view = inflater.inflate(R.layout.item_history, parent, false);
            holder = new ViewHolder(view);
            view.setTag(holder);
        } else {
            holder = (ViewHolder) view.getTag();
        }

        HistoryEntry entry = getItem(position);
        holder.expression.setText(entry.getExpression());
        holder.result.setText(entry.getResult());
        holder.timestamp.setText(formatTimestamp(entry.getTimestamp()));
        return view;
    }

    private CharSequence formatTimestamp(long timestamp) {
        if (timestamp <= 0L) {
            return "";
        }
        return DateUtils.getRelativeTimeSpanString(
                timestamp,
                System.currentTimeMillis(),
                DateUtils.MINUTE_IN_MILLIS,
                DateUtils.FORMAT_ABBREV_RELATIVE);
    }

    private static final class ViewHolder {
        private final TextView expression;
        private final TextView result;
        private final TextView timestamp;

        private ViewHolder(View view) {
            expression = view.findViewById(R.id.historyExpression);
            result = view.findViewById(R.id.historyResult);
            timestamp = view.findViewById(R.id.historyTimestamp);
        }
    }
}
