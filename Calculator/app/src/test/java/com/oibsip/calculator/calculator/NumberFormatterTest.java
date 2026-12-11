package com.oibsip.calculator.calculator;

import static org.junit.Assert.assertEquals;

import java.math.BigDecimal;

import org.junit.Test;

public class NumberFormatterTest {

    @Test
    public void formatsIntegersWithoutDecimalPoint() {
        assertEquals("0", NumberFormatter.format(BigDecimal.ZERO));
        assertEquals("42", NumberFormatter.format(new BigDecimal("42")));
        assertEquals("-7", NumberFormatter.format(new BigDecimal("-7")));
    }

    @Test
    public void removesTrailingZeros() {
        assertEquals("1.2", NumberFormatter.format(new BigDecimal("1.2000")));
        assertEquals("0.5", NumberFormatter.format(new BigDecimal("0.5000")));
        assertEquals("100", NumberFormatter.format(new BigDecimal("100.00")));
    }

    @Test
    public void formatsSmallAndLargeValuesReadably() {
        assertEquals("0.00000001", NumberFormatter.format(new BigDecimal("0.00000001")));
        assertEquals("123456789012", NumberFormatter.format(new BigDecimal("123456789012")));
    }

    @Test
    public void usesScientificNotationForExtremeValues() {
        String large = NumberFormatter.format(new BigDecimal("1000000000000000"));
        String small = NumberFormatter.format(new BigDecimal("0.0000000001"));

        assertEquals("1E15", large);
        assertEquals("1E-10", small);
    }

    @Test
    public void roundsLongDecimals() {
        assertEquals("0.3333333333", NumberFormatter.format(new BigDecimal("1").divide(new BigDecimal("3"), 20, java.math.RoundingMode.HALF_UP)));
    }
}
