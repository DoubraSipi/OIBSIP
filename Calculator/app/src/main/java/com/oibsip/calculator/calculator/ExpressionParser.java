package com.oibsip.calculator.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/**
 * Parses and evaluates calculator expressions.
 *
 * <p>Supported: numbers, decimal points, scientific notation ({@code E}), +, -, ×, ÷, *, /, %, ^,
 * !, parentheses, unary +/-, the functions {@code sin cos tan asin acos atan sqrt log ln} and the
 * constants {@code π} / {@code pi} / {@code e}.
 *
 * <p>Precedence, highest to lowest: functions/constants and parentheses, factorial, right-associative
 * exponentiation, unary signs, percentage, multiplication/division, addition/subtraction.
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
 *
 * <p>Implicit multiplication is intentionally not supported: {@code 2π} and {@code 2(3+4)} are
 * syntax errors, while {@code 2 × π} and {@code 2 × (3+4)} are valid.
 *
 * <p>Basic arithmetic stays in {@link BigDecimal}. Scientific functions convert to {@code double}
 * and the result is rounded to 15 significant digits so binary artefacts such as
 * {@code 0.49999999999999994} display as {@code 0.5}.
 */
public final class ExpressionParser {

    private static final MathContext DIVISION_CONTEXT = new MathContext(20, RoundingMode.HALF_UP);
    private static final MathContext FUNCTION_CONTEXT = new MathContext(15, RoundingMode.HALF_UP);
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100");
    private static final BigDecimal MAX_MAGNITUDE = new BigDecimal("1E1000");
    private static final BigDecimal PI = new BigDecimal("3.14159265358979323846");
    private static final BigDecimal EULER = new BigDecimal("2.71828182845904523536");
    private static final int MAX_SCALE = 1000;
    private static final int MAX_FACTORIAL = 170;
    private static final int MAX_EXPONENT_MAGNITUDE = 1000;
    private static final int MAX_EXACT_POWER_EXPONENT = 999;
    private static final double TAN_SINGULARITY_TOLERANCE = 1e-12;
    private static final double TRIG_NEAR_ZERO_TOLERANCE = 1e-15;

    private final String input;
    private final AngleMode angleMode;
    private int index;

    public ExpressionParser(String input) {
        this(input, AngleMode.DEG);
    }

    public ExpressionParser(String input, AngleMode angleMode) {
        this.input = input == null ? "" : input;
        this.angleMode = angleMode == null ? AngleMode.DEG : angleMode;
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
        return normalizeZero(value);
    }

