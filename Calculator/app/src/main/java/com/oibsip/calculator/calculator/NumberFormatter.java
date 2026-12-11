package com.oibsip.calculator.calculator;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Formats calculator results for display.
 */
public final class NumberFormatter {

    private static final int MAX_FRACTION_DIGITS = 10;
    private static final BigDecimal SCIENTIFIC_UPPER_BOUND = new BigDecimal("1000000000000");
    private static final BigDecimal SCIENTIFIC_LOWER_BOUND = new BigDecimal("0.000000001");
    private static final MathContext DISPLAY_CONTEXT = new MathContext(16, RoundingMode.HALF_UP);

    private NumberFormatter() {
    }

    public static String format(BigDecimal value) {
        if (value == null) {
            throw new IllegalArgumentException("value");
        }

        BigDecimal rounded = value.round(DISPLAY_CONTEXT).stripTrailingZeros();
        if (rounded.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }

        BigDecimal abs = rounded.abs();
        boolean useScientific = abs.compareTo(SCIENTIFIC_UPPER_BOUND) >= 0
                || abs.compareTo(SCIENTIFIC_LOWER_BOUND) < 0;

        if (useScientific) {
            return formatScientific(rounded);
        }
        return formatPlain(rounded);
    }

    private static String formatPlain(BigDecimal value) {
        BigDecimal normalized = value.stripTrailingZeros();
        if (normalized.scale() < 0) {
            normalized = normalized.setScale(0);
        }
        if (normalized.scale() > MAX_FRACTION_DIGITS) {
            normalized = normalized.setScale(MAX_FRACTION_DIGITS, RoundingMode.HALF_UP).stripTrailingZeros();
        }
        if (normalized.compareTo(BigDecimal.ZERO) == 0) {
            return "0";
        }
        return normalized.toPlainString();
    }

    private static String formatScientific(BigDecimal value) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.US);
        DecimalFormat format = new DecimalFormat("0.############E0", symbols);
        format.setRoundingMode(RoundingMode.HALF_UP);
        return format.format(value.round(DISPLAY_CONTEXT));
    }
}
