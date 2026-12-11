package com.oibsip.calculator.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Parses and evaluates calculator expressions.
 *
 * <p>Supported: numbers, decimal points, +, -, ×, ÷, *, /, %, parentheses, unary +/-, and whitespace.
 * Multiplication/division are evaluated before addition/subtraction.
 *
 * <p>Percentage semantics:
 * <ul>
 *   <li>{@code A + B%} = {@code A + (A * B / 100)}</li>
 *   <li>{@code A - B%} = {@code A - (A * B / 100)}</li>
 *   <li>{@code A * B%} = {@code A * (B / 100)}</li>
 *   <li>{@code A / B%} = {@code A / (B / 100)}</li>
 *   <li>{@code B%} (standalone / unary context) = {@code B / 100}</li>
 * </ul>
 *
 * <p>A compound right-hand term such as {@code 10% * 2} is evaluated normally
 * (as {@code 0.1 * 2}) rather than as an additive percentage.
 */
public final class ExpressionParser {

    private static final MathContext DIVISION_CONTEXT = new MathContext(20, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_MAGNITUDE = new BigDecimal("1E1000");
    private static final int MAX_SCALE = 1000;

    private final String input;
    private int index;

    public ExpressionParser(String input) {
        this.input = input == null ? "" : input;
        this.index = 0;
    }

    public BigDecimal parse() throws CalculationException {
        skipWhitespace();
        if (isEnd()) {
            throw new CalculationException(CalculationException.Reason.EMPTY_EXPRESSION,
                    "Expression is empty");
        }
        BigDecimal value = parseExpression();
        skipWhitespace();
        if (!isEnd()) {
            throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                    "Unexpected character: " + peek());
        }
        checkMagnitude(value);
        return value;
    }

    private BigDecimal parseExpression() throws CalculationException {
        BigDecimal value = parseTerm().getValue();
        while (true) {
            skipWhitespace();
            if (match('+')) {
                TermResult right = parseTerm();
                value = value.add(resolveAdditiveRight(value, right));
            } else if (match('-') || match('\u2212')) {
                TermResult right = parseTerm();
                value = value.subtract(resolveAdditiveRight(value, right));
            } else {
                return value;
            }
        }
    }

    /**
     * Applies additive percentage semantics when the right-hand term is a simple percentage,
     * for example {@code 200 + 10%} becomes {@code 200 + 200*10/100}.
     */
    private BigDecimal resolveAdditiveRight(BigDecimal left, TermResult right) {
        if (right.isSimplePercentage()) {
            return left.multiply(right.getRawPercentValue())
                    .divide(ONE_HUNDRED, DIVISION_CONTEXT);
        }
        return right.getValue();
    }

    private TermResult parseTerm() throws CalculationException {
        FactorResult first = parseFactor();
        BigDecimal value = first.getValue();
        boolean hasMultiplicativeOperator = false;

        while (true) {
            skipWhitespace();
            if (match('*') || match('\u00D7')) {
                value = value.multiply(parseFactor().getValue());
                hasMultiplicativeOperator = true;
            } else if (match('/') || match('\u00F7')) {
                value = divide(value, parseFactor().getValue());
                hasMultiplicativeOperator = true;
            } else {
                break;
            }
        }

        boolean simplePercentage = !hasMultiplicativeOperator && first.isPercentage();
        return new TermResult(
                value,
                simplePercentage,
                simplePercentage ? first.getRawPercentValue() : BigDecimal.ZERO);
    }

    private FactorResult parseFactor() throws CalculationException {
        BigDecimal value = parseUnary();
        skipWhitespace();
        if (match('%')) {
            BigDecimal rawPercentValue = value;
            value = value.divide(ONE_HUNDRED, DIVISION_CONTEXT);
            skipWhitespace();
            if (peek() == '%') {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Unexpected percent sign");
            }
            return new FactorResult(value, true, rawPercentValue);
        }
        return new FactorResult(value, false, BigDecimal.ZERO);
    }

