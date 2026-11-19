package com.oibsip.unitconverter;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

/**
 * Multi-Convert: one input converted into up to eight independent targets.
 *
 * <p>Unit conversions reuse {@link Converter}; currency conversions reuse
 * {@link CurrencyRepository} (live, cached and manual rates). A single concise
 * history entry is written per Convert action.</p>
 */
public class MultiConvertActivity extends BaseActivity {

    private static final long AUTO_REFRESH_INTERVAL_MS = 12L * 60 * 60 * 1000;
    private static final String API_BASE = "USD";
    private static final int MAX_TARGETS = MultiTargetStore.MAX_TARGETS;

    private SettingsManager settingsManager;
    private HistoryManager historyManager;
    private CurrencyRepository repository;
    private MultiTargetStore targetStore;

    private boolean currencyMode;
    private String category;
    private String fromUnit;
    private String fromCode;
    private Double lastInputValue;
    private boolean inFlight;
    private boolean destroyed;

    private final List<String> targets = new ArrayList<>();
    private List<MultiConvertRepository.Result> lastResults = new ArrayList<>();

    private MaterialButtonToggleGroup modeGroup;
    private LinearLayout categoryLayout;
    private Spinner categorySpinner;
    private EditText valueInput;
    private MaterialButton fromButton;
    private MaterialButton addTargetButton;
    private LinearLayout targetsContainer;
    private TextView targetCountText;
    private TextView emptyTargetsText;
    private LinearLayout resultsContainer;
    private TextView emptyResultsText;
    private LinearLayout rateInfoLayout;
    private TextView rateSourceText;
    private TextView rateTimestampText;
    private TextView errorText;

    private interface Picker {
        void onPicked(String value);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_multi_convert);

        settingsManager = new SettingsManager(this);
        historyManager = new HistoryManager(this);
        repository = new CurrencyRepository(this);
        targetStore = new MultiTargetStore(this);

        NavigationHelper.setup(this, R.id.navConvert);

        category = settingsManager.getDefaultCategory();
        if (!Converter.getCategories().contains(category)) {
            category = Converter.LENGTH;
        }
        fromUnit = Converter.getUnits(category).get(0);
        fromCode = "USD";

        bindViews();
        setupHeader();
        setupCategorySpinner();
        setupActions();
        boolean autoConvert = restoreState(savedInstanceState);

        categorySpinner.setSelection(Converter.getCategories().indexOf(category));
        modeGroup.check(currencyMode ? R.id.modeCurrency : R.id.modeUnits);

