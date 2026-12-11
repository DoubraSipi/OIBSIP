package com.oibsip.calculator.calculator;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CalculatorInputModelTest {

    private final CalculatorInputModel model = new CalculatorInputModel();

    @Test
    public void appendsMultiDigitNumbers() {
        model.inputDigit('1');
        model.inputDigit('2');
        model.inputDigit('3');

        assertEquals("123", model.getExpression());
        assertEquals("123", model.getPreviewText());
        assertFalse(model.isEvaluated());
    }

    @Test
    public void avoidsRedundantLeadingZeros() {
        model.inputDigit('0');
        model.inputDigit('0');
        assertEquals("0", model.getExpression());

        model.inputDigit('5');
        assertEquals("5", model.getExpression());

        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('0');
        model.inputDigit('7');
        assertEquals("5+7", model.getExpression());
    }

    @Test
    public void preventsMultipleDecimalPointsInOneNumber() {
        model.inputDigit('1');
        model.inputDecimal();
        model.inputDigit('2');
        model.inputDecimal();
        model.inputDigit('3');

        assertEquals("1.23", model.getExpression());

        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('4');
        model.inputDecimal();
        model.inputDecimal();
        model.inputDigit('5');

        assertEquals("1.23+4.5", model.getExpression());
    }

    @Test
    public void startsDecimalNumbersWithLeadingZero() {
        model.inputDecimal();
        assertEquals("0.", model.getExpression());

        model.inputDigit('5');
        assertEquals("0.5", model.getExpression());

        model.clear();
        model.inputDigit('7');
        model.inputOperator(CalculatorInputModel.MULTIPLY);
        model.inputDecimal();
        model.inputDigit('2');
        assertEquals("7×0.2", model.getExpression());
    }

    @Test
    public void replacesTrailingOperators() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputOperator(CalculatorInputModel.MULTIPLY);
        assertEquals("5×", model.getExpression());

        model.inputOperator(CalculatorInputModel.SUBTRACT);
        assertEquals("5−", model.getExpression());

        model.inputDigit('2');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputOperator('-');
        assertEquals("5−2−", model.getExpression());
    }

    @Test
    public void handlesLeadingMinusAndUnaryMinusReplacement() {
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        assertEquals("−", model.getExpression());

        model.inputOperator(CalculatorInputModel.ADD);
        assertEquals("−", model.getExpression());

        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.MULTIPLY);
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        assertEquals("−5−", model.getExpression());

        model.inputOperator(CalculatorInputModel.DIVIDE);
        assertEquals("−5÷", model.getExpression());
    }

    @Test
    public void showsPreviewForCompletePrefixesWhileTyping() {
        model.inputDigit('7');
        model.inputOperator(CalculatorInputModel.MULTIPLY);
        assertEquals("7", model.getPreviewText());

        model.inputDigit('8');
        assertEquals("56", model.getPreviewText());

        model.inputOperator(CalculatorInputModel.ADD);
        assertEquals("56", model.getPreviewText());
    }

    @Test
    public void clearRestoresInitialState() {
        model.inputDigit('9');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('1');
        model.clear();

        assertEquals("", model.getExpression());
        assertEquals("0", model.getPreviewText());
        assertNull(model.getError());
        assertFalse(model.isEvaluated());
    }

    @Test
    public void backspaceRemovesOneCharacterAndUpdatesPreview() {
        model.inputDigit('1');
        model.inputDigit('2');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');

        model.backspace();
        assertEquals("12+", model.getExpression());
        assertEquals("12", model.getPreviewText());

        model.backspace();
        assertEquals("12", model.getExpression());
        assertEquals("12", model.getPreviewText());

        model.clear();
        model.inputDigit('5');
        model.backspace();
        assertEquals("", model.getExpression());
        assertEquals("0", model.getPreviewText());
    }

    @Test
    public void equalsKeepsExpressionAndAllowsContinuation() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');

        assertTrue(model.evaluate());
        assertEquals("5+3", model.getExpression());
        assertEquals("8", model.getPreviewText());
        assertTrue(model.isEvaluated());

        model.inputOperator(CalculatorInputModel.MULTIPLY);
        assertEquals("8×", model.getExpression());
        assertFalse(model.isEvaluated());

        model.inputDigit('2');
        assertTrue(model.evaluate());
        assertEquals("16", model.getPreviewText());
    }

    @Test
    public void digitAfterEqualsStartsANewCalculation() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');
        model.evaluate();

        model.inputDigit('2');
        assertEquals("2", model.getExpression());
        assertEquals("2", model.getPreviewText());
        assertFalse(model.isEvaluated());
    }

    @Test
    public void percentageUsesContextAwareSemantics() {
        model.inputDigit('2');
        model.inputDigit('0');
        model.inputDigit('0');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('1');
        model.inputDigit('0');
        model.inputPercent();

        assertEquals("200+10%", model.getExpression());
        assertEquals("220", model.getPreviewText());

        model.clear();
        model.inputDigit('2');
        model.inputDigit('0');
        model.inputDigit('0');
        model.inputOperator(CalculatorInputModel.MULTIPLY);
        model.inputDigit('1');
        model.inputDigit('0');
        model.inputPercent();
        assertEquals("20", model.getPreviewText());

        model.clear();
        model.inputDigit('5');
        model.inputDigit('0');
        model.inputPercent();
        assertEquals("0.5", model.getPreviewText());
    }

    @Test
    public void percentAfterResultConvertsDisplayedValue() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');
        model.evaluate();

        model.inputPercent();
        assertEquals("8%", model.getExpression());
        assertEquals("0.08", model.getPreviewText());
        assertFalse(model.isEvaluated());
    }

    @Test
    public void togglesSignOfTrailingNumber() {
        model.inputDigit('5');
        model.toggleSign();
        assertEquals("−5", model.getExpression());
        assertEquals("-5", model.getPreviewText());

        model.toggleSign();
        assertEquals("5", model.getExpression());
        assertEquals("5", model.getPreviewText());

        model.clear();
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');
        model.toggleSign();
        assertEquals("5+(−3)", model.getExpression());
        assertEquals("2", model.getPreviewText());

        model.toggleSign();
        assertEquals("5+3", model.getExpression());
        assertEquals("8", model.getPreviewText());
    }

    @Test
    public void togglesSignAfterSubtraction() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.SUBTRACT);
        model.inputDigit('3');
        model.toggleSign();

        assertEquals("5−(−3)", model.getExpression());
        assertEquals("8", model.getPreviewText());

        model.toggleSign();
        assertEquals("5−3", model.getExpression());
        assertEquals("2", model.getPreviewText());
    }

    @Test
    public void togglesSignAfterEquals() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');
        model.evaluate();

        model.toggleSign();
        assertEquals("−8", model.getExpression());
        assertEquals("-8", model.getPreviewText());
        assertTrue(model.isEvaluated());

        model.toggleSign();
        assertEquals("8", model.getExpression());
        assertEquals("8", model.getPreviewText());
    }

    @Test
    public void togglesPercentSign() {
        model.inputDigit('5');
        model.inputDigit('0');
        model.inputPercent();
        model.toggleSign();
        assertEquals("−50%", model.getExpression());
        assertEquals("-0.5", model.getPreviewText());

        model.toggleSign();
        assertEquals("50%", model.getExpression());
        assertEquals("0.5", model.getPreviewText());
    }

    @Test
    public void divisionByZeroShowsErrorAndRecovers() {
        model.inputDigit('1');
        model.inputDigit('0');
        model.inputOperator(CalculatorInputModel.DIVIDE);
        model.inputDigit('0');

        assertFalse(model.evaluate());
        assertEquals(CalculationException.Reason.DIVIDE_BY_ZERO, model.getError());

        model.inputDigit('5');
        assertNull(model.getError());
        assertEquals("5", model.getExpression());
        assertEquals("5", model.getPreviewText());
    }

    @Test
    public void backspaceClearsErrorAndAllowsEditing() {
        model.inputDigit('1');
        model.inputDigit('0');
        model.inputOperator(CalculatorInputModel.DIVIDE);
        model.inputDigit('0');
        model.evaluate();

        model.backspace();
        assertNull(model.getError());
        assertEquals("10÷", model.getExpression());
        assertEquals("10", model.getPreviewText());
    }

    @Test
    public void equalsOnEmptyExpressionIsSafe() {
        assertFalse(model.evaluate());
        assertNull(model.getError());
        assertEquals("", model.getExpression());
        assertEquals("0", model.getPreviewText());
    }

    @Test
    public void equalsAcceptsTrailingDecimalPoint() {
        model.inputDigit('5');
        model.inputDecimal();

        assertTrue(model.evaluate());
        assertEquals("5", model.getPreviewText());
        assertTrue(model.isEvaluated());
    }

    @Test
    public void evaluateReportsMalformedExpressions() {
        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);

        assertFalse(model.evaluate());
        assertEquals(CalculationException.Reason.SYNTAX_ERROR, model.getError());
    }

    @Test
    public void reusesResultFromHistoryForContinuedCalculation() {
        assertTrue(model.reuseResult("8"));
        assertEquals("8", model.getExpression());
        assertEquals("8", model.getPreviewText());
        assertTrue(model.isEvaluated());

        model.inputOperator(CalculatorInputModel.MULTIPLY);
        model.inputDigit('2');
        assertTrue(model.evaluate());
        assertEquals("16", model.getPreviewText());
    }

    @Test
    public void reusesScientificResultAsPlainExpression() {
        assertTrue(model.reuseResult("1E15"));
        assertEquals("1000000000000000", model.getExpression());
        assertEquals("1E15", model.getPreviewText());
        assertTrue(model.isEvaluated());
    }

    @Test
    public void rejectsUnparseableHistoryResult() {
        assertFalse(model.reuseResult("not-a-number"));
        assertEquals("", model.getExpression());
        assertEquals("0", model.getPreviewText());
    }

    @Test
    public void restoresSavedState() {        model.inputDigit('5');
        model.inputOperator(CalculatorInputModel.ADD);
        model.inputDigit('3');
        model.evaluate();

        CalculatorInputModel restored = new CalculatorInputModel();
        restored.restoreState(
                model.getExpression(),
                model.isEvaluated(),
                model.getLastValuePlainText(),
                model.getError());

        assertEquals("5+3", restored.getExpression());
        assertEquals("8", restored.getPreviewText());
        assertTrue(restored.isEvaluated());

        restored.inputOperator(CalculatorInputModel.MULTIPLY);
        restored.inputDigit('2');
        assertTrue(restored.evaluate());
        assertEquals("16", restored.getPreviewText());
    }

    @Test
    public void restoresErrorState() {
        model.inputDigit('1');
        model.inputOperator(CalculatorInputModel.DIVIDE);
        model.inputDigit('0');
        model.evaluate();

        CalculatorInputModel restored = new CalculatorInputModel();
        restored.restoreState(
                model.getExpression(),
                model.isEvaluated(),
                model.getLastValuePlainText(),
                model.getError());

        assertEquals("1÷0", restored.getExpression());
        assertEquals(CalculationException.Reason.DIVIDE_BY_ZERO, restored.getError());
        assertFalse(restored.isEvaluated());
    }
}
