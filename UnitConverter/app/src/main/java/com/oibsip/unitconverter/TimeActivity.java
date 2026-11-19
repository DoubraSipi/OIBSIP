package com.oibsip.unitconverter;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.button.MaterialButtonToggleGroup;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

public class TimeActivity extends BaseActivity {

    private SettingsManager settingsManager;
    private CityManager cityManager;

    private LinearLayout durationSection;
    private LinearLayout timeZoneSection;

    private TextInputEditText durationInput;
    private Spinner durationFromSpinner;
    private Spinner durationToSpinner;
    private TextView durationResultText;
    private TextView durationErrorText;

    private TextInputEditText firstHoursInput;
    private TextInputEditText firstMinutesInput;
    private TextInputEditText firstSecondsInput;
    private TextInputEditText secondHoursInput;
    private TextInputEditText secondMinutesInput;
    private TextInputEditText secondSecondsInput;
    private MaterialButtonToggleGroup calculatorOperatorGroup;
    private TextView calculatorResultText;
    private TextView calculatorErrorText;

    private TimeZoneCatalog.ZoneOption sourceZone;
    private TimeZoneCatalog.ZoneOption destinationZone;
    private LocalDate selectedDate;
    private LocalTime selectedTime;
    private boolean shiftForwardForGap = true;
    private int overlapOffsetIndex = 0;

    private MaterialButton sourceCityButton;
    private MaterialButton destinationCityButton;
    private TextInputEditText dateInput;
    private TextInputEditText timeInput;
    private MaterialButton dateButton;
    private MaterialButton timeButton;
    private TextView timeZoneResultText;
    private TextView destinationZoneText;
    private TextView offsetInfoText;
    private TextView sourceInfoText;
    private TextView dayDifferenceText;
    private TextView timeZoneErrorText;
    private TextView timeZoneResolutionText;
    private LinearLayout favouritesContainer;
    private TextView noFavouriteCitiesText;
    private AlertDialog resolutionDialog;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            renderFavourites();
            clockHandler.postDelayed(this, 30000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_time);

        settingsManager = new SettingsManager(this);
        cityManager = new CityManager(this);

        NavigationHelper.setup(this, R.id.navTime);

        durationSection = findViewById(R.id.durationSection);
        timeZoneSection = findViewById(R.id.timeZoneSection);

        setupHeader();
        setupTabs();
        setupDurationConverter();
        setupDurationCalculator();
        setupTimeZone();

        showDurationSection();
        applyIncomingConfig(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        applyIncomingConfig(intent);
    }

    /** Reopens a QuickSpace / Scan config in the appropriate time section. */
    private void applyIncomingConfig(Intent sourceIntent) {
        ConversionHandoff handoff = ConversionHandoff.fromIntent(sourceIntent);
        ConversionConfig config = handoff == null ? null : handoff.toConfig();
        if (config == null) config = NavigationHelper.configFrom(sourceIntent);
        if (config == null) return;

        if (ConversionConfig.TYPE_TIMEZONE.equals(config.getType())) {
            TimeZoneCatalog.ZoneOption source = resolveZoneOrNull(config.getSourceZone());
            TimeZoneCatalog.ZoneOption destination = resolveZoneOrNull(config.getDestinationZone());
            if (source != null) sourceZone = source;
            if (destination != null) destinationZone = destination;
            try {
                if (config.getDate() != null) {
                    selectedDate = TimeZoneCatalog.parseDate(config.getDate());
                }
                if (config.getTime() != null) {
                    selectedTime = TimeZoneCatalog.parseTime(config.getTime());
                }
            } catch (DateTimeParseException ignored) {
                // Keep the current date/time if a stored value is no longer valid.
            }
            resetResolutionChoice();
            updateZoneButtons();
            updateDateTimeInputs();
            ((MaterialButtonToggleGroup) findViewById(R.id.timeSectionGroup)).check(R.id.timeZoneTab);
            return;
        }

        if (ConversionConfig.TYPE_TIME.equals(config.getType())) {
            List<String> units = TimeConverter.getUnits();
            if (config.getSource() != null && units.contains(config.getSource())) {
                durationFromSpinner.setSelection(units.indexOf(config.getSource()));
            }
            if (!config.getTargets().isEmpty() && units.contains(config.getTargets().get(0))) {
                durationToSpinner.setSelection(units.indexOf(config.getTargets().get(0)));
            }
            if (config.getValue() != null) durationInput.setText(config.getValue());
            if (handoff != null) convertDuration();
            return;
        }

        if (ConversionConfig.TYPE_CALC.equals(config.getType())) {
            long first = parseClock(config.getSource());
            long second = config.getTargets().isEmpty() ? -1 : parseClock(config.getTargets().get(0));
            if (first >= 0 && second >= 0) {
                setClockParts(firstHoursInput, firstMinutesInput, firstSecondsInput, first);
                setClockParts(secondHoursInput, secondMinutesInput, secondSecondsInput, second);
                boolean subtract = config.getTargets().get(0).trim().startsWith("-");
                calculatorOperatorGroup.check(subtract ? R.id.operatorSubtract : R.id.operatorAdd);
                calculateDuration();
            }
        }
    }

