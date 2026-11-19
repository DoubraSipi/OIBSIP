package com.oibsip.unitconverter;

import android.app.Activity;
import android.content.Intent;

import com.google.android.material.button.MaterialButtonToggleGroup;

public class NavigationHelper {

    public static void setup(final Activity activity, int selectedButtonId) {
        MaterialButtonToggleGroup group = activity.findViewById(R.id.navGroup);
        if (group == null) return;
        group.check(selectedButtonId);
        group.addOnButtonCheckedListener(new MaterialButtonToggleGroup.OnButtonCheckedListener() {
            @Override
            public void onButtonChecked(MaterialButtonToggleGroup buttonGroup, int checkedId, boolean isChecked) {
                if (!isChecked || checkedId == selectedButtonId) return;
                Intent intent;
                if (checkedId == R.id.navConvert) {
                    intent = new Intent(activity, MultiConvertActivity.class);
                } else if (checkedId == R.id.navTime) {
                    intent = new Intent(activity, TimeActivity.class);
                } else {
                    return;
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
                activity.startActivity(intent);
            }
        });
    }

    /**
     * Starts a screen with a shared configuration. Invalid configs are never
     * handed to a screen: callers validate before calling this method.
     */
    public static void startWithConfig(Activity from, Class<?> target, ConversionConfig config) {
        Intent intent = new Intent(from, target);
        if (config != null) {
            intent.putExtra(ConversionConfig.EXTRA_CONFIG_JSON, config.toJson());
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        from.startActivity(intent);
    }

    /**
     * Starts a screen with a validated typed handoff. The JSON config is also
     * attached for compatibility with existing config readers, but receivers
     * should prefer {@link ConversionHandoff#fromIntent(Intent)}.
     */
    public static void startWithHandoff(Activity from, Class<?> target,
            ConversionHandoff handoff) {
        if (from == null || target == null || handoff == null) return;
        Intent intent = new Intent(from, target);
        intent.putExtra(ConversionHandoff.EXTRA_HANDOFF, handoff);
        ConversionConfig config = handoff.toConfig();
        if (config != null) {
            intent.putExtra(ConversionConfig.EXTRA_CONFIG_JSON, config.toJson());
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        from.startActivity(intent);
    }

    /** Returns the typed handoff, or null when the extra is absent or invalid. */
    public static ConversionHandoff handoffFrom(Intent intent) {
        return ConversionHandoff.fromIntent(intent);
    }

    /** Returns null when the extra is absent or invalid. */
    public static ConversionConfig configFrom(Intent intent) {
        if (intent == null) return null;
        String json = intent.getStringExtra(ConversionConfig.EXTRA_CONFIG_JSON);
        if (json == null || json.trim().isEmpty()) return null;
        try {
            return ConversionConfig.fromJson(json);
        } catch (ConversionConfig.ValidationException e) {
            return null;
        }
    }
}
