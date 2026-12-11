package com.oibsip.calculator.calculator;

import java.math.BigDecimal;

/**
 * Holds the calculator's editable state and applies keypad input rules.
 *
 * <p>The model is platform-independent so the interaction rules can be unit-tested on the JVM.
 * Display expressions use the characters {@code +}, {@code −}, {@code ×}, {@code ÷}, and
 * {@code .}; the parser accepts those as well as ASCII operators.
 */
public final class CalculatorInputModel {

    public static final char ADD = '+';
    public static final char SUBTRACT = '\u2212';
    public static final char MULTIPLY = '\u00D7';
    public static final char DIVIDE = '\u00F7';
    public static final char DECIMAL = '.';
    public static final char PERCENT = '%';

    private static final char OPEN_PARENTHESIS = '(';
    private static final char CLOSE_PARENTHESIS = ')';

    private final CalculatorEngine engine = new CalculatorEngine();

    private String expression = "";
    private String previewText = "0";
    private boolean evaluated = false;
    private BigDecimal lastValue;
    private CalculationException.Reason error;

    public String getExpression() {
        return expression;
    }

    public String getPreviewText() {
        return previewText;
    }

    public boolean isEvaluated() {
        return evaluated;
    }

    public CalculationException.Reason getError() {
        return error;
    }

    /**
     * Returns the last evaluated value as a plain, parser-friendly string, or {@code null}.
     */
    public String getLastValuePlainText() {
        return lastValue == null ? null : lastValue.stripTrailingZeros().toPlainString();
    }

    public void inputDigit(char digit) {
        if (!isDigit(digit)) {
            throw new IllegalArgumentException("digit");
        }
        if (error != null || evaluated) {
            reset();
        }

        char last = lastChar();
        if (last == PERCENT || last == CLOSE_PARENTHESIS) {
            return;
        }

        if (expression.isEmpty()) {
            expression = String.valueOf(digit);
        } else if (isDigit(last)) {
            int numberStart = trailingNumberStart(expression);
            if (expression.substring(numberStart).equals("0")) {
                expression = expression.substring(0, numberStart) + digit;
            } else {
                expression = expression + digit;
            }
        } else if (last == DECIMAL) {
            expression = expression + digit;
        } else {
            expression = expression + digit;
        }
        refreshPreview();
    }

    public void inputDecimal() {
        if (error != null || evaluated) {
            reset();
        }

        if (expression.isEmpty()) {
            expression = "0.";
            refreshPreview();
            return;
        }

        char last = lastChar();
        if (last == PERCENT || last == CLOSE_PARENTHESIS) {
            return;
        }

        int numberStart = trailingNumberStart(expression);
        if (expression.substring(numberStart).indexOf(DECIMAL) >= 0) {
            return;
        }

        if (isDigit(last) || last == DECIMAL) {
            expression = expression + DECIMAL;
        } else if (isOperator(last) || last == OPEN_PARENTHESIS) {
            expression = expression + "0.";
        } else {
            return;
        }
        refreshPreview();
    }

    public void inputOperator(char operator) {
        char normalized = normalizeOperator(operator);
        if (normalized == 0 || error != null) {
            return;
        }

        if (evaluated) {
            if (lastValue == null) {
                return;
            }
            expression = toExpressionNumber(lastValue) + normalized;
            evaluated = false;
            refreshPreview();
            return;
        }

        if (expression.isEmpty()) {
            if (normalized == SUBTRACT) {
                expression = String.valueOf(SUBTRACT);
                previewText = "0";
            }
            return;
        }

        char last = lastChar();
        if (last == OPEN_PARENTHESIS) {
            if (normalized == SUBTRACT) {
                expression = expression + normalized;
            }
            return;
        }

        if (isOperator(last)) {
            if (expression.length() == 1) {
                // A lone unary minus cannot be replaced by a binary operator.
                return;
            }
            int replaceIndex = expression.length() - 1;
            if (last == SUBTRACT && isOperator(expression.charAt(replaceIndex - 1))) {
                // Remove a unary minus that follows the operator being replaced.
                replaceIndex--;
            }
            expression = expression.substring(0, replaceIndex) + normalized;
            refreshPreview();
            return;
        }

        if (last == DECIMAL) {
            expression = expression + "0";
        }
        expression = expression + normalized;
        refreshPreview();
    }

