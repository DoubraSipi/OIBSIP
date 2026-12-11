package com.oibsip.calculator;

import android.content.Intent;
import android.os.Bundle;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.oibsip.calculator.calculator.CalculationException;
import com.oibsip.calculator.calculator.CalculatorInputModel;
import com.oibsip.calculator.history.HistoryActivity;
import com.oibsip.calculator.history.HistoryEntry;
import com.oibsip.calculator.history.HistoryRepository;
import com.oibsip.calculator.history.SharedPreferencesHistoryRepository;
import com.oibsip.calculator.settings.SettingsActivity;

import java.util.UUID;

public class MainActivity extends BaseActivity {

    private static final String STATE_EXPRESSION = "calculator.state.expression";
    private static final String STATE_EVALUATED = "calculator.state.evaluated";
    private static final String STATE_LAST_VALUE = "calculator.state.lastValue";
    private static final String STATE_ERROR = "calculator.state.error";

    private final CalculatorInputModel model = new CalculatorInputModel();

    private HistoryRepository historyRepository;
    private ActivityResultLauncher<Intent> historyLauncher;
    private boolean evaluationSaved;

    private TextView expressionView;
    private TextView resultView;
    private HorizontalScrollView expressionScroll;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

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
        render();
    }

    private void bindViews() {
        expressionView = findViewById(R.id.textExpression);
        resultView = findViewById(R.id.textResult);
        expressionScroll = findViewById(R.id.expressionScroll);
    }

    private void bindActions() {
        bindKey(R.id.button0, () -> model.inputDigit('0'));
        bindKey(R.id.button1, () -> model.inputDigit('1'));
        bindKey(R.id.button2, () -> model.inputDigit('2'));
        bindKey(R.id.button3, () -> model.inputDigit('3'));
        bindKey(R.id.button4, () -> model.inputDigit('4'));
        bindKey(R.id.button5, () -> model.inputDigit('5'));
        bindKey(R.id.button6, () -> model.inputDigit('6'));
        bindKey(R.id.button7, () -> model.inputDigit('7'));
        bindKey(R.id.button8, () -> model.inputDigit('8'));
        bindKey(R.id.button9, () -> model.inputDigit('9'));

        bindKey(R.id.buttonDecimal, model::inputDecimal);
        bindKey(R.id.buttonAdd, () -> model.inputOperator(CalculatorInputModel.ADD));
        bindKey(R.id.buttonSubtract, () -> model.inputOperator(CalculatorInputModel.SUBTRACT));
        bindKey(R.id.buttonMultiply, () -> model.inputOperator(CalculatorInputModel.MULTIPLY));
        bindKey(R.id.buttonDivide, () -> model.inputOperator(CalculatorInputModel.DIVIDE));
        bindKey(R.id.buttonPercent, model::inputPercent);
        bindKey(R.id.buttonPlusMinus, model::toggleSign);
        bindKey(R.id.buttonEquals, this::evaluateAndRecord);
        bindKey(R.id.buttonClear, model::clear);
        bindKey(R.id.buttonBackspace, model::backspace);

        findViewById(R.id.buttonHistory).setOnClickListener(view ->
                historyLauncher.launch(new Intent(this, HistoryActivity.class)));
        findViewById(R.id.buttonSettings).setOnClickListener(view ->
                startActivity(new Intent(this, SettingsActivity.class)));
    }

    private void bindKey(int viewId, Runnable action) {
        View view = findViewById(viewId);
        view.setOnClickListener(clicked -> {
            clicked.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
            if (viewId != R.id.buttonEquals) {
                evaluationSaved = false;
            }
            action.run();
            render();
        });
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

        expressionScroll.post(() -> expressionScroll.fullScroll(View.FOCUS_RIGHT));
    }

    private String errorMessage(CalculationException.Reason reason) {
        switch (reason) {
            case DIVIDE_BY_ZERO:
                return getString(R.string.error_divide_by_zero);
            case OVERFLOW:
                return getString(R.string.error_number_too_large);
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

        model.restoreState(
                state.getString(STATE_EXPRESSION),
                state.getBoolean(STATE_EVALUATED),
                state.getString(STATE_LAST_VALUE),
                error);
    }
}