    private BigDecimal parseExpression() throws CalculationException {
        BigDecimal value = parseTerm().getValue();
        while (true) {
            skipWhitespace();
            if (match('+')) {
                value = value.add(resolveAdditiveRight(value, parseTerm()));
            } else if (match('-') || match('\u2212')) {
                value = value.subtract(resolveAdditiveRight(value, parseTerm()));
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
        PercentageResult first = parsePercentage();
        BigDecimal value = first.getValue();
        boolean hasMultiplicativeOperator = false;

        while (true) {
            skipWhitespace();
            if (match('*') || match('\u00D7')) {
                value = value.multiply(parsePercentage().getValue());
                hasMultiplicativeOperator = true;
            } else if (match('/') || match('\u00F7')) {
                value = divide(value, parsePercentage().getValue());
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

    private PercentageResult parsePercentage() throws CalculationException {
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
            return new PercentageResult(value, true, rawPercentValue);
        }
        return new PercentageResult(value, false, BigDecimal.ZERO);
    }

    private BigDecimal parseUnary() throws CalculationException {
        skipWhitespace();
        if (match('+')) {
            return parseUnary();
        }
        if (match('-') || match('\u2212')) {
            return parseUnary().negate();
        }
        return parsePower();
    }

    private BigDecimal parsePower() throws CalculationException {
        BigDecimal base = parsePostfix();
        skipWhitespace();
        if (match('^')) {
            BigDecimal exponent = parseUnary();
            return power(base, exponent);
        }
        return base;
    }

    private BigDecimal parsePostfix() throws CalculationException {
        BigDecimal value = parsePrimary();
        skipWhitespace();
        if (match('!')) {
            skipWhitespace();
            if (peek() == '!') {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Unexpected factorial");
            }
            return factorial(value);
        }
        return value;
    }

    private BigDecimal parsePrimary() throws CalculationException {
        skipWhitespace();
        if (isEnd()) {
            throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                    "Expected a number");
        }

        char current = peek();
        if (match('(')) {
            BigDecimal value = parseExpression();
            skipWhitespace();
            if (!match(')')) {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Missing closing parenthesis");
            }
            return value;
        }

        if (isDigit(current) || current == '.') {
            return parseNumber();
        }

        if (current == 'π') {
            index++;
            return PI;
        }

        if (Character.isLetter(current)) {
            return parseIdentifier();
        }

        throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                "Unexpected character: " + current);
    }

    private BigDecimal parseIdentifier() throws CalculationException {
        int start = index;
        while (!isEnd() && Character.isLetter(input.charAt(index))) {
            index++;
        }
        String name = input.substring(start, index);

        if ("pi".equals(name)) {
            return PI;
        }
        if ("e".equals(name)) {
            return EULER;
        }

        if (isFunction(name)) {
            skipWhitespace();
            if (!match('(')) {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Expected '(' after " + name);
            }
            skipWhitespace();
            if (peek() == ')') {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Expected an argument");
            }
            BigDecimal argument = parseExpression();
            skipWhitespace();
            if (!match(')')) {
                throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                        "Missing closing parenthesis");
            }
            return applyFunction(name, argument);
        }

        skipWhitespace();
        if (!isEnd() && peek() == '(') {
            throw new CalculationException(CalculationException.Reason.UNKNOWN_FUNCTION,
                    "Unknown function: " + name);
        }
        throw new CalculationException(CalculationException.Reason.SYNTAX_ERROR,
                "Unexpected identifier: " + name);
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

        if (!isEnd() && peek() == 'E') {
            index++;
            if (!isEnd() && (peek() == '+' || peek() == '-' || peek() == '\u2212')) {
                index++;
            }
            int exponentStart = index;
            while (!isEnd() && isDigit(peek())) {
                index++;
            }
            if (index == exponentStart) {
                throw new CalculationException(CalculationException.Reason.INVALID_NUMBER,
                        "Invalid exponent");
            }
            if (!isEnd() && peek() == '.') {
                throw new CalculationException(CalculationException.Reason.INVALID_NUMBER,
                        "Invalid exponent");
            }
            validateExponent(exponentStart, index);
        }

        String number = input.substring(start, index).replace('\u2212', '-');
        try {
            return new BigDecimal(number);
        } catch (NumberFormatException e) {
            throw new CalculationException(CalculationException.Reason.INVALID_NUMBER,
                    "Invalid number format");
        }
    }

    private void validateExponent(int start, int end) throws CalculationException {
        String text = input.substring(start, end);
        try {
            int exponent = Integer.parseInt(text);
            if (Math.abs(exponent) > MAX_EXPONENT_MAGNITUDE) {
                throw new CalculationException(CalculationException.Reason.OVERFLOW,
                        "Exponent is too large");
            }
        } catch (NumberFormatException e) {
            throw new CalculationException(CalculationException.Reason.OVERFLOW,
                    "Exponent is too large");
        }
    }

    private BigDecimal power(BigDecimal base, BigDecimal exponent) throws CalculationException {
        BigDecimal strippedExponent = exponent.stripTrailingZeros();
        boolean zeroBase = base.compareTo(BigDecimal.ZERO) == 0;

        if (zeroBase) {
            if (strippedExponent.signum() < 0) {
                throw new CalculationException(CalculationException.Reason.DIVIDE_BY_ZERO,
                        "Cannot divide by zero");
            }
            return strippedExponent.signum() == 0 ? BigDecimal.ONE : BigDecimal.ZERO;
        }

        if (strippedExponent.scale() <= 0) {
            try {
                int integerExponent = strippedExponent.intValueExact();
                if (integerExponent >= -MAX_EXACT_POWER_EXPONENT
                        && integerExponent <= MAX_EXACT_POWER_EXPONENT) {
                    BigDecimal result = integerExponent >= 0
                            ? base.pow(integerExponent)
                            : BigDecimal.ONE.divide(base.pow(-integerExponent), DIVISION_CONTEXT);
                    checkMagnitude(result);
                    return normalizeZero(result);
                }
            } catch (ArithmeticException ignored) {
                // The exponent does not fit in an int; fall back to double arithmetic.
            }
        }

        double result = Math.pow(base.doubleValue(), exponent.doubleValue());
        if (Double.isNaN(result)) {
            throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                    "Result is not a real number");
        }
        if (Double.isInfinite(result)) {
            throw new CalculationException(CalculationException.Reason.OVERFLOW,
                    "Result magnitude is unsupported");
        }
        BigDecimal decimal = clean(result);
        checkMagnitude(decimal);
        return decimal;
    }