    public void inputPercent() {
        if (error != null) {
            return;
        }

        if (evaluated) {
            if (lastValue == null) {
                return;
            }
            expression = toExpressionNumber(lastValue) + PERCENT;
            evaluated = false;
            refreshPreview();
            return;
        }

        if (expression.isEmpty()) {
            return;
        }

        char last = lastChar();
        if (last == PERCENT || last == CLOSE_PARENTHESIS || isOperator(last)
                || last == OPEN_PARENTHESIS) {
            return;
        }

        if (last == DECIMAL) {
            expression = expression + "0";
        }
        expression = expression + PERCENT;
        refreshPreview();
    }

    /**
     * Toggles the sign of the trailing number, or of the displayed result after {@code =}.
     */
    public void toggleSign() {
        if (error != null) {
            return;
        }

        if (evaluated) {
            if (lastValue == null) {
                return;
            }
            lastValue = lastValue.negate();
            expression = toExpressionNumber(lastValue);
            previewText = NumberFormatter.format(lastValue);
            return;
        }

        if (expression.isEmpty()) {
            expression = String.valueOf(SUBTRACT);
            previewText = "0";
            return;
        }

        char last = lastChar();
        if (isOperator(last)) {
            if (last == SUBTRACT) {
                if (expression.length() == 1) {
                    expression = "";
                    previewText = "0";
                    return;
                }
                if (isOperator(expression.charAt(expression.length() - 2))) {
                    expression = expression.substring(0, expression.length() - 1);
                    refreshPreview();
                    return;
                }
            }
            expression = expression + SUBTRACT;
            refreshPreview();
            return;
        }

        if (last == PERCENT) {
            togglePercentSign();
            refreshPreview();
            return;
        }

        if (last == CLOSE_PARENTHESIS) {
            if (unwrapTrailingParenthesizedNegation()) {
                refreshPreview();
            }
            return;
        }

        if (isDigit(last) || last == DECIMAL) {
            toggleTrailingNumberSign();
            refreshPreview();
        }
    }

    public void backspace() {
        if (expression.isEmpty()) {
            reset();
            return;
        }

        error = null;
        evaluated = false;
        lastValue = null;
        expression = expression.substring(0, expression.length() - 1);
        refreshPreview();
    }

    public void clear() {
        reset();
    }

    /**
     * Evaluates the current expression. Returns {@code true} on success.
     */
    public boolean evaluate() {
        if (expression.isEmpty()) {
            error = null;
            evaluated = false;
            previewText = "0";
            return false;
        }

        try {
            String candidate = expression.endsWith(String.valueOf(DECIMAL))
                    ? expression.substring(0, expression.length() - 1)
                    : expression;
            BigDecimal value = engine.evaluate(candidate);
            error = null;
            lastValue = value;
            previewText = NumberFormatter.format(value);
            evaluated = true;
            return true;
        } catch (CalculationException exception) {
            lastValue = null;
            evaluated = false;
            error = exception.getReason();
            return false;
        }
    }

    /**
     * Replaces the editor with a previously calculated result.
     *
     * @return {@code true} when the value could be parsed.
     */
    public boolean reuseResult(String result) {
        if (result == null || result.isEmpty()) {
            return false;
        }

        try {
            BigDecimal value = new BigDecimal(result);
            expression = toExpressionNumber(value);
            previewText = NumberFormatter.format(value);
            lastValue = value;
            evaluated = true;
            error = null;
            return true;
        } catch (NumberFormatException exception) {
            return false;
        }
    }

    public void restoreState(String expression, boolean evaluated, String lastValuePlainText,
            CalculationException.Reason error) {        this.expression = expression == null ? "" : expression;
        this.evaluated = evaluated;
        this.error = error;
        this.lastValue = parseLastValue(lastValuePlainText);

        if (error != null) {
            this.evaluated = false;
            this.previewText = "";
        } else if (evaluated && lastValue != null) {
            this.previewText = NumberFormatter.format(lastValue);
        } else {
            refreshPreview();
        }
    }

    private void refreshPreview() {
        error = null;

        String candidate = expression;
        if (candidate.isEmpty()) {
            previewText = "0";
            return;
        }

        while (true) {
            try {
                previewText = NumberFormatter.format(engine.evaluate(candidate));
                return;
            } catch (CalculationException ignored) {
                // An expression that ends mid-entry is expected while typing.
            }

            if (candidate.isEmpty()) {
                previewText = "0";
                return;
            }

            char last = candidate.charAt(candidate.length() - 1);
            if (isOperator(last) || last == DECIMAL || last == OPEN_PARENTHESIS) {
                candidate = candidate.substring(0, candidate.length() - 1);
            } else {
                previewText = "";
                return;
            }
        }
    }

