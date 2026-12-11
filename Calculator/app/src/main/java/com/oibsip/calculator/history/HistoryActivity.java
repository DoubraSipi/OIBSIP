package com.oibsip.calculator.history;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ListView;
import android.widget.TextView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.oibsip.calculator.BaseActivity;
import com.oibsip.calculator.R;

import java.util.List;

/**
 * Displays stored calculations and lets the user reuse a result.
 */
public class HistoryActivity extends BaseActivity {

    public static final String EXTRA_SELECTED_RESULT =
            "com.oibsip.calculator.extra.SELECTED_RESULT";

    private HistoryRepository repository;
    private HistoryAdapter adapter;
    private ListView historyList;
    private View emptyState;
    private View clearButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        applySystemInsets(R.id.historyRoot);

        repository = new SharedPreferencesHistoryRepository(this);
        adapter = new HistoryAdapter(getLayoutInflater());

        historyList = findViewById(R.id.historyList);
        emptyState = findViewById(R.id.emptyState);
        clearButton = findViewById(R.id.buttonClearHistory);
        historyList.setAdapter(adapter);

        historyList.setOnItemClickListener((parent, view, position, id) ->
                returnResult(adapter.getItem(position)));
        findViewById(R.id.buttonHistoryBack).setOnClickListener(view -> finish());
        clearButton.setOnClickListener(view -> confirmClearHistory());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshHistory();
    }

    private void refreshHistory() {
        List<HistoryEntry> entries = repository.getAll();
        adapter.setEntries(entries);

        boolean empty = entries.isEmpty();
        historyList.setVisibility(empty ? View.GONE : View.VISIBLE);
        emptyState.setVisibility(empty ? View.VISIBLE : View.GONE);
        clearButton.setEnabled(!empty);
        clearButton.setAlpha(empty ? 0.4f : 1f);
    }

    private void returnResult(HistoryEntry entry) {
        Intent result = new Intent();
        result.putExtra(EXTRA_SELECTED_RESULT, entry.getResult());
        setResult(RESULT_OK, result);
        finish();
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.clear_history)
                .setMessage(R.string.clear_history_confirmation)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.clear, (dialog, which) -> {
                    repository.clear();
                    refreshHistory();
                })
                .show();
    }
}