    private BigDecimal parseUnary() throws CalculationException {
        skipWhitespace();
        if (match('+')) {
            return parseUnary();
        }
        if (match('-') || match('\u2212')) {
            return parseUnary().negate();
        }
        return parsePrimary();
    }

    private BigDecimal parsePrimary() throws CalculationException {
        skipWhitespace();
        if (isEnd()) {
            throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                    "Expected a number");
        }

        if (match('(')) {
            BigDecimal value = parseExpression();
            skipWhitespace();
            if (!match(')')) {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Missing closing parenthesis");
            }
            return value;
        }

        if (isDigit(peek()) || peek() == '.') {
            return parseNumber();
        }

        throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                "Unexpected character: " + peek());
    }

    private BigDecimal parseNumber() throws CalculationException {
        int start = index;
        boolean hasDecimalPoint = false;
        boolean hasDigit = false;

        while (!isEnd()) {
            char c = peek();
            if (isDigit(c)) {
                hasDigit = true;
                index++;
            } else if (c == '.') {
                if (hasDecimalPoint) {
                    throw new CalculationException(CalculationException.Reason.INVALID_NUMBER,
                            "Invalid number format");
                }
                hasDecimalPoint = true;
                index++;
            } else {
                break;
            }
        }

        if (!hasDigit) {
            throw new CalculationException(CalculationException.Reason.INVALID_NUMBER,
                    "Invalid number format");
        }

        String number = input.substring(start, index);
        try {
            return new BigDecimal(number);
        } catch (NumberFormatException e) {
            throw new CalculationException(CalculationException.Reason.INVALID_NUMBER,
                    "Invalid number format");
        }
    }

    private BigDecimal divide(BigDecimal numerator, BigDecimal denominator) throws CalculationException {
        if (denominator.compareTo(BigDecimal.ZERO) == 0) {
            throw new CalculationException(CalculationException.Reason.DIVIDE_BY_ZERO,
                    "Cannot divide by zero");
        }
        BigDecimal result;
        try {
            result = numerator.divide(denominator, DIVISION_CONTEXT);
        } catch (ArithmeticException e) {
            result = numerator.divide(denominator, 16, RoundingMode.HALF_UP);
        }
        checkMagnitude(result);
        return result;
    }

    private static void checkMagnitude(BigDecimal value) throws CalculationException {
        if (value == null) {
            return;
        }
        if (value.scale() > MAX_SCALE || value.abs().compareTo(MAX_MAGNITUDE) > 0) {
            throw new CalculationException(CalculationException.Reason.OVERFLOW,
                    "Result magnitude is unsupported");
        }
    }

    private void skipWhitespace() {
        while (!isEnd() && Character.isWhitespace(input.charAt(index))) {
            index++;
        }
    }

    private boolean match(char expected) {
        if (!isEnd() && input.charAt(index) == expected) {
            index++;
            return true;
        }
        return false;
    }

    private char peek() {
        return isEnd() ? '\0' : input.charAt(index);
    }

    private boolean isEnd() {
        return index >= input.length();
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private static final class TermResult {
        private final BigDecimal value;
        private final boolean simplePercentage;
        private final BigDecimal rawPercentValue;

        private TermResult(BigDecimal value, boolean simplePercentage, BigDecimal rawPercentValue) {
            this.value = value;
            this.simplePercentage = simplePercentage;
            this.rawPercentValue = rawPercentValue;
        }

        private BigDecimal getValue() {
            return value;
        }

        private boolean isSimplePercentage() {
            return simplePercentage;
        }

        private BigDecimal getRawPercentValue() {
            return rawPercentValue;
        }
    }

    private static final class FactorResult {
        private final BigDecimal value;
        private final boolean percentage;
        private final BigDecimal rawPercentValue;

        private FactorResult(BigDecimal value, boolean percentage, BigDecimal rawPercentValue) {
            this.value = value;
            this.percentage = percentage;
            this.rawPercentValue = rawPercentValue;
        }

        private BigDecimal getValue() {
            return value;
        }

        private boolean isPercentage() {
            return percentage;
        }

        private BigDecimal getRawPercentValue() {
            return rawPercentValue;
        }
    }
}