    private static TimeZoneCatalog.ZoneOption resolveZoneOrNull(String id) {
        if (id == null) return null;
        try {
            return TimeZoneCatalog.resolve(id);
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static long parseClock(String value) {
        if (value == null) return -1;
        String clean = value.replace("+", "").replace("-", "").trim();
        String[] parts = clean.split(":");
        if (parts.length != 3) return -1;
        try {
            long hours = Long.parseLong(parts[0].trim());
            long minutes = Long.parseLong(parts[1].trim());
            long seconds = Long.parseLong(parts[2].trim());
            if (minutes > 59 || seconds > 59) return -1;
            return hours * 3600 + minutes * 60 + seconds;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private static void setClockParts(EditText hours, EditText minutes, EditText seconds, long total) {
        hours.setText(Long.toString(total / 3600));
        minutes.setText(Long.toString((total % 3600) / 60));
        seconds.setText(Long.toString(total % 60));
    }

    private void setupHeader() {
        ((TextView) findViewById(R.id.headerTitle)).setText(R.string.nav_time);
        ((TextView) findViewById(R.id.headerSubtitle)).setText(R.string.time_subtitle);
        ImageButton quickSpaceButton = findViewById(R.id.quickSpaceButton);
        quickSpaceButton.setOnClickListener(v -> {
            performHaptic(v);
            startActivity(new Intent(this, QuickSpaceActivity.class));
        });
        ImageButton settingsButton = findViewById(R.id.settingsButton);
        settingsButton.setOnClickListener(v -> {
            performHaptic(v);
            startActivity(new Intent(this, SettingsActivity.class));
        });
    }

    private void setupTabs() {
        MaterialButtonToggleGroup group = findViewById(R.id.timeSectionGroup);
        group.check(R.id.durationTab);
        group.addOnButtonCheckedListener((buttonGroup, checkedId, isChecked) -> {
            if (!isChecked) return;
            if (checkedId == R.id.timeZoneTab) {
                showTimeZoneSection();
            } else {
                showDurationSection();
            }
        });
    }

    private void showDurationSection() {
        durationSection.setVisibility(View.VISIBLE);
        timeZoneSection.setVisibility(View.GONE);
    }

    private void showTimeZoneSection() {
        durationSection.setVisibility(View.GONE);
        timeZoneSection.setVisibility(View.VISIBLE);
        renderFavourites();
        convertTimeZone();
    }

    // ---------------- Duration converter ----------------

    private void setupDurationConverter() {
        durationInput = findViewById(R.id.durationInput);
        durationFromSpinner = findViewById(R.id.durationFromSpinner);
        durationToSpinner = findViewById(R.id.durationToSpinner);
        durationResultText = findViewById(R.id.durationResultText);
        durationErrorText = findViewById(R.id.durationErrorText);

        List<String> units = TimeConverter.getUnits();
        ArrayAdapter<String> fromAdapter = new ArrayAdapter<>(this, R.layout.spinner_item, units);
        fromAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        ArrayAdapter<String> toAdapter = new ArrayAdapter<>(this, R.layout.spinner_item, units);
        toAdapter.setDropDownViewResource(R.layout.spinner_dropdown_item);
        durationFromSpinner.setAdapter(fromAdapter);
        durationToSpinner.setAdapter(toAdapter);
        durationFromSpinner.setSelection(units.indexOf("Hours"));
        durationToSpinner.setSelection(units.indexOf("Minutes"));

        durationInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) {
                convertDuration();
            }
        });

        android.widget.AdapterView.OnItemSelectedListener listener = new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                convertDuration();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        };
        durationFromSpinner.setOnItemSelectedListener(listener);
        durationToSpinner.setOnItemSelectedListener(listener);

        MaterialButton swap = findViewById(R.id.durationSwapButton);
        MaterialButton clear = findViewById(R.id.durationClearButton);
        swap.setOnClickListener(v -> {
            performHaptic(v);
            int from = durationFromSpinner.getSelectedItemPosition();
            int to = durationToSpinner.getSelectedItemPosition();
            durationFromSpinner.setSelection(to);
            durationToSpinner.setSelection(from);
            convertDuration();
        });
        clear.setOnClickListener(v -> {
            performHaptic(v);
            durationInput.setText("");
            durationResultText.setText(R.string.duration_placeholder);
            durationErrorText.setVisibility(View.GONE);
        });
    }

