package com.oibsip.calculator.calculator;

import java.math.BigDecimal;

/**
 * Holds the calculator's editable state and applies keypad input rules.
 *
 * <p>The model is platform-independent so the interaction rules can be unit-tested on the JVM.
 * Display expressions use the characters {@code +}, {@code −}, {@code ×}, {@code ÷}, {@code ^},
 * {@code !}, {@code %}, {@code π} and {@code .}; the parser accepts those as well as ASCII
 * operators. Scientific notation uses an uppercase {@code E} (for example {@code 2.5E−4}).
 *
 * <p>Implicit multiplication is not part of the expression grammar. When a function, constant or
 * opening parenthesis is inserted after a value, the model writes an explicit {@code ×}.
 */
public final class CalculatorInputModel {

    public static final char ADD = '+';
    public static final char SUBTRACT = '\u2212';
    public static final char MULTIPLY = '\u00D7';
    public static final char DIVIDE = '\u00F7';
    public static final char DECIMAL = '.';
    public static final char PERCENT = '%';
    public static final char POWER = '^';
    public static final char FACTORIAL = '!';
    public static final char EXPONENT = 'E';
    public static final char PI = '\u03C0';
    public static final char EULER = 'e';

    private static final char OPEN_PARENTHESIS = '(';
    private static final char CLOSE_PARENTHESIS = ')';

    /** Longest names first so {@code asin(} is removed as one token before {@code sin(}. */
    private static final String[] FUNCTION_NAMES = {
            "asin", "acos", "atan", "sqrt", "sin", "cos", "tan", "log", "ln"
    };

    private final CalculatorEngine engine = new CalculatorEngine();

    private AngleMode angleMode = AngleMode.DEG;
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

    public AngleMode getAngleMode() {
        return angleMode;
    }

