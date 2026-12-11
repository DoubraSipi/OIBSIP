package com.oibsip.calculator.calculator;

import java.math.BigDecimal;

/**
 * Evaluates calculator expressions and formats results.
 */
public final class CalculatorEngine {

    public BigDecimal evaluate(String expression) throws CalculationException {
        BigDecimal value = new ExpressionParser(expression).parse();
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return value;
    }

    public String calculate(String expression) throws CalculationException {
        return NumberFormatter.format(evaluate(expression));
    }
}
