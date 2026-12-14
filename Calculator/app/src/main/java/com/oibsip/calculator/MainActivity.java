package com.oibsip.calculator;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.oibsip.calculator.calculator.AngleMode;
import com.oibsip.calculator.calculator.CalculationException;
import com.oibsip.calculator.calculator.CalculatorInputModel;
import com.oibsip.calculator.history.HistoryActivity;
import com.oibsip.calculator.history.HistoryEntry;
import com.oibsip.calculator.history.HistoryRepository;
import com.oibsip.calculator.history.SharedPreferencesHistoryRepository;
import com.oibsip.calculator.settings.SettingsActivity;
import com.oibsip.calculator.utils.PreferencesManager;

import java.util.UUID;

public class MainActivity extends BaseActivity {

    private static final String STATE_EXPRESSION = "calculator.state.expression";
    private static final String STATE_EVALUATED = "calculator.state.evaluated";
    private static final String STATE_LAST_VALUE = "calculator.state.lastValue";
    private static final String STATE_ERROR = "calculator.state.error";
    private static final String STATE_ANGLE_MODE = "calculator.state.angleMode";
    private static final String STATE_SCIENTIFIC_MODE = "calculator.state.scientificMode";
    private static final String STATE_INVERSE_MODE = "calculator.state.inverseMode";

    private final CalculatorInputModel model = new CalculatorInputModel();

    private PreferencesManager preferences;
    private HistoryRepository historyRepository;
    private ActivityResultLauncher<Intent> historyLauncher;
    private boolean evaluationSaved;
    private boolean isLandscape;
    private boolean portraitScientificMode;
    private boolean inverseMode;

    private TextView expressionView;
    private TextView resultView;
    private HorizontalScrollView expressionScroll;
    private View basicKeypad;
    private View scientificKeypad;
    private MaterialButton scientificToggle;
    private MaterialButton angleButton;
    private MaterialButton inverseButton;
    private MaterialButton sinButton;
    private MaterialButton cosButton;
    private MaterialButton tanButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        preferences = new PreferencesManager(this);
        isLandscape = getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
        portraitScientificMode = PreferencesManager.MODE_SCIENTIFIC
                .equals(preferences.getPortraitScientificMode());
        model.setAngleMode(parseAngleMode(preferences.getAngleMode(), AngleMode.DEG));