    /**
     * Changes the angle mode and refreshes an unevaluated preview. An evaluated result and an
     * active error are left untouched until the next interaction.
     */
    public void setAngleMode(AngleMode mode) {
        AngleMode normalized = mode == null ? AngleMode.DEG : mode;
        if (angleMode == normalized) {
            return;
        }
        angleMode = normalized;
        if (!evaluated && error == null && !expression.isEmpty()) {
            refreshPreview();
        }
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
        if (last == PERCENT || last == CLOSE_PARENTHESIS || last == FACTORIAL
                || last == PI || last == EULER) {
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
        if (isInsideExponent()) {
            return;
        }

        if (expression.isEmpty()) {
            expression = "0.";
            refreshPreview();
            return;
        }

        char last = lastChar();
        if (last == PERCENT || last == CLOSE_PARENTHESIS || last == FACTORIAL
                || last == PI || last == EULER) {
            return;
        }

        int numberStart = trailingNumberStart(expression);
        if (expression.substring(numberStart).indexOf(DECIMAL) >= 0) {
            return;
        }

        if (isDigit(last) || last == DECIMAL) {
            expression = expression + DECIMAL;
        } else if (isOperator(last) || last == OPEN_PARENTHESIS || last == POWER) {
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

        if (isExponentSignContext()) {
            if (normalized == ADD || normalized == SUBTRACT) {
                int exponentIndex = expression.lastIndexOf(EXPONENT);
                expression = expression.substring(0, exponentIndex + 1) + normalized;
                refreshPreview();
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

        if (expression.isEmpty() || isExponentSignContext()) {
            return;
        }

        char last = lastChar();
        if (last == PERCENT || last == OPEN_PARENTHESIS || isOperator(last)
                || last == POWER || last == EXPONENT) {
            return;
        }

        if (last == DECIMAL) {
            expression = expression + "0";
        }
        expression = expression + PERCENT;
        refreshPreview();
    }

    public void insertFunction(String name) {
        if (!isFunctionName(name)) {
            throw new IllegalArgumentException("name");
        }
        if (error != null || evaluated) {
            reset();
        }
        if (isExponentSignContext()) {
            return;
        }
        appendMultiplicationIfNeeded();
        expression = expression + name + OPEN_PARENTHESIS;
        refreshPreview();
    }

    public void insertConstant(char constant) {
        if (constant != PI && constant != EULER) {
            throw new IllegalArgumentException("constant");
        }
        if (error != null || evaluated) {
            reset();
        }
        if (isExponentSignContext()) {
            return;
        }
        appendMultiplicationIfNeeded();
        expression = expression + constant;
        refreshPreview();
    }

    public void inputOpenParenthesis() {
        if (error != null || evaluated) {
            reset();
        }
        if (isExponentSignContext()) {
            return;
        }
        appendMultiplicationIfNeeded();
        expression = expression + OPEN_PARENTHESIS;
        refreshPreview();
    }

    public void inputCloseParenthesis() {
        if (error != null || evaluated || expression.isEmpty() || isExponentSignContext()) {
            return;
        }

        char last = lastChar();
        if (last == DECIMAL) {
            expression = expression + "0";
        } else if (!isValueEnd(lastChar())) {
            return;
        }

        if (openParenthesisCount() <= 0) {
            return;
        }
        expression = expression + CLOSE_PARENTHESIS;
        refreshPreview();
    }

    public void inputPower() {
        if (error != null) {
            return;
        }

        if (evaluated) {
            if (lastValue == null) {
                return;
            }
            expression = toExpressionOperand(lastValue) + POWER;
            evaluated = false;
            refreshPreview();
            return;
        }

        if (expression.isEmpty() || isExponentSignContext() || !canEndValue()) {
            return;
        }
        normalizeTrailingDecimal();
        expression = expression + POWER;
        refreshPreview();
    }

    public void inputFactorial() {
        if (error != null) {
            return;
        }

        if (evaluated) {
            if (lastValue == null) {
                return;
            }
            expression = toExpressionOperand(lastValue) + FACTORIAL;
            evaluated = false;
            refreshPreview();
            return;
        }

        if (expression.isEmpty() || isExponentSignContext()) {
            return;
        }
        char last = lastChar();
        if (last == FACTORIAL || !isValueEnd(last)) {
            return;
        }
        normalizeTrailingDecimal();
        expression = expression + FACTORIAL;
        refreshPreview();
    }

    /**
     * Applies the x² key: appends {@code ^2} to the current value, or squares the displayed result.
     */
    public void inputSquare() {
        if (error != null) {
            return;
        }

        if (evaluated) {
            if (lastValue == null) {
                return;
            }
            expression = toExpressionOperand(lastValue) + POWER + "2";
            evaluated = false;
            refreshPreview();
            return;
        }

        if (expression.isEmpty() || isExponentSignContext() || !canEndValue()) {
            return;
        }
        normalizeTrailingDecimal();
        expression = expression + POWER + "2";
        refreshPreview();
    }

    /**
     * Applies the 1/x key. A trailing numeric literal is wrapped as {@code 1÷(5)}; otherwise the
     * reciprocal is started as the next operand, for example {@code 2+} becomes {@code 2+1÷(}.
     */
    public void insertReciprocal() {
        if (error != null) {
            return;
        }

        if (evaluated) {
            reset();
        }
        if (isExponentSignContext()) {
            return;
        }

        if (expression.isEmpty()) {
            expression = "1" + DIVIDE + OPEN_PARENTHESIS;
            refreshPreview();
            return;
        }

        char last = lastChar();
        if (isDigit(last) || last == DECIMAL) {
            normalizeTrailingDecimal();
            int numberStart = trailingNumberStart(expression);
            String number = expression.substring(numberStart);
            expression = expression.substring(0, numberStart)
                    + "1" + DIVIDE + OPEN_PARENTHESIS + number + CLOSE_PARENTHESIS;
            refreshPreview();
            return;
        }

        if (isOperator(last) || last == OPEN_PARENTHESIS || last == POWER) {
            expression = expression + "1" + DIVIDE + OPEN_PARENTHESIS;
            refreshPreview();
        }
    }

    public void inputScientificNotation() {
        if (error != null || evaluated) {
            reset();
        }
        if (expression.isEmpty() || isInsideExponent()) {
            return;
        }

        char last = lastChar();
        if (last == DECIMAL) {
            expression = expression + "0";
        } else if (!isDigit(last)) {
            return;
        }

        int numberStart = trailingNumberStart(expression);
        if (numberStart >= expression.length()
                || expression.substring(numberStart).indexOf(EXPONENT) >= 0) {
            return;
        }
        expression = expression + EXPONENT;
        refreshPreview();
    }

    /**
     * Toggles the sign of the trailing number, constant, exponent or displayed result.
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

        if (isInsideExponent()) {
            toggleExponentSign();
            refreshPreview();
            return;
        }

        char last = lastChar();
        if (last == PI || last == EULER) {
            toggleTrailingConstantSign();
            refreshPreview();
            return;
        }

        if (last == POWER) {
            expression = expression + SUBTRACT;
            refreshPreview();
            return;
        }

        if (last == FACTORIAL) {
            return;
        }

        if (isOperator(last)) {
            if (last == SUBTRACT) {
                if (expression.length() == 1) {
                    expression = "";
                    previewText = "0";
                    return;
                }
                char previous = expression.charAt(expression.length() - 2);
                if (isOperator(previous) || previous == POWER) {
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
        expression = removeTrailingToken(expression);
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
            BigDecimal value = engine.evaluate(candidate, angleMode);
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
            CalculationException.Reason error) {
        restoreState(expression, evaluated, lastValuePlainText, error, angleMode);
    }

    public void restoreState(String expression, boolean evaluated, String lastValuePlainText,
            CalculationException.Reason error, AngleMode angleMode) {
        this.angleMode = angleMode == null ? AngleMode.DEG : angleMode;
        this.expression = expression == null ? "" : expression;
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

        if (isExponentSignContext()) {
            previewText = "";
            return;
        }

        while (true) {
            try {
                previewText = NumberFormatter.format(engine.evaluate(candidate, angleMode));
                return;
            } catch (CalculationException ignored) {
                // An expression that ends mid-entry is expected while typing.
            }

            if (candidate.isEmpty()) {
                previewText = "0";
                return;
            }

            char last = candidate.charAt(candidate.length() - 1);
            if (isOperator(last) || last == DECIMAL || last == OPEN_PARENTHESIS
                    || last == POWER || last == FACTORIAL || last == PERCENT) {
                candidate = candidate.substring(0, candidate.length() - 1);
            } else {
                previewText = "";
                return;
            }
        }
    }

    private void appendMultiplicationIfNeeded() {
        if (expression.isEmpty()) {
            return;
        }
        if (lastChar() == DECIMAL) {
            expression = expression + "0";
        }
        if (isValueEnd(lastChar())) {
            expression = expression + MULTIPLY;
        }
    }

    private void normalizeTrailingDecimal() {
        if (lastChar() == DECIMAL) {
            expression = expression + "0";
        }
    }

    private boolean canEndValue() {
        char last = lastChar();
        return isValueEnd(last) && last != FACTORIAL;
    }

    private String removeTrailingToken(String value) {
        for (String name : FUNCTION_NAMES) {
            String token = name + OPEN_PARENTHESIS;
            if (value.endsWith(token)) {
                return value.substring(0, value.length() - token.length());
            }
        }
        return value.substring(0, value.length() - 1);
    }

    private boolean isExponentSignContext() {
        String marker = String.valueOf(EXPONENT);
        return expression.endsWith(marker)
                || expression.endsWith(marker + ADD)
                || expression.endsWith(marker + SUBTRACT)
                || expression.endsWith(marker + '-');
    }

    private boolean isInsideExponent() {
        int exponentIndex = expression.lastIndexOf(EXPONENT);
        if (exponentIndex < 0) {
            return false;
        }
        for (int i = exponentIndex + 1; i < expression.length(); i++) {
            char current = expression.charAt(i);
            boolean exponentSign = i == exponentIndex + 1 && (isMinus(current) || current == ADD);
            if (isOperator(current) && !exponentSign) {
                return false;
            }
            if (current == OPEN_PARENTHESIS || current == CLOSE_PARENTHESIS
                    || current == PERCENT || current == FACTORIAL
                    || current == PI || current == EULER || current == POWER) {
                return false;
            }
        }
        return exponentIndex > 0
                && (isDigit(expression.charAt(exponentIndex - 1))
                || expression.charAt(exponentIndex - 1) == DECIMAL);
    }

    private void toggleExponentSign() {
        int exponentIndex = expression.lastIndexOf(EXPONENT);
        int signIndex = exponentIndex + 1;
        if (signIndex < expression.length()) {
            char current = expression.charAt(signIndex);
            if (isMinus(current)) {
                expression = expression.substring(0, signIndex) + expression.substring(signIndex + 1);
                return;
            }
            if (current == ADD) {
                expression = expression.substring(0, signIndex) + SUBTRACT
                        + expression.substring(signIndex + 1);
                return;
            }
        }
        expression = expression.substring(0, signIndex) + SUBTRACT + expression.substring(signIndex);
    }

    private void toggleTrailingConstantSign() {
        int constantIndex = expression.length() - 1;
        if (constantIndex > 0 && isUnaryMinusAt(constantIndex - 1)) {
            expression = expression.substring(0, constantIndex - 1) + expression.substring(constantIndex);
            return;
        }
        if (constantIndex == 0) {
            expression = SUBTRACT + expression;
            return;
        }
        char before = expression.charAt(constantIndex - 1);
        if (isOperator(before) || before == OPEN_PARENTHESIS) {
            expression = expression.substring(0, constantIndex) + SUBTRACT
                    + expression.substring(constantIndex);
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
        if (isOperator(before) || before == OPEN_PARENTHESIS || before == POWER) {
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
        return isOperator(previous) || previous == OPEN_PARENTHESIS || previous == POWER;
    }

    private int openParenthesisCount() {
        int count = 0;
        for (int i = 0; i < expression.length(); i++) {
            char current = expression.charAt(i);
            if (current == OPEN_PARENTHESIS) {
                count++;
            } else if (current == CLOSE_PARENTHESIS && count > 0) {
                count--;
            }
        }
        return count;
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

    private static String toExpressionOperand(BigDecimal value) {
        String number = toExpressionNumber(value);
        return value.signum() < 0
                ? OPEN_PARENTHESIS + number + CLOSE_PARENTHESIS
                : number;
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

    private static boolean isFunctionName(String name) {
        for (String function : FUNCTION_NAMES) {
            if (function.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isValueEnd(char value) {
        return isDigit(value) || value == DECIMAL || value == CLOSE_PARENTHESIS
                || value == PERCENT || value == FACTORIAL || value == PI || value == EULER;
    }

    private static boolean isMinus(char value) {
        return value == SUBTRACT || value == '-';
    }

    private static boolean isOperator(char value) {
        return value == ADD || value == SUBTRACT || value == MULTIPLY || value == DIVIDE;
    }

    private static boolean isDigit(char value) {
        return value >= '0' && value <= '9';
    }
}
