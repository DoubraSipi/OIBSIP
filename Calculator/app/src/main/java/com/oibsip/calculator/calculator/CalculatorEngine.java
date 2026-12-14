package com.oibsip.calculator.calculator;

import java.math.BigDecimal;

/**
 * Evaluates calculator expressions and formats results.
 */
public final class CalculatorEngine {

    public BigDecimal evaluate(String expression) throws CalculationException {
        return evaluate(expression, AngleMode.DEG);
    }

    public BigDecimal evaluate(String expression, AngleMode angleMode) throws CalculationException {
        BigDecimal value = new ExpressionParser(expression, angleMode).parse();
        if (value.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO;
        }
        return value;
    }

    public String calculate(String expression) throws CalculationException {
        return calculate(expression, AngleMode.DEG);
    }

    public String calculate(String expression, AngleMode angleMode) throws CalculationException {
        return NumberFormatter.format(evaluate(expression, angleMode));
    }
}
