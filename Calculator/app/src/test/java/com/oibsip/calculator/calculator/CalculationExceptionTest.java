package com.oibsip.calculator.calculator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class CalculationExceptionTest {

    @Test
    public void retainsReasonAndOptionalDetail() {
        CalculationException exception = new CalculationException(
                CalculationException.Reason.DIVIDE_BY_ZERO,
                "Cannot divide by zero");

        assertEquals(CalculationException.Reason.DIVIDE_BY_ZERO, exception.getReason());
        assertEquals("Cannot divide by zero", exception.getMessage());
    }

    @Test
    public void detailIsOptional() {
        CalculationException exception = new CalculationException(
                CalculationException.Reason.EMPTY_EXPRESSION);

        assertEquals(CalculationException.Reason.EMPTY_EXPRESSION, exception.getReason());
        assertNull(exception.getMessage());
    }
}
