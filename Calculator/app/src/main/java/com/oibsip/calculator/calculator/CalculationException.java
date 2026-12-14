package com.oibsip.calculator.calculator;

import java.util.Objects;

/**
 * Represents an expected calculation failure that can be shown to the user.
 */
public class CalculationException extends Exception {

    public enum Reason {
        EMPTY_EXPRESSION,
        SYNTAX_ERROR,
        INVALID_NUMBER,
        DIVIDE_BY_ZERO,
        OVERFLOW,
        UNSUPPORTED_EXPRESSION,
        DOMAIN_ERROR,
        INVALID_FACTORIAL,
        UNKNOWN_FUNCTION,
        INVALID_EXPONENT,
        PRECISION_ERROR
    }

    private final Reason reason;

    public CalculationException(Reason reason) {
        this(reason, null);
    }

    public CalculationException(Reason reason, String detail) {
        super(detail);
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public Reason getReason() {
        return reason;
    }
}