    private void convertDuration() {
        String input = durationInput.getText() != null ? durationInput.getText().toString().trim() : "";
        if (input.isEmpty()) {
            durationResultText.setText(R.string.duration_placeholder);
            durationErrorText.setVisibility(View.GONE);
            return;
        }
        double value;
        try {
            value = Double.parseDouble(input);
        } catch (NumberFormatException e) {
            durationResultText.setText(R.string.duration_placeholder);
            durationErrorText.setText("Please enter a valid numeric value.");
            durationErrorText.setVisibility(View.VISIBLE);
            return;
        }

        String from = (String) durationFromSpinner.getSelectedItem();
        String to = (String) durationToSpinner.getSelectedItem();
        if (from == null || to == null) return;

        double result = TimeConverter.convert(from, to, value);
        int precision = settingsManager.getDecimalPrecision();
        String mode = settingsManager.getNumberFormat();
        String output = Converter.formatResult(value, precision, mode) + " " + from
                + " = " + Converter.formatResult(result, precision, mode) + " " + to;
        durationResultText.setText(output);
        durationErrorText.setVisibility(View.GONE);
    }

    // ---------------- Duration calculator ----------------

    private void setupDurationCalculator() {
        firstHoursInput = findViewById(R.id.firstHoursInput);
        firstMinutesInput = findViewById(R.id.firstMinutesInput);
        firstSecondsInput = findViewById(R.id.firstSecondsInput);
        secondHoursInput = findViewById(R.id.secondHoursInput);
        secondMinutesInput = findViewById(R.id.secondMinutesInput);
        secondSecondsInput = findViewById(R.id.secondSecondsInput);
        calculatorOperatorGroup = findViewById(R.id.calculatorOperatorGroup);
        calculatorResultText = findViewById(R.id.calculatorResultText);
        calculatorErrorText = findViewById(R.id.calculatorErrorText);

        calculatorOperatorGroup.check(R.id.operatorAdd);
        MaterialButton calculate = findViewById(R.id.calculateButton);
        calculate.setOnClickListener(v -> {
            performHaptic(v);
            calculateDuration();
        });
    }

    private void calculateDuration() {
        try {
            long first = durationPartsToSeconds(firstHoursInput, firstMinutesInput, firstSecondsInput);
            long second = durationPartsToSeconds(secondHoursInput, secondMinutesInput, secondSecondsInput);
            boolean subtract = calculatorOperatorGroup.getCheckedButtonId() == R.id.operatorSubtract;
            long result = subtract ? first - second : first + second;

            String breakdown = TimeConverter.formatBreakdown(result);
            String total = Converter.formatResult(result, settingsManager.getDecimalPrecision(),
                    settingsManager.getNumberFormat());
            calculatorResultText.setText(breakdown + "\n" + total + " seconds total");
            calculatorErrorText.setVisibility(View.GONE);
        } catch (NumberFormatException e) {
            calculatorResultText.setText(R.string.calculator_placeholder);
            calculatorErrorText.setText(R.string.invalid_duration);
            calculatorErrorText.setVisibility(View.VISIBLE);
        }
    }