        historyRepository = new SharedPreferencesHistoryRepository(this);
        historyLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                        return;
                    }
                    String selectedResult = result.getData()
                            .getStringExtra(HistoryActivity.EXTRA_SELECTED_RESULT);
                    if (selectedResult != null && model.reuseResult(selectedResult)) {
                        evaluationSaved = false;
                        render();
                    }
                });

        bindViews();
        applySystemInsets(R.id.rootLayout);
        bindActions();
        restoreState(savedInstanceState);
        applyModeVisibility();
        render();
    }

    private void bindViews() {
        expressionView = findViewById(R.id.textExpression);
        resultView = findViewById(R.id.textResult);
        expressionScroll = findViewById(R.id.expressionScroll);
        basicKeypad = findViewById(R.id.keypadGrid);
        scientificKeypad = findViewById(R.id.scientificKeypad);
        scientificToggle = findViewById(R.id.buttonScientific);
        angleButton = findViewById(R.id.buttonAngleMode);
        inverseButton = findViewById(R.id.buttonInv);
        sinButton = findViewById(R.id.buttonSin);
        cosButton = findViewById(R.id.buttonCos);
        tanButton = findViewById(R.id.buttonTan);
    }

    private void bindActions() {
        bindDigitKeys();
        bindOperatorKeys();

        bindKey(R.id.buttonDecimal, model::inputDecimal);
        bindKey(R.id.buttonDecimalScientific, model::inputDecimal);
        bindKey(R.id.buttonPercent, model::inputPercent);
        bindKey(R.id.buttonPercentScientific, model::inputPercent);
        bindKey(R.id.buttonPlusMinus, model::toggleSign);
        bindKey(R.id.buttonPlusMinusScientific, model::toggleSign);
        bindKey(R.id.buttonEquals, this::evaluateAndRecord);
        bindKey(R.id.buttonEqualsScientific, this::evaluateAndRecord);
        bindKey(R.id.buttonClear, model::clear);
        bindKey(R.id.buttonClearScientific, model::clear);
        bindKey(R.id.buttonBackspace, model::backspace);

        bindScientificActions();

        bindControl(R.id.buttonScientific, this::toggleScientificMode);
        bindControl(R.id.buttonInv, this::toggleInverseMode);
        bindControl(R.id.buttonAngleMode, this::toggleAngleMode);

        findViewById(R.id.buttonHistory).setOnClickListener(view ->
                historyLauncher.launch(new Intent(this, HistoryActivity.class)));
        findViewById(R.id.buttonSettings).setOnClickListener(view ->
                startActivity(new Intent(this, SettingsActivity.class)));
    }

    private void bindDigitKeys() {
        int[] basicIds = {
                R.id.button0, R.id.button1, R.id.button2, R.id.button3, R.id.button4,
                R.id.button5, R.id.button6, R.id.button7, R.id.button8, R.id.button9
        };
        int[] scientificIds = {
                R.id.button0Scientific, R.id.button1Scientific, R.id.button2Scientific,
                R.id.button3Scientific, R.id.button4Scientific, R.id.button5Scientific,
                R.id.button6Scientific, R.id.button7Scientific, R.id.button8Scientific,
                R.id.button9Scientific
        };
        for (int i = 0; i < basicIds.length; i++) {
            char digit = (char) ('0' + i);
            bindKey(basicIds[i], () -> model.inputDigit(digit));
            bindKey(scientificIds[i], () -> model.inputDigit(digit));
        }
    }

    private void bindOperatorKeys() {
        char[] operators = {
                CalculatorInputModel.ADD, CalculatorInputModel.SUBTRACT,
                CalculatorInputModel.MULTIPLY, CalculatorInputModel.DIVIDE
        };
        int[] basicIds = {
                R.id.buttonAdd, R.id.buttonSubtract, R.id.buttonMultiply, R.id.buttonDivide
        };
        int[] scientificIds = {
                R.id.buttonAddScientific, R.id.buttonSubtractScientific,
                R.id.buttonMultiplyScientific, R.id.buttonDivideScientific
        };
        for (int i = 0; i < operators.length; i++) {
            char operator = operators[i];
            bindKey(basicIds[i], () -> model.inputOperator(operator));
            bindKey(scientificIds[i], () -> model.inputOperator(operator));
        }
    }

    private void bindScientificActions() {
        bindKey(R.id.buttonSin, () -> model.insertFunction(inverseMode ? "asin" : "sin"));
        bindKey(R.id.buttonCos, () -> model.insertFunction(inverseMode ? "acos" : "cos"));
        bindKey(R.id.buttonTan, () -> model.insertFunction(inverseMode ? "atan" : "tan"));
        bindKey(R.id.buttonSqrt, () -> model.insertFunction("sqrt"));
        bindKey(R.id.buttonLog, () -> model.insertFunction("log"));
        bindKey(R.id.buttonLn, () -> model.insertFunction("ln"));
        bindKey(R.id.buttonPi, () -> model.insertConstant(CalculatorInputModel.PI));
        bindKey(R.id.buttonEuler, () -> model.insertConstant(CalculatorInputModel.EULER));
        bindKey(R.id.buttonOpenParenthesis, model::inputOpenParenthesis);
        bindKey(R.id.buttonCloseParenthesis, model::inputCloseParenthesis);
        bindKey(R.id.buttonPower, model::inputPower);
        bindKey(R.id.buttonSquare, model::inputSquare);
        bindKey(R.id.buttonFactorial, model::inputFactorial);
        bindKey(R.id.buttonReciprocal, model::insertReciprocal);
        bindKey(R.id.buttonExp, model::inputScientificNotation);
    }

    private void bindKey(int viewId, Runnable action) {
        View view = findViewById(viewId);
        if (view == null) {
            return;
        }
        view.setOnClickListener(clicked -> {
            clicked.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            boolean isEquals = viewId == R.id.buttonEquals
                    || viewId == R.id.buttonEqualsScientific;
            if (!isEquals) {
                evaluationSaved = false;
            }
            action.run();
            render();
        });
    }

    private void bindControl(int viewId, Runnable action) {
        View view = findViewById(viewId);
        if (view == null) {
            return;
        }
        view.setOnClickListener(clicked -> {
            clicked.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            action.run();
            render();
        });
    }

    private void toggleScientificMode() {
        if (isLandscape) {
            return;
        }
        portraitScientificMode = !portraitScientificMode;
        preferences.setPortraitScientificMode(portraitScientificMode
                ? PreferencesManager.MODE_SCIENTIFIC
                : PreferencesManager.MODE_BASIC);
        applyModeVisibility();
    }

    private void toggleInverseMode() {
        inverseMode = !inverseMode;
    }

    private void toggleAngleMode() {
        AngleMode next = model.getAngleMode() == AngleMode.DEG ? AngleMode.RAD : AngleMode.DEG;
        model.setAngleMode(next);
        preferences.setAngleMode(next == AngleMode.DEG
                ? PreferencesManager.ANGLE_DEG
                : PreferencesManager.ANGLE_RAD);
    }

    private void applyModeVisibility() {
        boolean scientific = isLandscape || portraitScientificMode;
        if (basicKeypad == null || scientificKeypad == null) {
            return;
        }
        basicKeypad.setVisibility(scientific ? View.GONE : View.VISIBLE);
        scientificKeypad.setVisibility(scientific ? View.VISIBLE : View.GONE);
    }

    private void updateModeControls() {
        boolean scientific = isLandscape || portraitScientificMode;
        if (scientificToggle != null) {
            scientificToggle.setSelected(scientific);
            scientificToggle.setContentDescription(getString(scientific
                    ? R.string.switch_to_basic
                    : R.string.switch_to_scientific));
        }

        if (angleButton != null) {
            boolean degrees = model.getAngleMode() == AngleMode.DEG;
            angleButton.setText(degrees ? R.string.key_deg : R.string.key_rad);
            angleButton.setContentDescription(getString(degrees
                    ? R.string.angle_mode_degrees
                    : R.string.angle_mode_radians));
        }

        if (inverseButton != null) {
            inverseButton.setSelected(inverseMode);
            inverseButton.setContentDescription(getString(inverseMode
                    ? R.string.inverse_functions_on
                    : R.string.inverse_functions_off));
        }
        updateTrigLabel(sinButton, inverseMode ? R.string.key_asin : R.string.key_sin,
                inverseMode ? R.string.cd_arcsine : R.string.cd_sine);
        updateTrigLabel(cosButton, inverseMode ? R.string.key_acos : R.string.key_cos,
                inverseMode ? R.string.cd_arccosine : R.string.cd_cosine);
        updateTrigLabel(tanButton, inverseMode ? R.string.key_atan : R.string.key_tan,
                inverseMode ? R.string.cd_arctangent : R.string.cd_tangent);
    }

    private void updateTrigLabel(MaterialButton button, int textRes, int descriptionRes) {
        if (button == null) {
            return;
        }
        button.setText(textRes);
        button.setContentDescription(getString(descriptionRes));
    }

    private void evaluateAndRecord() {
        if (!model.evaluate() || evaluationSaved) {
            return;
        }
        historyRepository.add(new HistoryEntry(
                UUID.randomUUID().toString(),
                model.getExpression(),
                model.getPreviewText(),
                System.currentTimeMillis()));
        evaluationSaved = true;
    }

    private void render() {
        expressionView.setText(model.getExpression());

        CalculationException.Reason error = model.getError();
        if (error != null) {
            resultView.setText(errorMessage(error));
            resultView.setTextColor(ContextCompat.getColor(this, R.color.error));
        } else {
            resultView.setText(model.getPreviewText());
            resultView.setTextColor(ContextCompat.getColor(this, R.color.text_primary));
        }

        updateModeControls();
        expressionScroll.post(() -> expressionScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private String errorMessage(CalculationException.Reason reason) {
        switch (reason) {
            case DIVIDE_BY_ZERO:
                return getString(R.string.error_divide_by_zero);
            case OVERFLOW:
                return getString(R.string.error_number_too_large);
            case DOMAIN_ERROR:
                return getString(R.string.error_domain);
            case INVALID_FACTORIAL:
                return getString(R.string.error_factorial);
            case UNKNOWN_FUNCTION:
                return getString(R.string.error_unknown_function);
            case INVALID_EXPONENT:
                return getString(R.string.error_invalid_exponent);
            case PRECISION_ERROR:
                return getString(R.string.error_precision);
            case EMPTY_EXPRESSION:
            case SYNTAX_ERROR:
            case INVALID_NUMBER:
            case UNSUPPORTED_EXPRESSION:
            default:
                return getString(R.string.error_invalid_expression);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_EXPRESSION, model.getExpression());
        outState.putBoolean(STATE_EVALUATED, model.isEvaluated());
        outState.putString(STATE_LAST_VALUE, model.getLastValuePlainText());
        CalculationException.Reason error = model.getError();
        outState.putString(STATE_ERROR, error == null ? null : error.name());
        outState.putString(STATE_ANGLE_MODE, model.getAngleMode().name());
        outState.putBoolean(STATE_SCIENTIFIC_MODE, portraitScientificMode);
        outState.putBoolean(STATE_INVERSE_MODE, inverseMode);
    }

    private void restoreState(@Nullable Bundle state) {
        if (state == null) {
            return;
        }

        String errorName = state.getString(STATE_ERROR);
        CalculationException.Reason error = null;
        if (errorName != null) {
            try {
                error = CalculationException.Reason.valueOf(errorName);
            } catch (IllegalArgumentException ignored) {
                // Ignore stale state written by an older version.
            }
        }

        AngleMode angleMode = parseAngleMode(state.getString(STATE_ANGLE_MODE),
                model.getAngleMode());
        model.restoreState(
                state.getString(STATE_EXPRESSION),
                state.getBoolean(STATE_EVALUATED),
                state.getString(STATE_LAST_VALUE),
                error,
                angleMode);

        if (state.containsKey(STATE_SCIENTIFIC_MODE)) {
            portraitScientificMode = state.getBoolean(STATE_SCIENTIFIC_MODE);
        }
        if (state.containsKey(STATE_INVERSE_MODE)) {
            inverseMode = state.getBoolean(STATE_INVERSE_MODE);
        }
    }

    private static AngleMode parseAngleMode(@Nullable String value, AngleMode fallback) {
        if (value != null) {
            if (value.equalsIgnoreCase(PreferencesManager.ANGLE_RAD)
                    || value.equalsIgnoreCase(AngleMode.RAD.name())) {
                return AngleMode.RAD;
            }
            if (value.equalsIgnoreCase(PreferencesManager.ANGLE_DEG)
                    || value.equalsIgnoreCase(AngleMode.DEG.name())) {
                return AngleMode.DEG;
            }
        }
        return fallback;
    }
}
