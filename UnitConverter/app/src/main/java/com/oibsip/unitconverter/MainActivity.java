package com.oibsip.unitconverter;

import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;

import java.util.List;

public class MainActivity extends BaseActivity {

    private Spinner categorySpinner;
    private Spinner fromUnitSpinner;
    private Spinner toUnitSpinner;
    private TextInputEditText valueInput;
    private TextView resultText;
    private TextView errorText;

    private SettingsManager settingsManager;
    private HistoryManager historyManager;
    private boolean suppressCategoryListener = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        settingsManager = new SettingsManager(this);
        historyManager = new HistoryManager(this);
        // Standalone unit screen is retained for compatibility but is no longer
        // a primary navigation destination. Convert now opens MultiConvertActivity.
        ((TextView) findViewById(R.id.headerTitle)).setText(R.string.unit_tab);
        ((TextView) findViewById(R.id.headerSubtitle)).setText(R.string.subtitle);

        categorySpinner = findViewById(R.id.categorySpinner);
        fromUnitSpinner = findViewById(R.id.fromUnitSpinner);
        toUnitSpinner = findViewById(R.id.toUnitSpinner);
        valueInput = findViewById(R.id.valueInput);
        resultText = findViewById(R.id.resultText);
        errorText = findViewById(R.id.errorText);

        MaterialButton convertButton = findViewById(R.id.convertButton);
        MaterialButton clearButton = findViewById(R.id.clearButton);
        MaterialButton swapButton = findViewById(R.id.swapButton);
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        ImageButton quickSpaceButton = findViewById(R.id.quickSpaceButton);

        setupCategorySpinner();

        convertButton.setOnClickListener(v -> {
            performHaptic(v);
            performConversion();
        });
        clearButton.setOnClickListener(v -> {
            performHaptic(v);
            clearFields();
        });
        swapButton.setOnClickListener(v -> {
            performHaptic(v);
            swapUnits();
        });
        settingsButton.setOnClickListener(v -> {
            performHaptic(v);
            startActivity(new Intent(MainActivity.this, SettingsActivity.class));
        });
        quickSpaceButton.setOnClickListener(v -> {
            performHaptic(v);
            startActivity(new Intent(MainActivity.this, QuickSpaceActivity.class));
        });
    }

    private void setupCategorySpinner() {
        List<String> categories = Converter.getCategories();
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, R.layout.spinner_item, categories);
        adapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        categorySpinner.setAdapter(adapter);

        categorySpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (suppressCategoryListener) return;
                String category = categories.get(position);
                populateUnitSpinners(category, true);
                clearMessages();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        String defaultCategory = settingsManager.getDefaultCategory();
        int defaultIndex = categories.indexOf(defaultCategory);
        if (defaultIndex < 0) defaultIndex = 0;
        suppressCategoryListener = true;
        categorySpinner.setSelection(defaultIndex);
        suppressCategoryListener = false;
        if (!categories.isEmpty()) {
            populateUnitSpinners(categories.get(defaultIndex), false);
        }
    }

    private void populateUnitSpinners(String category, boolean resetSelection) {
        List<String> units = Converter.getUnits(category);
        ArrayAdapter<String> fromAdapter = new ArrayAdapter<>(this, R.layout.spinner_item, units);
        fromAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        ArrayAdapter<String> toAdapter = new ArrayAdapter<>(this, R.layout.spinner_item, units);
        toAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);

        fromUnitSpinner.setAdapter(fromAdapter);
        toUnitSpinner.setAdapter(toAdapter);

        if (units.size() > 1) {
            fromUnitSpinner.setSelection(0);
            toUnitSpinner.setSelection(1);
        } else if (!units.isEmpty()) {
            fromUnitSpinner.setSelection(0);
            toUnitSpinner.setSelection(0);
        }
    }

    private void performConversion() {
        clearMessages();
        String input = valueInput.getText() != null ? valueInput.getText().toString().trim() : "";
        if (input.isEmpty()) {
            showError("Please enter a value to convert.");
            return;
        }

        double value;
        try {
            value = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            showError("Please enter a valid numeric value.");
            return;
        }

        String category = (String) categorySpinner.getSelectedItem();
        String fromUnit = (String) fromUnitSpinner.getSelectedItem();
        String toUnit = (String) toUnitSpinner.getSelectedItem();

        if (category == null || fromUnit == null || toUnit == null) {
            showError("Please select a category and units.");
            return;
        }

        try {
            double result = Converter.convert(category, fromUnit, toUnit, value);
            int precision = settingsManager.getDecimalPrecision();
            String formatMode = settingsManager.getNumberFormat();
            String formattedInput = Converter.formatResult(value, precision, formatMode);
            String formattedResult = Converter.formatResult(result, precision, formatMode);
            String output = formattedInput + " " + fromUnit + " = " + formattedResult + " " + toUnit;
            resultText.setText(output);
            historyManager.addEntry(output);
        } catch (Converter.ConversionException e) {
            showError(e.getMessage());
        }
    }

    private void clearFields() {
        valueInput.setText("");
        resultText.setText(getString(R.string.result_placeholder));
        clearMessages();
        if (fromUnitSpinner.getAdapter() != null && fromUnitSpinner.getAdapter().getCount() > 0) {
            fromUnitSpinner.setSelection(0);
        }
        if (toUnitSpinner.getAdapter() != null && toUnitSpinner.getAdapter().getCount() > 1) {
            toUnitSpinner.setSelection(1);
        } else if (toUnitSpinner.getAdapter() != null && toUnitSpinner.getAdapter().getCount() > 0) {
            toUnitSpinner.setSelection(0);
        }
    }

    private void swapUnits() {
        clearMessages();
        int fromPos = fromUnitSpinner.getSelectedItemPosition();
        int toPos = toUnitSpinner.getSelectedItemPosition();
        if (fromPos >= 0 && toPos >= 0) {
            fromUnitSpinner.setSelection(toPos);
            toUnitSpinner.setSelection(fromPos);
        }
    }

    private void performHaptic(View view) {
        if (settingsManager != null && settingsManager.isHapticEnabled() && view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }

    private void showError(String message) {
        errorText.setText(message);
        errorText.setVisibility(View.VISIBLE);
    }

    private void clearMessages() {
        errorText.setText("");
        errorText.setVisibility(View.GONE);
    }
}