    private long durationPartsToSeconds(EditText hours, EditText minutes, EditText seconds) {
        long h = parsePart(hours);
        long m = parsePart(minutes);
        long s = parsePart(seconds);
        return h * 3600 + m * 60 + s;
    }

    private long parsePart(EditText input) {
        String text = input.getText() != null ? input.getText().toString().trim() : "";
        if (text.isEmpty()) return 0;
        return Long.parseLong(text);
    }

    // ---------------- Time zone converter ----------------

    private void setupTimeZone() {
        sourceCityButton = findViewById(R.id.sourceCityButton);
        destinationCityButton = findViewById(R.id.destinationCityButton);
        dateInput = findViewById(R.id.dateInput);
        timeInput = findViewById(R.id.timeInput);
        dateButton = findViewById(R.id.dateButton);
        timeButton = findViewById(R.id.timeButton);
        timeZoneResultText = findViewById(R.id.timeZoneResultText);
        destinationZoneText = findViewById(R.id.destinationZoneText);
        offsetInfoText = findViewById(R.id.offsetInfoText);
        sourceInfoText = findViewById(R.id.sourceInfoText);
        dayDifferenceText = findViewById(R.id.dayDifferenceText);
        timeZoneErrorText = findViewById(R.id.timeZoneErrorText);
        timeZoneResolutionText = findViewById(R.id.timeZoneResolutionText);
        favouritesContainer = findViewById(R.id.favouritesContainer);
        noFavouriteCitiesText = findViewById(R.id.noFavouriteCitiesText);

        sourceZone = TimeZoneCatalog.resolveOrDefault(CityData.getDefaultSource().zoneId);
        destinationZone = TimeZoneCatalog.resolveOrDefault(CityData.getDefaultDestination().zoneId);
        setCurrentTimeInSource();
        updateZoneButtons();

        sourceCityButton.setOnClickListener(v -> {
            performHaptic(v);
            showZonePicker(getString(R.string.source_zone), option -> {
                sourceZone = option;
                resetResolutionChoice();
                updateZoneButtons();
                convertTimeZone();
            });
        });
        destinationCityButton.setOnClickListener(v -> {
            performHaptic(v);
            showZonePicker(getString(R.string.destination_zone), option -> {
                destinationZone = option;
                resetResolutionChoice();
                updateZoneButtons();
                convertTimeZone();
            });
        });

        MaterialButton swapCities = findViewById(R.id.swapCitiesButton);
        swapCities.setOnClickListener(v -> {
            performHaptic(v);
            TimeZoneCatalog.ZoneOption temp = sourceZone;
            sourceZone = destinationZone;
            destinationZone = temp;
            resetResolutionChoice();
            updateZoneButtons();
            convertTimeZone();
        });

        MaterialButton prevDay = findViewById(R.id.prevDayButton);
        prevDay.setOnClickListener(v -> {
            performHaptic(v);
            shiftSelectedDate(-1);
        });
        MaterialButton nextDay = findViewById(R.id.nextDayButton);
        nextDay.setOnClickListener(v -> {
            performHaptic(v);
            shiftSelectedDate(1);
        });

        dateButton.setOnClickListener(v -> {
            performHaptic(v);
            syncSelectedDateTimeFromInputs(false);
            showDatePicker();
        });
        timeButton.setOnClickListener(v -> {
            performHaptic(v);
            syncSelectedDateTimeFromInputs(false);
            showTimePicker();
        });

        MaterialButton nowButton = findViewById(R.id.nowButton);
        nowButton.setOnClickListener(v -> {
            performHaptic(v);
            setCurrentTimeInSource();
            convertTimeZone();
        });

        MaterialButton convertTime = findViewById(R.id.convertTimeButton);
        convertTime.setOnClickListener(v -> {
            performHaptic(v);
            convertTimeZone();
        });

        MaterialButton addFavourite = findViewById(R.id.addFavouriteCityButton);
        addFavourite.setOnClickListener(v -> {
            performHaptic(v);
            showZonePicker(getString(R.string.add_favourite_city), option -> {
                cityManager.addFavourite(option);
                renderFavourites();
            });
        });

        MaterialButton refreshClock = findViewById(R.id.refreshClockButton);
        refreshClock.setOnClickListener(v -> {
            performHaptic(v);
            renderFavourites();
        });

        convertTimeZone();
    }

