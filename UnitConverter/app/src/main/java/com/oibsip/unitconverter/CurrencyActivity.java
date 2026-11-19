package com.oibsip.unitconverter;

import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

public class CurrencyActivity extends BaseActivity {

    private static final String API_BASE = "USD";
    private static final long AUTO_REFRESH_INTERVAL_MS = 12L * 60L * 60L * 1000L;

    private SettingsManager settingsManager;
    private HistoryManager historyManager;
    private CurrencyRepository repository;

    private TextInputEditText amountInput;
    private MaterialButton fromCurrencyButton;
    private MaterialButton toCurrencyButton;
    private TextView currencyResultText;
    private TextView currencyErrorText;
    private TextView rateValueText;
    private TextView rateSourceText;
    private TextView rateTimestampText;
    private TextView rateBaseText;
    private MaterialButton updateRatesButton;
    private ProgressBar ratesProgress;
    private TextView ratesLoadingText;
    private LinearLayout favouritesContainer;
    private TextView noFavouriteCurrenciesText;

    private String fromCode = "USD";
    private String toCode = "EUR";
    private boolean inFlight;
    private boolean destroyed;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_currency);

        settingsManager = new SettingsManager(this);
        historyManager = new HistoryManager(this);
        repository = new CurrencyRepository(this);

        // Standalone currency screen is retained for compatibility but is no longer
        // a primary navigation destination. Currency is a mode inside Convert.
        ((TextView) findViewById(R.id.headerTitle)).setText(R.string.currency_title);
        ((TextView) findViewById(R.id.headerSubtitle)).setText(R.string.currency_subtitle);
        bindViews();
        setupActions();
        updateCurrencyButtons();
        updateRateInfo();
        renderFavourites();

        CurrencyRepository.RateSnapshot cached = repository.loadCachedSnapshot();
        boolean needsRefresh = cached == null
                || (System.currentTimeMillis() - cached.timestampMillis) > AUTO_REFRESH_INTERVAL_MS;
        if (needsRefresh) {
            fetchRates(false);
        }
    }

    private void bindViews() {
        amountInput = findViewById(R.id.amountInput);
        fromCurrencyButton = findViewById(R.id.fromCurrencyButton);
        toCurrencyButton = findViewById(R.id.toCurrencyButton);
        currencyResultText = findViewById(R.id.currencyResultText);
        currencyErrorText = findViewById(R.id.currencyErrorText);
        rateValueText = findViewById(R.id.rateValueText);
        rateSourceText = findViewById(R.id.rateSourceText);
        rateTimestampText = findViewById(R.id.rateTimestampText);
        rateBaseText = findViewById(R.id.rateBaseText);
        updateRatesButton = findViewById(R.id.updateRatesButton);
        ratesProgress = findViewById(R.id.ratesProgress);
        ratesLoadingText = findViewById(R.id.ratesLoadingText);
        favouritesContainer = findViewById(R.id.favouritesContainer);
        noFavouriteCurrenciesText = findViewById(R.id.noFavouriteCurrenciesText);
    }

    private void setupActions() {
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        settingsButton.setOnClickListener(v -> {
            performHaptic(v);
            startActivity(new Intent(this, SettingsActivity.class));
        });
        ImageButton quickSpaceButton = findViewById(R.id.quickSpaceButton);
        quickSpaceButton.setOnClickListener(v -> {
            performHaptic(v);
            startActivity(new Intent(this, QuickSpaceActivity.class));
        });

        fromCurrencyButton.setOnClickListener(v -> {
            performHaptic(v);
            showCurrencyPicker(getString(R.string.currency_selection), currency -> {
                fromCode = currency.code;
                updateCurrencyButtons();
                updateRateInfo();
                convertCurrency(false);
                renderFavourites();
            });
        });

        toCurrencyButton.setOnClickListener(v -> {
            performHaptic(v);
            showCurrencyPicker(getString(R.string.currency_selection), currency -> {
                toCode = currency.code;
                updateCurrencyButtons();
                updateRateInfo();
                convertCurrency(false);
                renderFavourites();
            });
        });

        MaterialButton swap = findViewById(R.id.swapCurrenciesButton);
        swap.setOnClickListener(v -> {
            performHaptic(v);
            String temp = fromCode;
            fromCode = toCode;
            toCode = temp;
            updateCurrencyButtons();
            updateRateInfo();
            convertCurrency(false);
            renderFavourites();
        });

        MaterialButton convert = findViewById(R.id.convertCurrencyButton);
        convert.setOnClickListener(v -> {
            performHaptic(v);
            convertCurrency(true);
        });

        updateRatesButton.setOnClickListener(v -> {
            performHaptic(v);
            fetchRates(true);
        });

        MaterialButton manual = findViewById(R.id.manualRateButton);
        manual.setOnClickListener(v -> {
            performHaptic(v);
            showManualRateDialog();
        });

        MaterialButton addFavourite = findViewById(R.id.addFavouriteCurrencyButton);
        addFavourite.setOnClickListener(v -> {
            performHaptic(v);
            showCurrencyPicker(getString(R.string.add_favourite_currency), currency -> {
                repository.addFavouriteCurrency(currency.code);
                renderFavourites();
            });
        });

        amountInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                convertCurrency(false);
            }
        });
    }

    private void updateCurrencyButtons() {
        Currency from = CurrencyData.find(fromCode);
        Currency to = CurrencyData.find(toCode);
        fromCurrencyButton.setText(from != null ? from.label() : fromCode);
        toCurrencyButton.setText(to != null ? to.label() : toCode);
    }

    private void convertCurrency(boolean addToHistory) {
        if (currencyErrorText == null) return;
        String input = amountInput.getText() != null ? amountInput.getText().toString().trim() : "";
        if (input.isEmpty()) {
            currencyResultText.setText(R.string.currency_result_placeholder);
            hideError();
            updateRateInfo();
            return;
        }

        double amount;
        try {
            amount = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            currencyResultText.setText(R.string.currency_result_placeholder);
            showError(getString(R.string.invalid_amount));
            return;
        }
        if (!Double.isFinite(amount) || amount <= 0) {
            currencyResultText.setText(R.string.currency_result_placeholder);
            showError(getString(R.string.invalid_amount));
            return;
        }

        CurrencyRepository.RateQuote quote = repository.getQuote(fromCode, toCode);
        updateRateInfo(quote);
        if (quote == null) {
            currencyResultText.setText(R.string.currency_result_placeholder);
            showError(getString(R.string.no_rates_available));
            return;
        }

        double converted = amount * quote.rate;
        int precision = settingsManager.getDecimalPrecision();
        String mode = settingsManager.getNumberFormat();
        String output = Converter.formatResult(amount, precision, mode) + " " + fromCode
                + " = " + Converter.formatResult(converted, precision, mode) + " " + toCode;
        currencyResultText.setText(output);
        hideError();

        if (addToHistory) {
            historyManager.addEntry(getString(R.string.currency_history_prefix) + ": " + output
                    + " (rate " + formatRate(quote.rate) + ", " + quote.source + ")");
        }
    }

    private void updateRateInfo() {
        updateRateInfo(repository.getQuote(fromCode, toCode));
    }

    private void updateRateInfo(CurrencyRepository.RateQuote quote) {
        if (quote == null) {
            rateValueText.setText(R.string.rate_placeholder);
            rateSourceText.setVisibility(View.GONE);
            rateTimestampText.setText("");
            rateBaseText.setText("");
            return;
        }

        rateValueText.setText("1 " + fromCode + " = " + formatRate(quote.rate) + " " + toCode);
        rateSourceText.setVisibility(View.VISIBLE);
        rateSourceText.setText("● " + sourceLabel(quote.source));
        rateSourceText.setTextColor(ContextCompat.getColor(this, sourceColor(quote.source)));

        if (quote.timestampMillis > 0) {
            rateTimestampText.setText(getString(R.string.updated) + " "
                    + formatTimestamp(quote.timestampMillis));
        } else {
            rateTimestampText.setText(R.string.currency_timestamp_unknown);
        }
        rateBaseText.setText(getString(R.string.rate_base_line, quote.baseCurrency));
    }

    private String sourceLabel(String source) {
        if (CurrencyRepository.SOURCE_LIVE.equals(source)) return getString(R.string.rate_live);
        if (CurrencyRepository.SOURCE_MANUAL.equals(source)) return getString(R.string.rate_manual);
        return getString(R.string.rate_cached);
    }

    private int sourceColor(String source) {
        if (CurrencyRepository.SOURCE_LIVE.equals(source)) return R.color.rate_live;
        if (CurrencyRepository.SOURCE_MANUAL.equals(source)) return R.color.rate_manual;
        return R.color.rate_cached;
    }

    private String formatRate(double rate) {
        return Converter.formatResult(rate, 8, SettingsManager.FORMAT_AUTOMATIC);
    }

    private String formatTimestamp(long timestampMillis) {
        SimpleDateFormat format = new SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault());
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(new Date(timestampMillis)) + " UTC";
    }

    private void fetchRates(final boolean userInitiated) {
        if (inFlight) return;
        inFlight = true;
        ratesProgress.setVisibility(View.VISIBLE);
        ratesLoadingText.setVisibility(View.VISIBLE);
        updateRatesButton.setEnabled(false);

        repository.fetchLive(API_BASE, new CurrencyRepository.RateCallback() {
            @Override
            public void onSuccess(CurrencyRepository.RateSnapshot snapshot) {
                if (destroyed || isFinishing()) return;
                updateRateInfo();
                convertCurrency(false);
                renderFavourites();
                if (userInitiated) {
                    Toast.makeText(CurrencyActivity.this, R.string.rates_updated, Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onError(String message, CurrencyRepository.RateSnapshot cachedSnapshot) {
                if (destroyed || isFinishing()) return;
                boolean hasManual = repository.hasManualRate(fromCode, toCode);
                updateRateInfo();
                convertCurrency(false);
                if (hasManual) {
                    if (userInitiated) {
                        Toast.makeText(CurrencyActivity.this,
                                getString(R.string.rates_update_failed, message) + " "
                                        + getString(R.string.using_manual_rate),
                                Toast.LENGTH_LONG).show();
                    }
                } else if (cachedSnapshot != null) {
                    showError(getString(R.string.rates_update_failed, message) + " "
                            + getString(R.string.using_cached_rates));
                } else {
                    showError(getString(R.string.rates_update_failed, message) + " "
                            + getString(R.string.no_cached_rates));
                }
            }

            @Override
            public void onFinished() {
                if (destroyed || isFinishing()) return;
                inFlight = false;
                ratesProgress.setVisibility(View.GONE);
                ratesLoadingText.setVisibility(View.GONE);
                updateRatesButton.setEnabled(true);
            }
        });
    }

    private void renderFavourites() {
        if (favouritesContainer == null) return;
        favouritesContainer.removeAllViews();
        List<String> codes = repository.getFavouriteCurrencyCodes();
        noFavouriteCurrenciesText.setVisibility(codes.isEmpty() ? View.VISIBLE : View.GONE);

        for (final String code : codes) {
            Currency currency = CurrencyData.find(code);
            if (currency == null) continue;

            View row = getLayoutInflater().inflate(R.layout.item_favourite_currency, favouritesContainer, false);
            TextView codeText = row.findViewById(R.id.favouriteCurrencyCode);
            TextView nameText = row.findViewById(R.id.favouriteCurrencyName);
            TextView rateText = row.findViewById(R.id.favouriteCurrencyRate);
            ImageButton remove = row.findViewById(R.id.removeFavouriteCurrencyButton);

            codeText.setText(currency.code);
            nameText.setText(currency.name);
            CurrencyRepository.RateQuote quote = repository.getQuote(fromCode, currency.code);
            if (quote == null) {
                rateText.setText(R.string.rate_unavailable);
                rateText.setTextColor(ContextCompat.getColor(this, R.color.text_secondary));
            } else {
                rateText.setText("1 " + fromCode + " = " + formatRate(quote.rate) + " " + currency.code
                        + " · " + sourceLabel(quote.source));
                rateText.setTextColor(ContextCompat.getColor(this, sourceColor(quote.source)));
            }

            row.setOnClickListener(v -> {
                performHaptic(v);
                toCode = currency.code;
                updateCurrencyButtons();
                updateRateInfo();
                convertCurrency(false);
                renderFavourites();
            });
            remove.setOnClickListener(v -> {
                performHaptic(v);
                repository.removeFavouriteCurrency(currency.code);
                renderFavourites();
            });
            favouritesContainer.addView(row);
        }
    }

    private void showManualRateDialog() {
        View view = getLayoutInflater().inflate(R.layout.dialog_manual_rate, null);
        TextInputLayout inputLayout = view.findViewById(R.id.manualRateInputLayout);
        final EditText input = view.findViewById(R.id.manualRateInput);
        inputLayout.setHint(getString(R.string.manual_rate_hint, fromCode, toCode));
        Double existing = repository.getManualRateValue(fromCode, toCode);
        if (existing != null) {
            input.setText(formatRate(existing));
            input.setSelection(input.getText().length());
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(getString(R.string.manual_rate_title, fromCode, toCode))
                .setView(view)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String value = input.getText() != null ? input.getText().toString().trim() : "";
                    try {
                        double rate = Double.parseDouble(value);
                        if (!Double.isFinite(rate) || rate <= 0) throw new NumberFormatException();
                        repository.saveManualRate(fromCode, toCode, rate);
                        updateRateInfo();
                        convertCurrency(false);
                        renderFavourites();
                        Toast.makeText(this, R.string.manual_rate_saved, Toast.LENGTH_SHORT).show();
                    } catch (NumberFormatException e) {
                        Toast.makeText(this, R.string.invalid_rate, Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.cancel, null);

        if (repository.hasManualRate(fromCode, toCode)) {
            builder.setNeutralButton(R.string.clear_manual_rate, (dialog, which) -> {
                repository.clearManualRate(fromCode, toCode);
                updateRateInfo();
                convertCurrency(false);
                renderFavourites();
                Toast.makeText(this, R.string.manual_rate_cleared, Toast.LENGTH_SHORT).show();
            });
        }
        builder.show();
    }

    private void showError(String message) {
        currencyErrorText.setText(message);
        currencyErrorText.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        currencyErrorText.setText("");
        currencyErrorText.setVisibility(View.GONE);
    }

    private void showCurrencyPicker(String title, final CurrencySelectionCallback callback) {
        View view = getLayoutInflater().inflate(R.layout.dialog_search, null);
        TextInputLayout inputLayout = view.findViewById(R.id.searchInputLayout);
        inputLayout.setHint(R.string.search_currencies);
        EditText search = view.findViewById(R.id.searchInput);
        final ListView list = view.findViewById(R.id.searchList);

        final List<Currency> current = new ArrayList<>(CurrencyData.getCurrencies());
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item, currencyLabels(current));
        list.setAdapter(adapter);

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(title)
                .setView(view)
                .setNegativeButton(R.string.cancel, null)
                .create();

        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                current.clear();
                current.addAll(CurrencyData.search(s.toString()));
                adapter.clear();
                adapter.addAll(currencyLabels(current));
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        list.setOnItemClickListener((parent, row, position, id) -> {
            if (position >= 0 && position < current.size()) {
                callback.onCurrencySelected(current.get(position));
                dialog.dismiss();
            }
        });
        dialog.show();
    }

    private List<String> currencyLabels(List<Currency> currencies) {
        List<String> labels = new ArrayList<>();
        for (Currency currency : currencies) labels.add(currency.label());
        return labels;
    }

    private interface CurrencySelectionCallback {
        void onCurrencySelected(Currency currency);
    }

    private void performHaptic(View view) {
        if (settingsManager != null && settingsManager.isHapticEnabled() && view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        if (repository != null) repository.shutdown();
        super.onDestroy();
    }
}
