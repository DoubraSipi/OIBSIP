package com.oibsip.calculator.calculator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Input-contract tests for the scientific additions to {@link CalculatorInputModel}.
 */
public class CalculatorInputModelScientificTest {

    private final CalculatorInputModel model = new CalculatorInputModel();

    @Test
    public void insertsExplicitMultiplicationBeforeFunctionAfterValue() {
        model.inputDigit('2');
        model.insertFunction("sin");

        assertEquals("2×sin(", model.getExpression());
        assertEquals("", model.getPreviewText());

        model.inputDigit('3');
        model.inputDigit('0');
        model.inputCloseParenthesis();

        assertEquals("2×sin(30)", model.getExpression());
        assertEquals("1", model.getPreviewText());
    }

    @Test
    public void doesNotInsertMultiplicationBeforeLeadingFunction() {
        model.insertFunction("sqrt");
        assertEquals("sqrt(", model.getExpression());
        assertEquals("", model.getPreviewText());

        model.inputDigit('8');
        model.inputDigit('1');
        model.inputCloseParenthesis();

        assertEquals("sqrt(81)", model.getExpression());
        assertEquals("9", model.getPreviewText());
    }

    @Test
    public void insertsExplicitMultiplicationBeforeConstants() {
        model.inputDigit('2');
        model.insertConstant(CalculatorInputModel.PI);

        assertEquals("2×π", model.getExpression());
        assertEquals("6.2831853072", model.getPreviewText());

        model.clear();
        model.insertConstant(CalculatorInputModel.EULER);

        assertEquals("e", model.getExpression());
        assertEquals("2.7182818285", model.getPreviewText());
    }

    @Test
    public void insertsExplicitMultiplicationBeforeOpenParenthesis() {
        model.inputDigit('2');
        model.inputOpenParenthesis();

        assertEquals("2×(", model.getExpression());

        model.inputDigit('3');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('4');
        model.inputCloseParenthesis();

        assertEquals("2×(3+4)", model.getExpression());
        assertEquals("14", model.getPreviewText());
    }

    @Test
    public void supportsUnaryMinusInsideParentheses() {
        model.inputOpenParenthesis();
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        model.inputDigit('5');
        model.inputCloseParenthesis();

        assertEquals("(−5)", model.getExpression());
        assertEquals("-5", model.getPreviewText());
    }

    @Test
    public void backspaceRemovesWholeFunctionToken() {
        model.insertFunction("asin");
        assertEquals("asin(", model.getExpression());

        model.backspace();
        assertEquals("", model.getExpression());
        assertEquals("0", model.getPreviewText());

        model.inputDigit('2');
        model.insertFunction("cos");
        assertEquals("2×cos(", model.getExpression());

        model.backspace();
        assertEquals("2×", model.getExpression());
        assertEquals("2", model.getPreviewText());
    }

    @Test
    public void powerAndFactorialEditing() {
        model.inputDigit('2');
        model.inputPower();
        assertEquals("2^", model.getExpression());
        assertEquals("2", model.getPreviewText());

        model.inputDigit('3');
        assertEquals("2^3", model.getExpression());
        assertEquals("8", model.getPreviewText());

        model.inputFactorial();
        assertEquals("2^3!", model.getExpression());
        assertEquals("64", model.getPreviewText());

        model.backspace();
        assertEquals("2^3", model.getExpression());
        assertEquals("8", model.getPreviewText());
    }

    @Test
    public void squareKeyAppendsExponentTwo() {
        model.inputDigit('3');
        model.inputSquare();

        assertEquals("3^2", model.getExpression());
        assertEquals("9", model.getPreviewText());

        model.clear();
        model.inputDigit('3');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputSquare();

        assertEquals("3+", model.getExpression());
    }

    @Test
    public void reciprocalKeyWrapsTrailingNumber() {
        model.inputDigit('5');
        model.insertReciprocal();

        assertEquals("1÷(5)", model.getExpression());
        assertEquals("0.2", model.getPreviewText());

        model.clear();
        model.inputDigit('2');
        model.inputOperator(CalculatorInputModel.ADD);
        model.insertReciprocal();
        assertEquals("2+1÷(", model.getExpression());

        model.clear();
        model.insertReciprocal();
        assertEquals("1÷(", model.getExpression());
    }

    @Test
    public void scientificNotationInsertionAndSignToggling() {
        model.inputDigit('2');
        model.inputScientificNotation();
        assertEquals("2E", model.getExpression());
        assertEquals("", model.getPreviewText());

        model.inputOperator(CalculatorInputModel.SUBTRACT);
        assertEquals("2E−", model.getExpression());
        assertEquals("", model.getPreviewText());

        model.inputDigit('3');
        assertEquals("2E−3", model.getExpression());
        assertEquals("0.002", model.getPreviewText());

        model.toggleSign();
        assertEquals("2E3", model.getExpression());
        assertEquals("2000", model.getPreviewText());

        model.toggleSign();
        assertEquals("2E−3", model.getExpression());
        assertEquals("0.002", model.getPreviewText());
    }