    private void setCurrentTimeInSource() {
        ZonedDateTime now = ZonedDateTime.now(sourceZone.zone());
        selectedDate = now.toLocalDate();
        selectedTime = now.toLocalTime().withNano(0);
        resetResolutionChoice();
        updateDateTimeInputs();
    }

    private void shiftSelectedDate(int days) {
        if (!syncSelectedDateTimeFromInputs(false)) return;
        selectedDate = selectedDate.plusDays(days);
        resetResolutionChoice();
        updateDateTimeInputs();
        convertTimeZone();
    }

    private void resetResolutionChoice() {
        shiftForwardForGap = true;
        overlapOffsetIndex = 0;
        timeZoneResolutionText.setVisibility(View.GONE);
    }

    private void updateZoneButtons() {
        sourceCityButton.setText(zoneButtonLabel(sourceZone));
        destinationCityButton.setText(zoneButtonLabel(destinationZone));
    }

    private static String zoneButtonLabel(TimeZoneCatalog.ZoneOption option) {
        return option.label + "\n" + option.id;
    }

    private void updateDateTimeInputs() {
        dateInput.setText(selectedDate.toString());
        timeInput.setText(TimeZoneCatalog.isoTime(selectedTime));
    }

    private boolean syncSelectedDateTimeFromInputs(boolean showError) {
        String dateText = dateInput.getText() == null ? "" : dateInput.getText().toString();
        String timeText = timeInput.getText() == null ? "" : timeInput.getText().toString();
        try {
            selectedDate = TimeZoneCatalog.parseDate(dateText);
            selectedTime = TimeZoneCatalog.parseTime(timeText);
            timeZoneErrorText.setVisibility(View.GONE);
            return true;
        } catch (DateTimeParseException e) {
            if (showError) {
                clearTimeZoneResult();
                timeZoneErrorText.setText(R.string.invalid_time);
                timeZoneErrorText.setVisibility(View.VISIBLE);
            }
            return false;
        }
    }

    private void showDatePicker() {
        DatePickerDialog dialog = new DatePickerDialog(this,
                (view, year, month, dayOfMonth) -> {
                    selectedDate = LocalDate.of(year, month + 1, dayOfMonth);
                    resetResolutionChoice();
                    updateDateTimeInputs();
                    convertTimeZone();
                },
                selectedDate.getYear(), selectedDate.getMonthValue() - 1, selectedDate.getDayOfMonth());
        dialog.show();
    }

    private void showTimePicker() {
        TimePickerDialog dialog = new TimePickerDialog(this,
                (view, hourOfDay, minute) -> {
                    selectedTime = LocalTime.of(hourOfDay, minute);
                    resetResolutionChoice();
                    updateDateTimeInputs();
                    convertTimeZone();
                },
                selectedTime.getHour(), selectedTime.getMinute(), true);
        dialog.show();
    }

    private void convertTimeZone() {
        if (sourceZone == null || destinationZone == null) return;
        if (timeZoneSection.getVisibility() != View.VISIBLE) return;
        if (!syncSelectedDateTimeFromInputs(true)) return;

        LocalDateTime localDateTime = LocalDateTime.of(selectedDate, selectedTime);
        TimeZoneCatalog.Resolution resolution =
                TimeZoneCatalog.analyze(localDateTime, sourceZone.zone());
        if (resolution.kind != TimeZoneCatalog.ResolutionKind.NORMAL) {
            showResolutionDialog(localDateTime, resolution);
            return;
        }
        finishConversion(localDateTime, resolution);
    }

