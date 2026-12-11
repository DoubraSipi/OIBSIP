package com.oibsip.calculator.calculator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.math.BigDecimal;

import org.junit.Test;

public class CalculatorEngineTest {

    private final CalculatorEngine engine = new CalculatorEngine();

    @Test
    public void evaluatesBasicArithmetic() throws Exception {
        assertEquals("8", engine.calculate("5+3"));
        assertEquals("6", engine.calculate("10-4"));
        assertEquals("56", engine.calculate("7*8"));
        assertEquals("4", engine.calculate("20/5"));
    }

    @Test
    public void respectsOperatorPrecedence() throws Exception {
        assertEquals("14", engine.calculate("2+3*4"));
        assertEquals("20", engine.calculate("2*3+4*3+2"));
        assertEquals("10", engine.calculate("18-4*2"));
    }

    @Test
    public void handlesDecimals() throws Exception {
        assertEquals("2.5", engine.calculate("10/4"));
        assertEquals("0.3", engine.calculate("0.1+0.2"));
        assertEquals("5.75", engine.calculate("2.25+3.5"));
    }

    @Test
    public void handlesNegativeNumbers() throws Exception {
        assertEquals("3", engine.calculate("-5+8"));
        assertEquals("-8", engine.calculate("-5+-3"));
        assertEquals("15", engine.calculate("-5*-3"));
        assertEquals("-2", engine.calculate("5*-2/5"));
    }

    @Test
    public void handlesPercentages() throws Exception {
        assertEquals("220", engine.calculate("200+10%"));
        assertEquals("180", engine.calculate("200-10%"));
        assertEquals("20", engine.calculate("200*10%"));
        assertEquals("0.5", engine.calculate("50%"));
        assertEquals("2000", engine.calculate("200/10%"));
    }

    @Test
    public void handlesParentheses() throws Exception {
        assertEquals("20", engine.calculate("(2+3)*4"));
        assertEquals("14", engine.calculate("2+(3*4)"));
    }

    @Test
    public void handlesUnaryOperators() throws Exception {
        assertEquals("5", engine.calculate("+5"));
        assertEquals("-5", engine.calculate("-5"));
        assertEquals("5", engine.calculate("--5"));
    }

    @Test
    public void handlesWhitespaceAndDisplaySymbols() throws Exception {
        assertEquals("14", engine.calculate("2 + 3 × 4"));
        assertEquals("2.5", engine.calculate("10 ÷ 4"));
        assertEquals("-2", engine.calculate("5 − 7"));
    }

    @Test
    public void handlesChainedCalculations() throws Exception {
        assertEquals("10", engine.calculate("2+3+5"));
        assertEquals("2", engine.calculate("10-3-5"));
        assertEquals("231", engine.calculate("200+10%+5%"));
    }

    @Test
    public void satisfiesProductAcceptanceExamples() throws Exception {
        assertEquals("8", engine.calculate("5 + 3"));
        assertEquals("6", engine.calculate("10 − 4"));
        assertEquals("56", engine.calculate("7 × 8"));
        assertEquals("4", engine.calculate("20 ÷ 5"));
        assertEquals("14", engine.calculate("2 + 3 × 4"));
        assertEquals("2.5", engine.calculate("10 ÷ 4"));
        assertEquals("3", engine.calculate("−5 + 8"));
        assertEquals("220", engine.calculate("200 + 10%"));
        assertEquals("180", engine.calculate("200 − 10%"));
        assertEquals("20", engine.calculate("200 × 10%"));
    }

    @Test
    public void evaluatesLongChainedExpression() throws Exception {
        assertEquals("85",
                engine.calculate("(1+2+3+4+5+6+7+8+9+10)*2-100/4"));
        assertEquals("55", engine.calculate("1+2+3+4+5+6+7+8+9+10"));
    }

    @Test
    public void rejectsDivisionByZero() {
        CalculationException ex = assertThrows(CalculationException.class,
                () -> engine.evaluate("10/0"));
        assertEquals(CalculationException.Reason.DIVIDE_BY_ZERO, ex.getReason());
    }

    @Test
    public void rejectsEmptyExpression() {
        CalculationException ex = assertThrows(CalculationException.class,
                () -> engine.evaluate(""));
        assertEquals(CalculationException.Reason.EMPTY_EXPRESSION, ex.getReason());

        CalculationException whitespace = assertThrows(CalculationException.class,
                () -> engine.evaluate("   "));
        assertEquals(CalculationException.Reason.EMPTY_EXPRESSION, whitespace.getReason());
    }

    @Test
    public void rejectsMalformedExpressions() {
        assertReason("5+", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("*5", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("5*/3", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("(2+3", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("2+3)", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("1..2", CalculationException.Reason.INVALID_NUMBER);
        assertReason(".", CalculationException.Reason.INVALID_NUMBER);
        assertReason("abc", CalculationException.Reason.SYNTAX_ERROR);
    }

    @Test
    public void rejectsInvalidDecimalInput() {
        assertReason("1.2.3", CalculationException.Reason.INVALID_NUMBER);
    }

    @Test
    public void rejectsExcessivelyLargeValues() {
        StringBuilder hugeInteger = new StringBuilder("1");
        for (int i = 0; i < 1001; i++) {
            hugeInteger.append('0');
        }
        assertReason(hugeInteger.toString(), CalculationException.Reason.OVERFLOW);

        StringBuilder tinyValue = new StringBuilder("0.");
        for (int i = 0; i < 1001; i++) {
            tinyValue.append('0');
        }
        tinyValue.append('1');
        assertReason(tinyValue.toString(), CalculationException.Reason.OVERFLOW);
    }

    @Test
    public void formatsResultsWithoutTrailingZeros() throws Exception {
        assertEquals("1.2", engine.calculate("1.10+0.10"));
        assertEquals("0", engine.calculate("0.1+0.2-0.3"));
        assertEquals("100", engine.calculate("50+50"));
    }

    private void assertReason(String expression, CalculationException.Reason reason) {
        CalculationException ex = assertThrows(CalculationException.class,
                () -> engine.evaluate(expression));
        assertEquals(reason, ex.getReason());
    }
}