    @Test
    public void backspaceWalksBackThroughScientificNotation() {
        model.inputDigit('2');
        model.inputScientificNotation();
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        model.inputDigit('3');

        model.backspace();
        assertEquals("2E−", model.getExpression());
        assertEquals("", model.getPreviewText());

        model.backspace();
        assertEquals("2E", model.getExpression());
        assertEquals("", model.getPreviewText());

        model.backspace();
        assertEquals("2", model.getExpression());
        assertEquals("2", model.getPreviewText());
    }

    @Test
    public void blocksDecimalPointInsideExponent() {
        model.inputDigit('2');
        model.inputScientificNotation();
        model.inputDigit('3');
        model.inputDecimal();

        assertEquals("2E3", model.getExpression());
    }

    @Test
    public void blocksExponentOutsideANumber() {
        model.inputDigit('2');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputScientificNotation();

        assertEquals("2+", model.getExpression());
    }

    @Test
    public void incompleteExpressionsLeavePreviewBlank() {
        model.insertFunction("sin");
        assertEquals("", model.getPreviewText());

        model.clear();
        model.inputOpenParenthesis();
        model.inputDigit('2');
        assertEquals("(2", model.getExpression());
        assertEquals("", model.getPreviewText());
    }

    @Test
    public void changingAngleModeRefreshesUnevaluatedPreview() {
        model.insertFunction("sin");
        model.inputDigit('3');
        model.inputDigit('0');
        model.inputCloseParenthesis();
        assertEquals("0.5", model.getPreviewText());

        model.setAngleMode(AngleMode.RAD);
        assertEquals(AngleMode.RAD, model.getAngleMode());
        assertEquals("-0.9880316241", model.getPreviewText());
    }

    @Test
    public void defaultsToDegrees() {
        assertEquals(AngleMode.DEG, model.getAngleMode());
    }

    @Test
    public void restoresScientificStateWithAngleMode() {
        model.setAngleMode(AngleMode.RAD);
        model.insertFunction("sin");
        model.insertConstant(CalculatorInputModel.PI);
        model.inputOperator(CalculatorInputModel.DIVIDE);
        model.inputDigit('2');
        model.inputCloseParenthesis();

        assertEquals("sin(π÷2)", model.getExpression());
        assertTrue(model.evaluate());
        assertEquals("1", model.getPreviewText());

        CalculatorInputModel restored = new CalculatorInputModel();
        restored.restoreState(
                model.getExpression(),
                model.isEvaluated(),
                model.getLastValuePlainText(),
                model.getError(),
                model.getAngleMode());

        assertEquals("sin(π÷2)", restored.getExpression());
        assertEquals(AngleMode.RAD, restored.getAngleMode());
        assertEquals("1", restored.getPreviewText());
        assertTrue(restored.isEvaluated());
    }

    @Test
    public void evaluatedResultCanBeRaisedToPower() {
        model.inputDigit('2');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('2');
        assertTrue(model.evaluate());

        model.inputPower();
        assertEquals("4^", model.getExpression());
        assertFalse(model.isEvaluated());

        model.inputDigit('2');
        assertTrue(model.evaluate());
        assertEquals("16", model.getPreviewText());
    }

    @Test
    public void scientificErrorsSurfaceThroughTheModel() {
        model.insertFunction("sqrt");
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        model.inputDigit('1');
        model.inputCloseParenthesis();

        assertFalse(model.evaluate());
        assertEquals(CalculationException.Reason.DOMAIN_ERROR, model.getError());

        model.clear();
        model.inputDigit('3');
        model.inputDecimal();
        model.inputDigit('5');
        model.inputFactorial();

        assertFalse(model.evaluate());
        assertEquals(CalculationException.Reason.INVALID_FACTORIAL, model.getError());
    }

    @Test
    public void successfulEvaluationClearsPreviousScientificError() {
        model.insertFunction("sqrt");
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        model.inputDigit('1');
        model.inputCloseParenthesis();
        model.evaluate();

        model.clear();
        model.inputDigit('9');
        model.inputPower();
        model.inputDigit('0');
        model.inputDecimal();
        model.inputDigit('5');
        model.inputCloseParenthesis();

        assertTrue(model.evaluate());
        assertNull(model.getError());
        assertEquals("3", model.getPreviewText());
    }
}