        updateModeUi();
        loadTargets();
        renderTargets();
        clearResults();
        maybeRefreshRates();
        if (autoConvert) convert();
    }

    /**
     * Scan uses CLEAR_TOP | SINGLE_TOP, so a handoff usually arrives here on
     * the already-running converter instead of in onCreate(). Applying it in
     * both places is what makes the scanned value actually populate the UI.
     */
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        ConversionHandoff handoff = ConversionHandoff.fromIntent(intent);
        ConversionConfig config = handoff == null ? null : handoff.toConfig();
        if (config == null) config = NavigationHelper.configFrom(intent);
        if (config == null) {
            showError(getString(R.string.scan_handoff_error));
            return;
        }
        applyConfig(config);
        categorySpinner.setSelection(Converter.getCategories().indexOf(category));
        modeGroup.check(currencyMode ? R.id.modeCurrency : R.id.modeUnits);
        updateModeUi();
        loadTargets();
        renderTargets();
        clearResults();
        maybeRefreshRates();
        if (handoff != null) convert();
    }

    private void setupHeader() {
        ((TextView) findViewById(R.id.headerTitle)).setText(R.string.nav_convert);
        ((TextView) findViewById(R.id.headerSubtitle)).setText(R.string.multi_subtitle);
        ImageButton quickSpace = findViewById(R.id.quickSpaceButton);
        quickSpace.setOnClickListener(v -> {
            haptic(v);
            startActivity(new Intent(this, QuickSpaceActivity.class));
        });
        ImageButton settings = findViewById(R.id.settingsButton);
        settings.setOnClickListener(v -> {
            haptic(v);
            startActivity(new Intent(this, SettingsActivity.class));
        });
    }

    private void bindViews() {
        modeGroup = findViewById(R.id.modeGroup);
        categoryLayout = findViewById(R.id.categoryLayout);
        categorySpinner = findViewById(R.id.categorySpinner);
        valueInput = findViewById(R.id.valueInput);
        fromButton = findViewById(R.id.fromButton);
        addTargetButton = findViewById(R.id.addTargetButton);
        targetsContainer = findViewById(R.id.targetsContainer);
        targetCountText = findViewById(R.id.targetCountText);
        emptyTargetsText = findViewById(R.id.emptyTargetsText);
        resultsContainer = findViewById(R.id.resultsContainer);
        emptyResultsText = findViewById(R.id.emptyResultsText);
        rateInfoLayout = findViewById(R.id.rateInfoLayout);
        rateSourceText = findViewById(R.id.rateSourceText);
        rateTimestampText = findViewById(R.id.rateTimestampText);
        errorText = findViewById(R.id.errorText);
    }

    private void setupCategorySpinner() {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, Converter.getCategories());
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(adapter);
        categorySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String selected = Converter.getCategories().get(position);
                if (currencyMode || selected.equals(category)) return;
                saveTargets();
                category = selected;
                fromUnit = Converter.getUnits(category).get(0);
                loadTargets();
                updateModeUi();
                renderTargets();
                clearResults();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
    }

    private void setupActions() {
        modeGroup.addOnButtonCheckedListener((group, checkedId, isChecked) -> {
            if (!isChecked) return;
            boolean nextCurrency = checkedId == R.id.modeCurrency;
            if (nextCurrency == currencyMode) return;
            saveTargets();
            currencyMode = nextCurrency;
            loadTargets();
            updateModeUi();
            renderTargets();
            clearResults();
            if (currencyMode) maybeRefreshRates();
        });

        findViewById(R.id.fromButton).setOnClickListener(v -> {
            haptic(v);
            showFromPicker();
        });
        addTargetButton.setOnClickListener(v -> {
            haptic(v);
            showAddTargetPicker();
        });
        findViewById(R.id.convertButton).setOnClickListener(v -> {
            haptic(v);
            convert();
        });
        findViewById(R.id.scanButton).setOnClickListener(v -> {
            haptic(v);
            startActivity(new Intent(this, ScanActivity.class));
        });
        findViewById(R.id.saveWorkspaceButton).setOnClickListener(v -> {
            haptic(v);
            saveToQuickSpace();
        });
    }

    private void saveToQuickSpace() {
        String input = valueInput.getText() != null ? valueInput.getText().toString().trim() : "";
        double value;
        try {
            value = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            showError(getString(R.string.multi_invalid_value));
            return;
        }
        if (!Double.isFinite(value) || (currencyMode && value <= 0)) {
            showError(currencyMode
                    ? getString(R.string.multi_invalid_currency_amount)
                    : getString(R.string.multi_invalid_value));
            return;
        }
        final ConversionConfig config = buildConfig(value);
        if (config == null) {
            showError(getString(R.string.workspace_error));
            return;
        }

        View view = getLayoutInflater().inflate(R.layout.dialog_workspace_name, null);
        EditText nameInput = view.findViewById(R.id.workspaceNameInput);
        new AlertDialog.Builder(this)
                .setTitle(R.string.save_workspace)
                .setView(view)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String name = nameInput.getText() != null
                            ? nameInput.getText().toString().trim() : "";
                    WorkspaceRepository repository = new JsonWorkspaceRepository(this);
                    Workspace created = repository.create(name, config.toJson());
                    Toast.makeText(this, created == null
                                    ? R.string.workspace_error : R.string.workspace_saved,
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Restores saved state or an incoming config. Returns true only when a
     * typed Scan-to-Convert handoff was applied and needs an immediate convert.
     */
    private boolean restoreState(Bundle savedInstanceState) {
        ConversionConfig config = null;
        if (savedInstanceState != null) {
            String json = savedInstanceState.getString("config");
            if (json != null) {
                try {
                    config = ConversionConfig.fromJson(json);
                } catch (ConversionConfig.ValidationException ignored) {
                    config = null;
                }
            }
        }
        ConversionHandoff handoff = null;
        if (config == null) {
            handoff = ConversionHandoff.fromIntent(getIntent());
            if (handoff != null) config = handoff.toConfig();
        }
        if (config == null) {
            config = NavigationHelper.configFrom(getIntent());
        }
        if (config == null) return false;
        applyConfig(config);
        return handoff != null;
    }

    private void applyConfig(ConversionConfig config) {
        currencyMode = ConversionConfig.TYPE_CURRENCY.equals(config.getType());
        if (config.getNote() != null && Converter.getCategories().contains(config.getNote())) {
            category = config.getNote();
        }
        if (!currencyMode) {
            fromUnit = config.getSource() != null
                    && Converter.getUnits(category).contains(config.getSource())
                    ? config.getSource() : Converter.getUnits(category).get(0);
        } else if (config.getSource() != null && CurrencyData.find(config.getSource()) != null) {
            fromCode = config.getSource();
        }
        if (config.getValue() != null) {
            valueInput.setText(config.getValue());
        }
        if (!config.getTargets().isEmpty()) {
            targets.clear();
            for (String target : config.getTargets()) {
                boolean valid = currencyMode
                        ? CurrencyData.find(target) != null
                        : Converter.getUnits(category).contains(target);
                String source = currencyMode ? fromCode : fromUnit;
                if (valid && !target.equals(source) && targets.size() < MAX_TARGETS) {
                    targets.add(target);
                }
            }
            saveTargets();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        ConversionConfig config = buildConfig(lastInputValue);
        if (config != null) {
            outState.putString("config", config.toJson());
        }
    }

    private void updateModeUi() {
        categoryLayout.setVisibility(currencyMode ? View.GONE : View.VISIBLE);
        fromButton.setText(currencyMode ? currencyLabel(fromCode) : fromUnit);
        showError(null);
    }

    private void loadTargets() {
        List<String> stored = currencyMode
                ? targetStore.getCurrencyTargets(fromCode)
                : targetStore.getUnitTargets(category);
        if (stored.isEmpty()) {
            stored = currencyMode
                    ? MultiTargetStore.defaultCurrencyTargets(fromCode)
                    : MultiTargetStore.defaultUnitTargets(category, fromUnit);
        }
        String source = currencyMode ? fromCode : fromUnit;
        targets.clear();
        for (String target : stored) {
            if (!target.equals(source) && targets.size() < MAX_TARGETS) {
                targets.add(target);
            }
        }
    }

    private void saveTargets() {
        if (currencyMode) {
            targetStore.saveCurrencyTargets(fromCode, targets);
        } else {
            targetStore.saveUnitTargets(category, targets);
        }
    }

    private void renderTargets() {
        targetsContainer.removeAllViews();
        for (final String target : targets) {
            View row = getLayoutInflater().inflate(R.layout.item_multi_target, targetsContainer, false);
            TextView label = row.findViewById(R.id.targetLabel);
            label.setText(currencyMode ? currencyLabel(target) : target);
            ImageButton remove = row.findViewById(R.id.removeTargetButton);
            remove.setOnClickListener(v -> {
                targets.remove(target);
                saveTargets();
                renderTargets();
                clearResults();
            });
            targetsContainer.addView(row);
        }
        targetCountText.setText(getString(R.string.multi_target_count, targets.size()));
        emptyTargetsText.setVisibility(targets.isEmpty() ? View.VISIBLE : View.GONE);
        addTargetButton.setEnabled(targets.size() < MAX_TARGETS);
    }

    private void showFromPicker() {
        if (currencyMode) {
            showCurrencyPicker(currencyLabel(fromCode), false, value -> {
                saveTargets();
                fromCode = value;
                loadTargets();
                updateModeUi();
                renderTargets();
                clearResults();
                maybeRefreshRates();
            });
        } else {
            final List<String> units = Converter.getUnits(category);
            int current = units.indexOf(fromUnit);
            new AlertDialog.Builder(this)
                    .setTitle(R.string.from)
                    .setSingleChoiceItems(units.toArray(new String[0]), current,
                            (dialog, which) -> {
                                saveTargets();
                                fromUnit = units.get(which);
                                loadTargets();
                                updateModeUi();
                                renderTargets();
                                clearResults();
                                dialog.dismiss();
                            })
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        }
    }

    private void showAddTargetPicker() {
        if (targets.size() >= MAX_TARGETS) {
            showError(getString(R.string.multi_target_limit));
            return;
        }
        if (currencyMode) {
            final List<String> available = MultiTargetStore.availableCurrencyTargets(fromCode, targets);
            if (available.isEmpty()) {
                showError(getString(R.string.multi_target_limit));
                return;
            }
            showCurrencyPicker(getString(R.string.multi_add_target), true, value -> addTarget(value));
        } else {
            final List<String> available = MultiTargetStore.availableUnitTargets(category, fromUnit, targets);
            if (available.isEmpty()) {
                showError(getString(R.string.multi_target_limit));
                return;
            }
            new AlertDialog.Builder(this)
                    .setTitle(R.string.multi_add_target)
                    .setItems(available.toArray(new String[0]), (dialog, which) ->
                            addTarget(available.get(which)))
                    .setNegativeButton(R.string.cancel, null)
                    .show();
        }
    }

    private void addTarget(String value) {
        if (targets.size() >= MAX_TARGETS || targets.contains(value)) return;
        targets.add(value);
        saveTargets();
        renderTargets();
        clearResults();
    }

    /** Searchable currency picker built from the existing dialog_search layout. */
    private void showCurrencyPicker(String title, final boolean forAdding, final Picker picker) {
        View view = getLayoutInflater().inflate(R.layout.dialog_search, null);
        EditText search = view.findViewById(R.id.searchInput);
        ListView list = view.findViewById(R.id.searchList);
        search.setHint(R.string.search_currency_hint);

        final List<String> codes = new ArrayList<>();
        final ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_list_item_1, codes) {
            @Override
            public View getView(int position, View convertView, android.view.ViewGroup parent) {
                View item = super.getView(position, convertView, parent);
                String label = currencyLabel(codes.get(position));
                if (item instanceof TextView) {
                    ((TextView) item).setText(label);
                } else {
                    TextView text = item.findViewById(android.R.id.text1);
                    if (text != null) text.setText(label);
                }
                return item;
            }
        };

        final Runnable refresh = () -> {
            String query = search.getText() != null ? search.getText().toString() : "";
            codes.clear();
            if (forAdding) {
                for (String code : MultiTargetStore.availableCurrencyTargets(fromCode, targets)) {
                    Currency currency = CurrencyData.find(code);
                    if (currency != null && matches(query, code, currency.name)) codes.add(code);
                }
            } else {
                for (Currency currency : CurrencyData.search(query)) {
                    codes.add(currency.code);
                }
            }
            adapter.notifyDataSetChanged();
        };

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .create();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, item, position, id) -> {
            picker.onPicked(codes.get(position));
            dialog.dismiss();
        });
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { refresh.run(); }
            @Override public void afterTextChanged(android.text.Editable s) { }
        });
        refresh.run();
        dialog.show();
    }

    private static boolean matches(String query, String code, String name) {
        if (query == null || query.trim().isEmpty()) return true;
        String q = query.trim().toLowerCase(Locale.US);
        return code.toLowerCase(Locale.US).contains(q) || name.toLowerCase(Locale.US).contains(q);
    }

    private void convert() {
        String input = valueInput.getText() != null ? valueInput.getText().toString().trim() : "";
        double value;
        try {
            value = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            showError(getString(R.string.multi_invalid_value));
            return;
        }
        if (!Double.isFinite(value)
                || (currencyMode && value <= 0)) {
            showError(currencyMode
                    ? getString(R.string.multi_invalid_currency_amount)
                    : getString(R.string.multi_invalid_value));
            return;
        }
        if (targets.isEmpty()) {
            showError(getString(R.string.multi_no_targets_error));
            return;
        }

        int precision = settingsManager.getDecimalPrecision();
        String format = settingsManager.getNumberFormat();
        lastInputValue = value;

        if (currencyMode) {
            boolean anyRate = false;
            for (String target : targets) {
                if (quoteFor(fromCode, target) != null) {
                    anyRate = true;
                    break;
                }
            }
            if (!anyRate) {
                showError(getString(R.string.multi_no_rates));
                return;
            }
            lastResults = MultiConvertRepository.convertCurrency(this::quoteFor, fromCode,
                    value, targets, precision, format, System.currentTimeMillis());
        } else {
            lastResults = MultiConvertRepository.convertUnits(category, fromUnit, value,
                    targets, precision, format);
        }
        renderResults();
        if (currencyMode) updateRateInfo(lastResults);
        addHistory(value);
    }

    private MultiConvertRepository.Quote quoteFor(String from, String to) {
        CurrencyRepository.RateQuote quote = repository.getQuote(from, to);
        if (quote == null) return null;
        return new MultiConvertRepository.Quote(quote.rate, quote.source, quote.timestampMillis);
    }

    private void renderResults() {
        resultsContainer.removeAllViews();
        for (MultiConvertRepository.Result result : lastResults) {
            View row = getLayoutInflater().inflate(R.layout.item_multi_result, resultsContainer, false);
            TextView valueText = row.findViewById(R.id.resultValueText);
            TextView unitText = row.findViewById(R.id.resultUnitText);
            TextView statusText = row.findViewById(R.id.resultStatusText);
            ImageButton copyButton = row.findViewById(R.id.copyResultButton);

            valueText.setText(result.display);
            unitText.setText(currencyMode ? currencyLabel(result.target) : result.target);
            if (result.status == MultiConvertRepository.Status.STALE) {
                statusText.setText(R.string.multi_status_stale);
                statusText.setTextColor(ContextCompat.getColor(this, R.color.rate_cached));
                statusText.setVisibility(View.VISIBLE);
            } else if (result.status == MultiConvertRepository.Status.UNAVAILABLE) {
                statusText.setText(R.string.multi_status_unavailable);
                statusText.setTextColor(ContextCompat.getColor(this, R.color.error));
                statusText.setVisibility(View.VISIBLE);
            } else {
                statusText.setVisibility(View.GONE);
            }
            copyButton.setOnClickListener(v -> copyToClipboard(result.copyText));
            resultsContainer.addView(row);
        }
        emptyResultsText.setVisibility(lastResults.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void updateRateInfo(List<MultiConvertRepository.Result> results) {
        Set<String> sources = new LinkedHashSet<>();
        long timestamp = 0L;
        for (MultiConvertRepository.Result result : results) {
            if (result.available && result.source != null) {
                sources.add(result.source);
                if (timestamp == 0L) timestamp = result.timestampMillis;
            }
        }
        if (sources.isEmpty()) {
            rateInfoLayout.setVisibility(View.GONE);
            return;
        }
        rateInfoLayout.setVisibility(View.VISIBLE);
        String label = sources.size() == 1
                ? sourceLabel(sources.iterator().next())
                : getString(R.string.multi_rate_mixed);
        int color = sources.size() == 1
                ? sourceColor(sources.iterator().next())
                : R.color.rate_cached;
        rateSourceText.setText(getString(R.string.multi_source_label, label));
        rateSourceText.setTextColor(ContextCompat.getColor(this, color));
        if (timestamp > 0) {
            rateTimestampText.setText(getString(R.string.updated) + " " + formatTimestamp(timestamp));
        } else {
            rateTimestampText.setText(R.string.currency_timestamp_unknown);
        }
    }

    private void copyToClipboard(String text) {
        ClipboardManager manager = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        if (manager == null) return;
        manager.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), text));
        Toast.makeText(this, R.string.multi_copied, Toast.LENGTH_SHORT).show();
    }

    private void clearResults() {
        lastResults = new ArrayList<>();
        lastInputValue = null;
        resultsContainer.removeAllViews();
        emptyResultsText.setVisibility(View.VISIBLE);
        rateInfoLayout.setVisibility(View.GONE);
        showError(null);
    }

    private void addHistory(double value) {
        int precision = settingsManager.getDecimalPrecision();
        String format = settingsManager.getNumberFormat();
        String input = Converter.formatResult(value, 6, SettingsManager.FORMAT_AUTOMATIC);
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < lastResults.size() && i < 4; i++) {
            MultiConvertRepository.Result result = lastResults.get(i);
            if (i > 0) summary.append(", ");
            summary.append(result.available ? result.display : "—").append(' ').append(result.target);
        }
        if (lastResults.size() > 4) {
            summary.append(" +").append(lastResults.size() - 4).append(" more");
        }

        if (currencyMode) {
            Set<String> sources = new LinkedHashSet<>();
            for (MultiConvertRepository.Result result : lastResults) {
                if (result.source != null) sources.add(result.source);
            }
            String source = sources.size() == 1
                    ? sourceLabel(sources.iterator().next())
                    : getString(R.string.multi_rate_mixed);
            historyManager.addEntry(getString(R.string.multi_history_currency,
                    input, fromCode, summary.toString(), source));
        } else {
            historyManager.addEntry(getString(R.string.multi_history_units,
                    category, input, fromUnit, summary.toString()));
        }
        // Keep the shared config in sync for QuickSpace / Scan handoff.
        ConversionConfig config = buildConfig(value);
        if (config != null) {
            getIntent().putExtra(ConversionConfig.EXTRA_CONFIG_JSON, config.toJson());
        }
    }

    private ConversionConfig buildConfig(Double value) {
        if (value == null || targets.isEmpty()) return null;
        ConversionConfig.Builder builder = ConversionConfig.builder(currencyMode
                ? ConversionConfig.TYPE_CURRENCY : ConversionConfig.TYPE_UNIT)
                .value(Converter.formatResult(value, 6, SettingsManager.FORMAT_AUTOMATIC))
                .source(currencyMode ? fromCode : fromUnit)
                .targets(targets)
                .precision(settingsManager.getDecimalPrecision())
                .numberFormat(settingsManager.getNumberFormat());
        if (!currencyMode) builder.note(category);
        try {
            return builder.build();
        } catch (ConversionConfig.ValidationException e) {
            return null;
        }
    }

    private void maybeRefreshRates() {
        if (!currencyMode || inFlight) return;
        CurrencyRepository.RateSnapshot cached = repository.loadCachedSnapshot();
        if (cached != null
                && System.currentTimeMillis() - cached.timestampMillis <= AUTO_REFRESH_INTERVAL_MS) {
            return;
        }
        inFlight = true;
        repository.fetchLive(API_BASE, new CurrencyRepository.RateCallback() {
            @Override
            public void onSuccess(CurrencyRepository.RateSnapshot snapshot) {
                if (destroyed || isFinishing()) return;
                inFlight = false;
                if (lastInputValue != null) {
                    int precision = settingsManager.getDecimalPrecision();
                    lastResults = MultiConvertRepository.convertCurrency(MultiConvertActivity.this::quoteFor,
                            fromCode, lastInputValue, targets, precision,
                            settingsManager.getNumberFormat(), System.currentTimeMillis());
                    renderResults();
                    updateRateInfo(lastResults);
                }
            }

            @Override
            public void onError(String message, CurrencyRepository.RateSnapshot cachedSnapshot) {
                if (destroyed || isFinishing()) return;
                inFlight = false;
                if (!hasAnyQuote()) {
                    showError(getString(R.string.rates_update_failed, message));
                }
            }

            @Override
            public void onFinished() {
            }
        });
    }

    private boolean hasAnyQuote() {
        for (String target : targets) {
            if (quoteFor(fromCode, target) != null) return true;
        }
        return false;
    }

    private String sourceLabel(String source) {
        if (CurrencyRepository.SOURCE_LIVE.equals(source)) return getString(R.string.rate_live);
        if (CurrencyRepository.SOURCE_MANUAL.equals(source)) return getString(R.string.rate_manual);
        if (CurrencyRepository.SOURCE_CACHED.equals(source)) return getString(R.string.rate_cached);
        return source;
    }

    private int sourceColor(String source) {
        if (CurrencyRepository.SOURCE_LIVE.equals(source)) return R.color.rate_live;
        if (CurrencyRepository.SOURCE_MANUAL.equals(source)) return R.color.rate_manual;
        return R.color.rate_cached;
    }

    private String currencyLabel(String code) {
        Currency currency = CurrencyData.find(code);
        return currency == null ? code : code + " — " + currency.name;
    }

    private String formatTimestamp(long timestampMillis) {
        SimpleDateFormat format = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(timestampMillis)) + " UTC";
    }

    private void showError(String message) {
        if (message == null || message.isEmpty()) {
            errorText.setVisibility(View.GONE);
        } else {
            errorText.setText(message);
            errorText.setVisibility(View.VISIBLE);
        }
    }

    private void haptic(View view) {
        if (settingsManager.isHapticEnabled()) {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        repository.shutdown();
        super.onDestroy();
    }
}
