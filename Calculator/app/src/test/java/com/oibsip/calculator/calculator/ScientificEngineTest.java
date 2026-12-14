package com.oibsip.calculator.calculator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import org.junit.Test;

/**
 * Regression and acceptance tests for the scientific extension of the calculation engine.
 */
public class ScientificEngineTest {

    private final CalculatorEngine engine = new CalculatorEngine();

    @Test
    public void evaluatesTrigonometryInDegrees() throws Exception {
        assertCalc("sin(0)", "0");
        assertCalc("sin(30)", "0.5");
        assertCalc("cos(0)", "1");
        assertCalc("cos(60)", "0.5");
        assertCalc("tan(45)", "1");
        assertCalc("sin(90)", "1");
        assertCalc("cos(90)", "0");
        assertCalc("sin(30+60)", "1");
        assertCalc("2+sin(30)\u00D74", "4");
        assertCalc("-sin(30)", "-0.5");
    }

    @Test
    public void evaluatesTrigonometryInRadians() throws Exception {
        assertCalc("sin(\u03C0\u00F76)", AngleMode.RAD, "0.5");
        assertCalc("cos(\u03C0)", AngleMode.RAD, "-1");
        assertCalc("tan(\u03C0\u00F74)", AngleMode.RAD, "1");
        assertCalc("sin(\u03C0)", AngleMode.RAD, "0");
        assertCalc("sin(\u03C0\u00F72)", AngleMode.RAD, "1");
    }

    @Test
    public void rejectsTangentSingularities() {
        assertReason("tan(90)", AngleMode.DEG, CalculationException.Reason.DOMAIN_ERROR);
        assertReason("tan(270)", AngleMode.DEG, CalculationException.Reason.DOMAIN_ERROR);
        assertReason("tan(\u03C0\u00F72)", AngleMode.RAD, CalculationException.Reason.DOMAIN_ERROR);
    }

    @Test
    public void evaluatesInverseTrigonometry() throws Exception {
        assertCalc("asin(0.5)", AngleMode.DEG, "30");
        assertCalc("asin(0.5)", AngleMode.RAD, "0.5235987756");
        assertCalc("acos(1)", AngleMode.DEG, "0");
        assertCalc("acos(0)", AngleMode.DEG, "90");
        assertCalc("atan(1)", AngleMode.DEG, "45");
        assertCalc("atan(1)", AngleMode.RAD, "0.7853981634");
    }

    @Test
    public void rejectsInverseTrigonometryOutsideDomain() {
        assertReason("asin(2)", CalculationException.Reason.DOMAIN_ERROR);
        assertReason("acos(-2)", CalculationException.Reason.DOMAIN_ERROR);
        assertReason("asin(-1.0001)", CalculationException.Reason.DOMAIN_ERROR);
    }

    @Test
    public void evaluatesPowersAndRoots() throws Exception {
        assertCalc("2^3", "8");
        assertCalc("2^0", "1");
        assertCalc("2^10", "1024");
        assertCalc("9^0.5", "3");
        assertCalc("2^-2", "0.25");
        assertCalc("2^3^2", "512");
        assertCalc("-2^2", "-4");
        assertCalc("(-2)^2", "4");
        assertCalc("2^0.5", "1.4142135624");
        assertCalc("0^0", "1");
        assertCalc("sqrt(81)", "9");
        assertCalc("sqrt(0)", "0");
    }

    @Test
    public void rejectsInvalidPowersAndRoots() {
        assertReason("0^-1", CalculationException.Reason.DIVIDE_BY_ZERO);
        assertReason("(-8)^0.5", CalculationException.Reason.DOMAIN_ERROR);
        assertReason("sqrt(-1)", CalculationException.Reason.DOMAIN_ERROR);
    }

    @Test
    public void evaluatesLogarithmsAndConstants() throws Exception {
        assertCalc("log(100)", "2");
        assertCalc("log(1000)", "3");
        assertCalc("ln(e)", "1");
        assertCalc("ln(1)", "0");
        assertCalc("\u03C0", "3.1415926536");
        assertCalc("2\u00D7\u03C0", "6.2831853072");
        assertCalc("e^1", "2.7182818285");
        assertCalc("sin(pi\u00F72)", AngleMode.RAD, "1");
    }