    private void showResolutionDialog(LocalDateTime localDateTime, TimeZoneCatalog.Resolution resolution) {
        if (resolutionDialog != null && resolutionDialog.isShowing()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        String localLabel = TimeZoneCatalog.isoTime(localDateTime.toLocalTime());

        if (resolution.kind == TimeZoneCatalog.ResolutionKind.GAP) {
            String shift = formatShift(resolution.transition.getDuration());
            String forward = TimeZoneCatalog.isoTime(resolution.shiftedForward.toLocalTime());
            String backward = TimeZoneCatalog.isoTime(resolution.shiftedBackward.toLocalTime());
            builder.setTitle(R.string.time_zone_gap_title)
                    .setMessage(getString(R.string.time_zone_gap_message, localLabel, shift))
                    .setPositiveButton(getString(R.string.shift_forward, forward), (dialog, which) -> {
                        shiftForwardForGap = true;
                        finishConversion(localDateTime, resolution);
                    })
                    .setNegativeButton(getString(R.string.use_pre_gap, backward), (dialog, which) -> {
                        shiftForwardForGap = false;
                        finishConversion(localDateTime, resolution);
                    });
        } else {
            int last = resolution.validOffsets.size() - 1;
            String earlier = TimeZoneUtils.formatOffset(resolution.validOffsets.get(0));
            String later = TimeZoneUtils.formatOffset(resolution.validOffsets.get(last));
            builder.setTitle(R.string.time_zone_ambiguous_title)
                    .setMessage(getString(R.string.time_zone_ambiguous_message, localLabel))
                    .setPositiveButton(getString(R.string.later_offset, later), (dialog, which) -> {
                        overlapOffsetIndex = last;
                        finishConversion(localDateTime, resolution);
                    })
                    .setNegativeButton(getString(R.string.earlier_offset, earlier), (dialog, which) -> {
                        overlapOffsetIndex = 0;
                        finishConversion(localDateTime, resolution);
                    });
        }

        resolutionDialog = builder.create();
        resolutionDialog.setOnDismissListener(dialog -> resolutionDialog = null);
        resolutionDialog.show();
    }

    private static String formatShift(Duration duration) {
        long minutes = Math.abs(duration.toMinutes());
        long hours = minutes / 60;
        minutes = minutes % 60;
        if (hours == 0) return minutes + " min";
        if (minutes == 0) return hours + (hours == 1 ? " hour" : " hours");
        return hours + " h " + minutes + " min";
    }

    private void finishConversion(LocalDateTime localDateTime, TimeZoneCatalog.Resolution resolution) {
        ZonedDateTime sourceTime = TimeZoneCatalog.resolve(localDateTime, sourceZone.zone(),
                overlapOffsetIndex, shiftForwardForGap);
        ZonedDateTime destinationTime = sourceTime.withZoneSameInstant(destinationZone.zone());

        timeZoneResultText.setText(TimeZoneUtils.formatDateTime(destinationTime));
        destinationZoneText.setText(destinationZone.label + " · " + destinationZone.id);
        offsetInfoText.setText(TimeZoneUtils.offsetAndDst(destinationTime));
        sourceInfoText.setText(sourceZone.label + ": " + TimeZoneUtils.formatDateTime(sourceTime)
                + " · " + TimeZoneUtils.offsetAndDst(sourceTime));
        dayDifferenceText.setText(TimeZoneUtils.dayDifferenceLabel(
                sourceTime.toLocalDate(), destinationTime.toLocalDate()));

        String note = resolutionNote(resolution, sourceTime);
        timeZoneResolutionText.setText(note);
        timeZoneResolutionText.setVisibility(note.isEmpty() ? View.GONE : View.VISIBLE);
        timeZoneErrorText.setVisibility(View.GONE);
    }

    private String resolutionNote(TimeZoneCatalog.Resolution resolution, ZonedDateTime sourceTime) {
        if (resolution.kind == TimeZoneCatalog.ResolutionKind.GAP) {
            return getString(R.string.used_adjusted_time,
                    TimeZoneCatalog.isoTime(sourceTime.toLocalDateTime().toLocalTime()));
        }
        if (resolution.kind == TimeZoneCatalog.ResolutionKind.AMBIGUOUS) {
            boolean earlier = sourceTime.getOffset().equals(resolution.validOffsets.get(0));
            int label = earlier ? R.string.used_earlier_offset : R.string.used_later_offset;
            return getString(label, TimeZoneUtils.formatOffset(sourceTime.getOffset()));
        }
        return "";
    }

    private void clearTimeZoneResult() {
        timeZoneResultText.setText(R.string.time_zone_placeholder);
        destinationZoneText.setText("");
        offsetInfoText.setText("");
        sourceInfoText.setText("");
        dayDifferenceText.setText("");
        timeZoneResolutionText.setVisibility(View.GONE);
    }

    private void renderFavourites() {
        if (favouritesContainer == null) return;
        favouritesContainer.removeAllViews();
        List<TimeZoneCatalog.ZoneOption> favourites = cityManager.getFavouriteZones();
        noFavouriteCitiesText.setVisibility(favourites.isEmpty() ? View.VISIBLE : View.GONE);

        for (final TimeZoneCatalog.ZoneOption option : favourites) {
            View row = getLayoutInflater().inflate(R.layout.item_favourite_city, favouritesContainer, false);
            TextView name = row.findViewById(R.id.favouriteCityName);
            TextView time = row.findViewById(R.id.favouriteCityTime);
            TextView offset = row.findViewById(R.id.favouriteCityOffset);
            ImageButton remove = row.findViewById(R.id.removeFavouriteCityButton);

            ZonedDateTime now = ZonedDateTime.now(option.zone());
            name.setText(option.label);
            time.setText(TimeZoneUtils.formatTime(now.toLocalTime()) + " · "
                    + TimeZoneUtils.formatDate(now.toLocalDate()));
            offset.setText(option.id + " · " + TimeZoneUtils.offsetAndDst(now));

            remove.setOnClickListener(v -> {
                performHaptic(v);
                cityManager.removeFavourite(option);
                renderFavourites();
            });
            favouritesContainer.addView(row);
        }
    }

    private interface ZoneSelectionCallback {
        void onZoneSelected(TimeZoneCatalog.ZoneOption option);
    }

    private void showZonePicker(String title, final ZoneSelectionCallback callback) {
        View view = getLayoutInflater().inflate(R.layout.dialog_search, null);
        TextInputLayout inputLayout = view.findViewById(R.id.searchInputLayout);
        inputLayout.setHint(R.string.search_zones);
        inputLayout.setHelperText(getString(R.string.fixed_offset_hint));
        EditText search = view.findViewById(R.id.searchInput);
        final ListView list = view.findViewById(R.id.searchList);

        final List<TimeZoneCatalog.ZoneOption> current =
                new ArrayList<>(TimeZoneCatalog.search("", 0));
        final ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                R.layout.spinner_item, zoneLabels(current));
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
                current.addAll(TimeZoneCatalog.search(s.toString(), 0));
                adapter.clear();
                adapter.addAll(zoneLabels(current));
                adapter.notifyDataSetChanged();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        list.setOnItemClickListener((parent, row, position, id) -> {
            if (position >= 0 && position < current.size()) {
                callback.onZoneSelected(current.get(position));
                dialog.dismiss();
            }
        });

        dialog.show();
    }

    private static List<String> zoneLabels(List<TimeZoneCatalog.ZoneOption> options) {
        List<String> labels = new ArrayList<>();
        for (TimeZoneCatalog.ZoneOption option : options) {
            labels.add(option.label + " · " + option.id);
        }
        return labels;
    }

    // ---------------- Lifecycle / helpers ----------------

    @Override
    protected void onResume() {
        super.onResume();
        renderFavourites();
        clockHandler.removeCallbacks(clockRunnable);
        clockHandler.postDelayed(clockRunnable, 30000);
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        clockHandler.removeCallbacksAndMessages(null);
    }

    private void performHaptic(View view) {
        if (settingsManager != null && settingsManager.isHapticEnabled() && view != null) {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
        }
    }
}