    private BigDecimal factorial(BigDecimal argument) throws CalculationException {
        BigDecimal value = argument.stripTrailingZeros();
        if (value.scale() > 0 || value.signum() < 0) {
            throw new CalculationException(CalculationException.Reason.INVALID_FACTORIAL,
                    "Factorial requires a non-negative integer");
        }
        if (value.compareTo(BigDecimal.valueOf(MAX_FACTORIAL)) > 0) {
            throw new CalculationException(CalculationException.Reason.OVERFLOW,
                    "Factorial is too large");
        }

        int limit = value.intValueExact();
        BigDecimal result = BigDecimal.ONE;
        for (int i = 2; i <= limit; i++) {
            result = result.multiply(BigDecimal.valueOf(i));
        }
        return result;
    }

    private BigDecimal applyFunction(String name, BigDecimal argument) throws CalculationException {
        switch (name) {
            case "sin":
                return trigResult(Math.sin(toRadians(argument)));
            case "cos":
                return trigResult(Math.cos(toRadians(argument)));
            case "tan": {
                double radians = toRadians(argument);
                if (Math.abs(Math.cos(radians)) < TAN_SINGULARITY_TOLERANCE) {
                    throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                            "Tangent is undefined at this angle");
                }
                return trigResult(Math.tan(radians));
            }
            case "asin": {
                double value = argument.doubleValue();
                requireUnitInterval(value);
                return numericResult(toAngle(Math.asin(value)));
            }
            case "acos": {
                double value = argument.doubleValue();
                requireUnitInterval(value);
                return numericResult(toAngle(Math.acos(value)));
            }
            case "atan":
                return numericResult(toAngle(Math.atan(argument.doubleValue())));
            case "sqrt":
                if (argument.compareTo(BigDecimal.ZERO) < 0) {
                    throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                            "Square root of a negative number");
                }
                return numericResult(Math.sqrt(argument.doubleValue()));
            case "log":
                if (argument.signum() <= 0) {
                    throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                            "Logarithm is undefined for this value");
                }
                return numericResult(Math.log10(argument.doubleValue()));
            case "ln":
                if (argument.signum() <= 0) {
                    throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                            "Natural logarithm is undefined for this value");
                }
                return numericResult(Math.log(argument.doubleValue()));
            default:
                throw new CalculationException(CalculationException.Reason.UNKNOWN_FUNCTION,
                        "Unknown function: " + name);
        }
    }

    private static void requireUnitInterval(double value) throws CalculationException {
        if (value < -1d || value > 1d) {
            throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                    "Inverse trigonometric argument is outside [-1, 1]");
        }
    }

    private double toRadians(BigDecimal value) {
        return angleMode == AngleMode.DEG ? Math.toRadians(value.doubleValue()) : value.doubleValue();
    }

    private double toAngle(double radians) {
        return angleMode == AngleMode.DEG ? Math.toDegrees(radians) : radians;
    }

    private static BigDecimal trigResult(double value) throws CalculationException {
        if (Double.isNaN(value)) {
            throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                    "Result is not a real number");
        }
        if (Double.isInfinite(value)) {
            throw new CalculationException(CalculationException.Reason.PRECISION_ERROR,
                    "Result is out of range");
        }
        if (Math.abs(value) < TRIG_NEAR_ZERO_TOLERANCE) {
            return BigDecimal.ZERO;
        }
        return clean(value);
    }

    private static BigDecimal numericResult(double value) throws CalculationException {
        if (Double.isNaN(value)) {
            throw new CalculationException(CalculationException.Reason.DOMAIN_ERROR,
                    "Result is not a real number");
        }
        if (Double.isInfinite(value)) {
            throw new CalculationException(CalculationException.Reason.PRECISION_ERROR,
                    "Result is out of range");
        }
        return clean(value);
    }

    private static BigDecimal clean(double value) {
        BigDecimal decimal = BigDecimal.valueOf(value).round(FUNCTION_CONTEXT);
        return normalizeZero(decimal);
    }

    private static BigDecimal normalizeZero(BigDecimal value) {
        return value.compareTo(BigDecimal.ZERO) == 0 ? BigDecimal.ZERO : value;
    }

    private static boolean isFunction(String name) {
        switch (name) {
            case "sin":
            case "cos":
            case "tan":
            case "asin":
            case "acos":
            case "atan":
            case "sqrt":
            case "log":
            case "ln":
                return true;
            default:
                return false;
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

    private static final class PercentageResult {
        private final BigDecimal value;
        private final boolean percentage;
        private final BigDecimal rawPercentValue;

        private PercentageResult(BigDecimal value, boolean percentage, BigDecimal rawPercentValue) {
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
