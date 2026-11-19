package com.oibsip.unitconverter;

import android.content.Intent;
import android.os.Parcel;
import android.os.Parcelable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Typed navigation contract for Scan-to-Convert handoff.
 *
 * <p>The old JSON config is still used by QuickSpace persistence, but activity
 * navigation now carries this validated Parcelable instead of a loosely
 * formatted string. Receivers can reject missing or invalid data before
 * touching converter state.</p>
 */
public final class ConversionHandoff implements Parcelable {

    public static final String EXTRA_HANDOFF =
            "com.oibsip.unitconverter.extra.CONVERSION_HANDOFF";

    private final String type;
    private final String category;
    private final String source;
    private final String value;
    private final String originalText;
    private final float confidence;
    private final int precision;
    private final String numberFormat;
    private final List<String> targets;

    private ConversionHandoff(String type, String category, String source, String value,
            String originalText, float confidence, int precision, String numberFormat,
            List<String> targets) {
        this.type = type;
        this.category = category;
        this.source = source;
        this.value = value;
        this.originalText = originalText;
        this.confidence = confidence;
        this.precision = precision;
        this.numberFormat = numberFormat;
        this.targets = new ArrayList<>(targets);
    }

    private ConversionHandoff(Parcel in) {
        type = in.readString();
        category = in.readString();
        source = in.readString();
        value = in.readString();
        originalText = in.readString();
        confidence = in.readFloat();
        precision = in.readInt();
        numberFormat = in.readString();
        targets = new ArrayList<>();
        in.readStringList(targets);
    }

    public static final Creator<ConversionHandoff> CREATOR = new Creator<ConversionHandoff>() {
        @Override
        public ConversionHandoff createFromParcel(Parcel in) {
            try {
                return new ConversionHandoff(in);
            } catch (RuntimeException e) {
                return null;
            }
        }

        @Override
        public ConversionHandoff[] newArray(int size) {
            return new ConversionHandoff[size];
        }
    };

    /** Builds and validates a handoff. Returns null when the data cannot be used. */
    public static ConversionHandoff create(String type, String category, String source,
            String value, String originalText, float confidence, int precision,
            String numberFormat, List<String> targets) {
        String normalizedValue = ScanParser.normalizeNumber(value);
        if (normalizedValue == null) return null;
        if (!ConversionConfig.TYPE_UNIT.equals(type)
                && !ConversionConfig.TYPE_CURRENCY.equals(type)
                && !ConversionConfig.TYPE_TIME.equals(type)) {
            return null;
        }
        String normalizedCategory = category == null || category.trim().isEmpty()
                ? ScanUnitDictionary.displayCategory(type, null)
                : category.trim();
        if (!ScanUnitDictionary.isSupported(type, normalizedCategory, source)) return null;

        Set<String> validTargets = new LinkedHashSet<>();
        if (targets != null) {
            for (String target : targets) {
                if (!target.equals(source)
                        && ScanUnitDictionary.isSupported(type, normalizedCategory, target)) {
                    validTargets.add(target);
                }
            }
        }
        if (validTargets.isEmpty()) {
            validTargets.addAll(defaultTargets(type, normalizedCategory, source));
        }
        if (validTargets.isEmpty()) return null;

        return new ConversionHandoff(type, normalizedCategory, source.trim(), normalizedValue,
                originalText, confidence, precision, numberFormat, new ArrayList<>(validTargets));
    }

    /** Converts a validated shared config into a typed navigation handoff. */
    public static ConversionHandoff fromConfig(ConversionConfig config, String originalText,
            float confidence) {
        if (config == null) return null;
        String type = config.getType();
        String category;
        if (ConversionConfig.TYPE_CURRENCY.equals(type)) {
            category = "Currency";
        } else if (ConversionConfig.TYPE_TIME.equals(type)) {
            category = "Duration";
        } else {
            category = config.getNote();
        }
        return create(type, category, config.getSource(), config.getValue(), originalText,
                confidence, config.getPrecision(), config.getNumberFormat(), config.getTargets());
    }

    /** Reads the typed handoff from an Intent, tolerating absent or corrupt extras. */
    public static ConversionHandoff fromIntent(Intent intent) {
        if (intent == null) return null;
        try {
            @SuppressWarnings("deprecation")
            Parcelable extra = intent.getParcelableExtra(EXTRA_HANDOFF);
            return extra instanceof ConversionHandoff ? (ConversionHandoff) extra : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    public String getType() {
        return type;
    }

    public String getCategory() {
        return category;
    }

    public String getSource() {
        return source;
    }

    public String getValue() {
        return value;
    }

    public String getOriginalText() {
        return originalText;
    }

    public float getConfidence() {
        return confidence;
    }

    public List<String> getTargets() {
        return new ArrayList<>(targets);
    }

    /** Returns a normal ConversionConfig for the existing converter/QuickSpace code. */
    public ConversionConfig toConfig() {
        ConversionConfig.Builder builder = ConversionConfig.builder(type)
                .value(value)
                .source(source)
                .targets(targets)
                .precision(precision);
        if (numberFormat != null) builder.numberFormat(numberFormat);
        if (ConversionConfig.TYPE_UNIT.equals(type)) builder.note(category);
        try {
            return builder.build();
        } catch (ConversionConfig.ValidationException e) {
            return null;
        }
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(type);
        dest.writeString(category);
        dest.writeString(source);
        dest.writeString(value);
        dest.writeString(originalText);
        dest.writeFloat(confidence);
        dest.writeInt(precision);
        dest.writeString(numberFormat);
        dest.writeStringList(targets);
    }

    private static List<String> defaultTargets(String type, String category, String source) {
        List<String> defaults = new ArrayList<>();
        if (ConversionConfig.TYPE_CURRENCY.equals(type)) {
            for (Currency currency : CurrencyData.getCurrencies()) {
                if (!currency.code.equals(source)) defaults.add(currency.code);
            }
        } else if (ConversionConfig.TYPE_TIME.equals(type)) {
            for (String unit : TimeConverter.getUnits()) {
                if (!unit.equals(source)) defaults.add(unit);
            }
        } else if (Converter.getCategories().contains(category)) {
            for (String unit : Converter.getUnits(category)) {
                if (!unit.equals(source)) defaults.add(unit);
            }
        }
        // ConversionConfig allows at most eight targets; keep one slot free in
        // case a caller adds another target before building the config.
        if (defaults.size() > 7) {
            return new ArrayList<>(defaults.subList(0, 7));
        }
        return defaults;
    }
}