    private void toggleTrailingNumberSign() {
        int numberStart = trailingNumberStart(expression);
        if (numberStart >= expression.length()) {
            return;
        }

        if (numberStart > 0 && isUnaryMinusAt(numberStart - 1)) {
            expression = expression.substring(0, numberStart - 1) + expression.substring(numberStart);
            return;
        }

        if (numberStart == 0) {
            expression = SUBTRACT + expression;
            return;
        }

        char before = expression.charAt(numberStart - 1);
        if (isOperator(before) || before == OPEN_PARENTHESIS) {
            expression = expression.substring(0, numberStart)
                    + OPEN_PARENTHESIS
                    + SUBTRACT
                    + expression.substring(numberStart)
                    + CLOSE_PARENTHESIS;
        } else {
            expression = expression.substring(0, numberStart)
                    + SUBTRACT
                    + expression.substring(numberStart);
        }
    }

    private void togglePercentSign() {
        int percentIndex = expression.length() - 1;
        int numberStart = percentIndex;
        while (numberStart > 0
                && (isDigit(expression.charAt(numberStart - 1))
                || expression.charAt(numberStart - 1) == DECIMAL)) {
            numberStart--;
        }
        if (numberStart >= percentIndex) {
            return;
        }

        if (numberStart > 0 && isUnaryMinusAt(numberStart - 1)) {
            expression = expression.substring(0, numberStart - 1) + expression.substring(numberStart);
            return;
        }

        if (numberStart == 0) {
            expression = SUBTRACT + expression;
            return;
        }

        expression = expression.substring(0, numberStart)
                + SUBTRACT
                + expression.substring(numberStart);
    }

    private boolean unwrapTrailingParenthesizedNegation() {
        if (!expression.endsWith(String.valueOf(CLOSE_PARENTHESIS))) {
            return false;
        }

        int open = expression.lastIndexOf(OPEN_PARENTHESIS + String.valueOf(SUBTRACT));
        if (open < 0) {
            return false;
        }

        String inner = expression.substring(open + 2, expression.length() - 1);
        if (!isNumberLiteral(inner)) {
            return false;
        }

        expression = expression.substring(0, open) + inner;
        return true;
    }

    private boolean isUnaryMinusAt(int index) {
        if (index < 0 || index >= expression.length() || expression.charAt(index) != SUBTRACT) {
            return false;
        }
        if (index == 0) {
            return true;
        }
        char previous = expression.charAt(index - 1);
        return isOperator(previous) || previous == OPEN_PARENTHESIS;
    }

    private void reset() {
        expression = "";
        previewText = "0";
        evaluated = false;
        lastValue = null;
        error = null;
    }

    private char lastChar() {
        return expression.isEmpty() ? '\0' : expression.charAt(expression.length() - 1);
    }

    private static int trailingNumberStart(String value) {
        int index = value.length();
        while (index > 0) {
            char current = value.charAt(index - 1);
            if (isDigit(current) || current == DECIMAL) {
                index--;
            } else {
                break;
            }
        }
        return index;
    }

    private static boolean isNumberLiteral(String value) {
        if (value.isEmpty()) {
            return false;
        }
        boolean hasDigit = false;
        boolean hasDecimal = false;
        for (int i = 0; i < value.length(); i++) {
            char current = value.charAt(i);
            if (isDigit(current)) {
                hasDigit = true;
            } else if (current == DECIMAL && !hasDecimal) {
                hasDecimal = true;
            } else {
                return false;
            }
        }
        return hasDigit;
    }

    private static String toExpressionNumber(BigDecimal value) {
        String plain = value.stripTrailingZeros().toPlainString();
        if (plain.startsWith("-")) {
            return SUBTRACT + plain.substring(1);
        }
        return plain;
    }

    private static BigDecimal parseLastValue(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static char normalizeOperator(char operator) {
        switch (operator) {
            case ADD:
                return ADD;
            case '-':
            case SUBTRACT:
                return SUBTRACT;
            case '*':
            case MULTIPLY:
                return MULTIPLY;
            case '/':
            case DIVIDE:
                return DIVIDE;
            default:
                return 0;
        }
    }

    private static boolean isOperator(char value) {
        return value == ADD || value == SUBTRACT || value == MULTIPLY || value == DIVIDE;
    }

    private static boolean isDigit(char value) {
        return value >= '0' && value <= '9';
    }
}