    @Test
    public void rejectsInvalidLogarithmArguments() {
        assertReason("log(0)", CalculationException.Reason.DOMAIN_ERROR);
        assertReason("log(-1)", CalculationException.Reason.DOMAIN_ERROR);
        assertReason("ln(0)", CalculationException.Reason.DOMAIN_ERROR);
        assertReason("ln(-1)", CalculationException.Reason.DOMAIN_ERROR);
    }

    @Test
    public void evaluatesFactorials() throws Exception {
        assertCalc("0!", "1");
        assertCalc("1!", "1");
        assertCalc("5!", "120");
        assertCalc("10!", "3628800");
        assertCalc("(2+3)!", "120");
    }

    @Test
    public void rejectsInvalidFactorials() {
        assertReason("3.5!", CalculationException.Reason.INVALID_FACTORIAL);
        assertReason("(-1)!", CalculationException.Reason.INVALID_FACTORIAL);
        assertReason("(1\u00F73)!", CalculationException.Reason.INVALID_FACTORIAL);
        assertReason("171!", CalculationException.Reason.OVERFLOW);
        assertReason("3!!", CalculationException.Reason.SYNTAX_ERROR);
    }

    @Test
    public void evaluatesScientificNotation() throws Exception {
        assertCalc("1E3", "1000");
        assertCalc("2.5E4", "25000");
        assertCalc("1E\u22123", "0.001");
        assertCalc("1E+3", "1000");
        assertCalc("1E3+2", "1002");
    }

    @Test
    public void rejectsMalformedScientificNotation() {
        assertReason("1E1001", CalculationException.Reason.OVERFLOW);
        assertReason("1E-1001", CalculationException.Reason.OVERFLOW);
        assertReason("2E", CalculationException.Reason.INVALID_NUMBER);
        assertReason("1E\u2212", CalculationException.Reason.INVALID_NUMBER);
        assertReason("1E2.5", CalculationException.Reason.INVALID_NUMBER);
    }

    @Test
    public void respectsMixedPrecedence() throws Exception {
        assertCalc("2^3!", "64");
        assertCalc("3!^2", "36");
        assertCalc("sqrt(25)+log(100)", "7");
        assertCalc("(2+3)\u00D74", "20");
        assertCalc("sin(30)+cos(60)", "1");
        assertCalc("2^3\u00D72", "16");
    }

    @Test
    public void preservesPercentageSemantics() throws Exception {
        assertCalc("200+10%", "220");
        assertCalc("200\u221210%", "180");
        assertCalc("200\u00D710%", "20");
        assertCalc("200\u00F710%", "2000");
        assertCalc("200+(10%)", "200.1");
        assertCalc("200+10%\u00D72", "200.2");
        assertCalc("10%\u00D72", "0.2");
        assertCalc("sin(30)%", "0.005");
        assertCalc("5!%", "1.2");
        assertCalc("2^3%", "0.08");
        assertCalc("200+sin(30)%", "201");
    }

    @Test
    public void rejectsImplicitMultiplicationAndUnknownTokens() {
        assertReason("2\u03C0", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("2(3+4)", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("sin 30", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("sin(30)(2)", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("2e", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("50%^2", CalculationException.Reason.SYNTAX_ERROR);
        assertReason("foo(2)", CalculationException.Reason.UNKNOWN_FUNCTION);
        assertReason("abc", CalculationException.Reason.SYNTAX_ERROR);
    }

    @Test
    public void defaultAngleModeIsDegrees() throws Exception {
        assertEquals("0.5", engine.calculate("sin(30)"));
        assertEquals("0.5", engine.calculate("sin(30)", AngleMode.DEG));
        assertEquals("1", engine.calculate("sin(\u03C0\u00F72)", AngleMode.RAD));
    }

    private void assertCalc(String expression, String expected) throws Exception {
        assertEquals(expected, engine.calculate(expression));
    }

    private void assertCalc(String expression, AngleMode mode, String expected) throws Exception {
        assertEquals(expected, engine.calculate(expression, mode));
    }

    private void assertReason(String expression, CalculationException.Reason reason) {
        assertReason(expression, AngleMode.DEG, reason);
    }

    private void assertReason(String expression, AngleMode mode, CalculationException.Reason reason) {
        CalculationException ex = assertThrows(CalculationException.class,
                () -> engine.evaluate(expression, mode));
        assertEquals(reason, ex.getReason());
    }
}
