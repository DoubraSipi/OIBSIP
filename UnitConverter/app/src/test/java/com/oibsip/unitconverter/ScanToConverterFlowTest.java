package com.oibsip.unitconverter;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.app.Dialog;
import android.content.Intent;
import android.os.Looper;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowDialog;

import java.util.Arrays;
import java.util.Collections;

/** Exercises real Activity navigation, Intent extras and view population. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 33)
public class ScanToConverterFlowTest {

    @Test
    public void scanReviewPopulatesFieldsAndStartsTypedHandoff() throws Exception {
        ScanActivity scan = Robolectric.buildActivity(ScanActivity.class).setup().get();

        EditText recognized = scan.findViewById(R.id.scanTextInput);
        recognized.setText("12.5 km");

        assertEquals("12.5 km", text(scan, R.id.scanOriginalText));
        assertEquals("12.5", text(scan, R.id.scanValueInput));
        assertEquals("Kilometre", text(scan, R.id.scanUnitInput));
        assertTrue(text(scan, R.id.scanCategoryText).contains(Converter.LENGTH));
        assertTrue(text(scan, R.id.scanConfidenceText).contains("100%"));
        assertTrue(scan.findViewById(R.id.scanUseButton).isEnabled());

        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog confirm = ShadowDialog.getLatestDialog();
        assertNotNull(confirm);
        confirm.findViewById(android.R.id.button1).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        Intent started = Shadows.shadowOf(scan).getNextStartedActivity();
        assertNotNull(started);
        assertTrue(started.getComponent().getClassName().endsWith("MultiConvertActivity"));
        assertTrue((started.getFlags() & Intent.FLAG_ACTIVITY_CLEAR_TOP) != 0);
        assertTrue((started.getFlags() & Intent.FLAG_ACTIVITY_SINGLE_TOP) != 0);

        ConversionHandoff handoff = ConversionHandoff.fromIntent(started);
        assertNotNull(handoff);
        assertEquals(ConversionConfig.TYPE_UNIT, handoff.getType());
        assertEquals("12.5", handoff.getValue());
        assertEquals("Kilometre", handoff.getSource());
        assertEquals(Converter.LENGTH, handoff.getCategory());
        assertTrue(handoff.getTargets().contains("Metre"));
        assertNotNull(ConversionConfig.fromJson(
                started.getStringExtra(ConversionConfig.EXTRA_CONFIG_JSON)));
    }

    @Test
    public void lowConfidenceDialogOffersConfirmEditAndCancelActions() {
        ScanActivity scan = lowConfidenceScan();

        assertEquals("2000", text(scan, R.id.scanValueInput));
        assertEquals("Kilometre", text(scan, R.id.scanUnitInput));
        assertTrue(text(scan, R.id.scanCategoryText).contains(Converter.LENGTH));
        assertTrue(text(scan, R.id.scanConfidenceText).contains("40%"));

        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertDialogButton(dialog, scan, android.R.id.button1, R.string.scan_confirm_convert);
        assertDialogButton(dialog, scan, android.R.id.button2, R.string.cancel);
        assertDialogButton(dialog, scan, android.R.id.button3, R.string.scan_edit_values);
    }

    @Test
    public void cancellingLowConfidenceDialogDoesNotStartConversion() {
        ScanActivity scan = lowConfidenceScan();
        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);

        dialog.findViewById(android.R.id.button2).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        assertNull(Shadows.shadowOf(scan).getNextStartedActivity());
    }

    @Test
    public void confirmingLowConfidencePassesRecognizedValueAndUnit() throws Exception {
        ScanActivity scan = lowConfidenceScan();
        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);

        dialog.findViewById(android.R.id.button1).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        Intent started = Shadows.shadowOf(scan).getNextStartedActivity();
        assertNotNull(started);
        ConversionHandoff handoff = ConversionHandoff.fromIntent(started);
        assertNotNull(handoff);
        assertEquals("2000", handoff.getValue());
        assertEquals("Kilometre", handoff.getSource());
        assertEquals(Converter.LENGTH, handoff.getCategory());
        assertTrue(handoff.getTargets().contains("Metre"));

        MultiConvertActivity converter = Robolectric.buildActivity(MultiConvertActivity.class,
                started).setup().get();
        assertEquals("2000", text(converter, R.id.valueInput));
        assertEquals(Converter.LENGTH, selected((Spinner) converter
                .findViewById(R.id.categorySpinner)));
        assertEquals("Kilometre", text(converter, R.id.fromButton));
        assertTrue(((LinearLayout) converter.findViewById(R.id.resultsContainer))
                .getChildCount() > 0);
    }

    @Test
    public void editActionKeepsReviewAndEditedValuesAreHandedOff() {
        ScanActivity scan = lowConfidenceScan();
        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog lowConfidenceDialog = ShadowDialog.getLatestDialog();
        assertNotNull(lowConfidenceDialog);

        lowConfidenceDialog.findViewById(android.R.id.button3).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();
        assertNull(Shadows.shadowOf(scan).getNextStartedActivity());

        EditText value = scan.findViewById(R.id.scanValueInput);
        assertTrue(value.hasFocus());
        value.setText("2500");
        ((EditText) scan.findViewById(R.id.scanUnitInput)).setText("Metre");

        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog normalDialog = ShadowDialog.getLatestDialog();
        assertNotNull(normalDialog);
        assertDialogButton(normalDialog, scan, android.R.id.button1, R.string.confirm);
        normalDialog.findViewById(android.R.id.button1).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        Intent started = Shadows.shadowOf(scan).getNextStartedActivity();
        assertNotNull(started);
        ConversionHandoff handoff = ConversionHandoff.fromIntent(started);
        assertNotNull(handoff);
        assertEquals("2500", handoff.getValue());
        assertEquals("Metre", handoff.getSource());
    }

    @Test
    public void highConfidenceRecognitionContinuesNormally() throws Exception {
        ScanActivity scan = Robolectric.buildActivity(ScanActivity.class).setup().get();
        scan.showReview("500 m", Collections.singletonMap("500 m", 0.95f));

        assertTrue(text(scan, R.id.scanConfidenceText).contains("95%"));
        scan.findViewById(R.id.scanUseButton).performClick();
        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertDialogButton(dialog, scan, android.R.id.button1, R.string.confirm);
        dialog.findViewById(android.R.id.button1).performClick();
        Shadows.shadowOf(Looper.getMainLooper()).idle();

        Intent started = Shadows.shadowOf(scan).getNextStartedActivity();
        assertNotNull(started);
        ConversionHandoff handoff = ConversionHandoff.fromIntent(started);
        assertNotNull(handoff);
        assertEquals("500", handoff.getValue());
        assertEquals("Metre", handoff.getSource());
        assertNotNull(ConversionConfig.fromJson(
                started.getStringExtra(ConversionConfig.EXTRA_CONFIG_JSON)));
    }

    @Test
    public void converterReceivesHandoffAndDisplaysValueUnitAndResults() {
        MultiConvertActivity converter = Robolectric.buildActivity(MultiConvertActivity.class,
                intentWith(handoff(ConversionConfig.TYPE_UNIT, Converter.LENGTH,
                        "Kilometre", "12.5", "Metre"))).setup().get();

        assertEquals("12.5", text(converter, R.id.valueInput));
        assertEquals(Converter.LENGTH, selected((Spinner) converter
                .findViewById(R.id.categorySpinner)));
        assertEquals("Kilometre", text(converter, R.id.fromButton));

        LinearLayout results = converter.findViewById(R.id.resultsContainer);
        assertTrue("Normal conversion results should be rendered", results.getChildCount() > 0);
        assertEquals(android.view.View.GONE, converter.findViewById(R.id.emptyResultsText)
                .getVisibility());
    }

    @Test
    public void reusedConverterAppliesHandoffInOnNewIntent() {
        MultiConvertActivity converter =
                Robolectric.buildActivity(MultiConvertActivity.class).setup().get();
        assertEquals("", text(converter, R.id.valueInput));

        Intent handoffIntent = intentWith(handoff(ConversionConfig.TYPE_UNIT,
                Converter.WEIGHT, "Kilogram", "5", "Gram"));
        converter.onNewIntent(handoffIntent);

        assertSame(handoffIntent, converter.getIntent());
        assertEquals("5", text(converter, R.id.valueInput));
        assertEquals(Converter.WEIGHT, selected((Spinner) converter
                .findViewById(R.id.categorySpinner)));
        assertEquals("Kilogram", text(converter, R.id.fromButton));
        assertTrue(((LinearLayout) converter.findViewById(R.id.resultsContainer))
                .getChildCount() > 0);
    }

    @Test
    public void timeActivityReceivesDurationHandoffAndConverts() {
        ConversionHandoff handoff = handoff(ConversionConfig.TYPE_TIME, "Duration",
                "Hours", "1.5", "Minutes");
        TimeActivity time = Robolectric.buildActivity(TimeActivity.class,
                intentWith(handoff)).setup().get();

        assertEquals("1.5", text(time, R.id.durationInput));
        assertEquals("Hours", selected((Spinner) time.findViewById(R.id.durationFromSpinner)));
        assertEquals("Minutes", selected((Spinner) time.findViewById(R.id.durationToSpinner)));
        assertTrue(text(time, R.id.durationResultText).contains("90"));
    }

    @Test
    public void reusedTimeActivityAppliesHandoffInOnNewIntent() {
        TimeActivity time = Robolectric.buildActivity(TimeActivity.class).setup().get();
        Intent handoffIntent = intentWith(handoff(ConversionConfig.TYPE_TIME, "Duration",
                "Minutes", "120", "Hours"));
        time.onNewIntent(handoffIntent);

        assertSame(handoffIntent, time.getIntent());
        assertEquals("120", text(time, R.id.durationInput));
        assertEquals("Minutes", selected((Spinner) time.findViewById(R.id.durationFromSpinner)));
        assertTrue(text(time, R.id.durationResultText).contains("2"));
    }

    @Test
    public void unsupportedUnitOpensCorrectionDialogInsteadOfNavigating() {
        ScanActivity scan = Robolectric.buildActivity(ScanActivity.class).setup().get();
        ((EditText) scan.findViewById(R.id.scanTextInput)).setText("5 m²");

        assertTrue(scan.findViewById(R.id.scanUseButton).isEnabled());
        scan.findViewById(R.id.scanUseButton).performClick();

        Dialog dialog = ShadowDialog.getLatestDialog();
        assertNotNull(dialog);
        assertNull(Shadows.shadowOf(scan).getNextStartedActivity());
    }

    @Test
    public void missingOrInvalidHandoffDataDoesNotPopulateConverter() {
        assertNull(ConversionHandoff.fromIntent(null));
        assertNull(ConversionHandoff.fromIntent(new Intent()));
        Intent invalid = new Intent();
        invalid.putExtra(ConversionHandoff.EXTRA_HANDOFF, "not a handoff");
        assertNull(ConversionHandoff.fromIntent(invalid));

        MultiConvertActivity converter = Robolectric.buildActivity(MultiConvertActivity.class,
                invalid).setup().get();
        assertEquals("", text(converter, R.id.valueInput));
        assertEquals(android.view.View.GONE, converter.findViewById(R.id.errorText).getVisibility());

        Intent empty = new Intent();
        converter.onNewIntent(empty);
        assertEquals(scanHandoffError(converter), text(converter, R.id.errorText));
        assertEquals("", text(converter, R.id.valueInput));
    }

    private static ScanActivity lowConfidenceScan() {
        ScanActivity scan = Robolectric.buildActivity(ScanActivity.class).setup().get();
        scan.showReview("2000 km", Collections.singletonMap("2000 km", 0.4f));
        return scan;
    }

    private static void assertDialogButton(Dialog dialog, android.app.Activity activity,
            int buttonId, int stringId) {
        TextView button = dialog.findViewById(buttonId);
        assertNotNull("Missing dialog button " + buttonId, button);
        assertEquals(activity.getString(stringId), button.getText().toString());
    }

    private static ConversionHandoff handoff(String type, String category, String source,
            String value, String target) {
        ConversionHandoff result = ConversionHandoff.create(type, category, source, value,
                value + " " + source, 1f, 4, SettingsManager.FORMAT_AUTOMATIC,
                Arrays.asList(target));
        assertNotNull(result);
        return result;
    }

    private static Intent intentWith(ConversionHandoff handoff) {
        Intent intent = new Intent();
        intent.putExtra(ConversionHandoff.EXTRA_HANDOFF, handoff);
        return intent;
    }

    private static String text(android.app.Activity activity, int id) {
        TextView view = activity.findViewById(id);
        return view == null || view.getText() == null ? "" : view.getText().toString().trim();
    }

    private static String selected(Spinner spinner) {
        Object item = spinner.getSelectedItem();
        return item == null ? "" : item.toString();
    }

    private static String scanHandoffError(MultiConvertActivity activity) {
        return activity.getString(R.string.scan_handoff_error);
    }
}
