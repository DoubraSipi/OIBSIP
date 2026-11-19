package com.oibsip.unitconverter;

import android.content.ContentResolver;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.google.android.material.button.MaterialButton;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.Text.Element;
import com.google.mlkit.vision.text.Text.Line;
import com.google.mlkit.vision.text.Text.TextBlock;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Scan-to-Convert: capture or choose a photo, recognize Latin-script text with
 * bundled on-device ML Kit, review the result, and hand a validated
 * {@link ConversionHandoff} to the converter.
 *
 * <p>Privacy: OCR is fully on-device. Images are copied only into the app cache
 * and deleted as soon as processing finishes or the screen is cancelled.</p>
 */
public class ScanActivity extends BaseActivity {

    private static final int REQUEST_CAPTURE = 401;
    private static final int REQUEST_PICK = 402;
    private static final int MAX_IMAGE_DIMENSION = 1600;

    private TextRecognizer recognizer;
    private SettingsManager settingsManager;
    private File scanDir;
    private File scanFile;

    private ProgressBar progress;
    private TextView statusText;
    private LinearLayout reviewCard;
    private EditText textInput;
    private TextView originalText;
    private EditText valueInput;
    private AutoCompleteTextView unitInput;
    private TextView categoryText;
    private TextView confidenceText;
    private TextView issueText;
    private TextView valuesLabel;
    private RadioGroup candidatesGroup;
    private MaterialButton useButton;
    private MaterialButton againButton;
    private View captureButton;
    private View pickButton;

    private List<ScanParser.Candidate> candidates = new ArrayList<>();
    private ScanParser.Candidate selected;
    private boolean busy;
    private boolean destroyed;
    private boolean updatingFields;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_scan);

        settingsManager = new SettingsManager(this);
        scanDir = new File(getCacheDir(), "scan");
        if (!scanDir.exists() && !scanDir.mkdirs()) {
            scanDir = getCacheDir();
        }
        deleteTempFiles();

        progress = findViewById(R.id.scanProgress);
        statusText = findViewById(R.id.scanStatusText);
        reviewCard = findViewById(R.id.scanReviewCard);
        textInput = findViewById(R.id.scanTextInput);
        originalText = findViewById(R.id.scanOriginalText);
        valueInput = findViewById(R.id.scanValueInput);
        unitInput = findViewById(R.id.scanUnitInput);
        categoryText = findViewById(R.id.scanCategoryText);
        confidenceText = findViewById(R.id.scanConfidenceText);
        issueText = findViewById(R.id.scanReviewIssueText);
        valuesLabel = findViewById(R.id.scanValuesLabel);
        candidatesGroup = findViewById(R.id.scanCandidates);
        useButton = findViewById(R.id.scanUseButton);
        againButton = findViewById(R.id.scanAgainButton);
        captureButton = findViewById(R.id.scanCaptureButton);
        pickButton = findViewById(R.id.scanPickButton);

        ArrayAdapter<String> unitAdapter = new ArrayAdapter<>(this,
                android.R.layout.simple_dropdown_item_1line, supportedSuggestions());
        unitInput.setAdapter(unitAdapter);
        unitInput.setThreshold(1);

        captureButton.setOnClickListener(v -> capturePhoto());
        pickButton.setOnClickListener(v -> pickImage());
        againButton.setOnClickListener(v -> startOver());
        findViewById(R.id.scanCloseButton).setOnClickListener(v -> cancelAndFinish());
        findViewById(R.id.scanManualButton).setOnClickListener(v -> {
            textInput.setText("");
            textInput.setFocusableInTouchMode(true);
            textInput.requestFocus();
            setCandidates(new ArrayList<>(), null);
        });
        useButton.setOnClickListener(v -> confirmSelection());

        textInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (busy || updatingFields) return;
                String recognized = ScanParser.cleanForReview(s.toString());
                originalText.setText(recognized);
                List<ScanParser.Candidate> parsed = ScanParser.parse(recognized);
                setCandidates(parsed, parsed.isEmpty() ? null : parsed.get(0));
            }
        });

        TextWatcher reviewFieldWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) { }
            @Override public void afterTextChanged(Editable s) {
                if (updatingFields) return;
                onReviewFieldsChanged();
            }
        };
        valueInput.addTextChangedListener(reviewFieldWatcher);
        unitInput.addTextChangedListener(reviewFieldWatcher);

        candidatesGroup.setOnCheckedChangeListener((group, checkedId) -> {
            RadioButton button = group.findViewById(checkedId);
            if (button == null || !(button.getTag() instanceof Integer)) {
                selected = null;
                updateUseButton();
                return;
            }
            int index = (Integer) button.getTag();
            if (index < 0 || index >= candidates.size()) {
                selected = null;
                updateUseButton();
                return;
            }
            selected = candidates.get(index);
            applyCandidateToFields(selected, true);
        });

        setBusy(false);
    }

    private void capturePhoto() {
        if (busy) return;
        Intent intent = new Intent(MediaStore.ACTION_IMAGE_CAPTURE);
        if (intent.resolveActivity(getPackageManager()) == null) {
            showStatus(getString(R.string.scan_camera_unavailable));
            return;
        }
        File file = newTempFile();
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);
        intent.putExtra(MediaStore.EXTRA_OUTPUT, uri);
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(intent, REQUEST_CAPTURE);
            showStatus(getString(R.string.scan_processing));
        } catch (Exception e) {
            deleteTempFiles();
            showStatus(getString(R.string.scan_camera_unavailable));
        }
    }

    private void pickImage() {
        if (busy) return;
        Intent intent;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent = new Intent(MediaStore.ACTION_PICK_IMAGES);
            intent.putExtra(MediaStore.EXTRA_PICK_IMAGES_MAX, 1);
            intent.setType("image/*");
        } else {
            intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.setType("image/*");
            intent.addCategory(Intent.CATEGORY_OPENABLE);
        }
        try {
            startActivityForResult(intent, REQUEST_PICK);
        } catch (Exception e) {
            showStatus(getString(R.string.scan_failed));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK) {
            deleteTempFiles();
            if (requestCode == REQUEST_CAPTURE || requestCode == REQUEST_PICK) {
                startOver();
            }
            return;
        }

        if (requestCode == REQUEST_CAPTURE) {
            runOcrFromFile();
        } else if (requestCode == REQUEST_PICK) {
            Uri uri = data == null ? null : data.getData();
            if (uri == null || !copyToTemp(uri)) {
                showStatus(getString(R.string.scan_failed));
                return;
            }
            runOcrFromFile();
        }
    }

    private File newTempFile() {
        deleteTempFiles();
        scanFile = new File(scanDir, "scan_" + System.currentTimeMillis() + ".jpg");
        return scanFile;
    }

    private boolean copyToTemp(Uri uri) {
        newTempFile();
        try {
            ContentResolver resolver = getContentResolver();
            try (InputStream in = resolver.openInputStream(uri);
                 OutputStream out = new FileOutputStream(scanFile)) {
                if (in == null) return false;
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) {
                    out.write(buffer, 0, read);
                }
            }
            return scanFile.length() > 0;
        } catch (Exception e) {
            deleteTempFiles();
            return false;
        }
    }

    private void runOcrFromFile() {
        if (scanFile == null || !scanFile.exists()) {
            showStatus(getString(R.string.scan_failed));
            return;
        }
        Bitmap decoded = decodeScaled(scanFile.getAbsolutePath());
        // The image is no longer needed once decoded into memory.
        deleteTempFiles();
        if (decoded == null) {
            showStatus(getString(R.string.scan_failed));
            return;
        }
        final Bitmap bitmap = prepareForOcr(decoded);

        setBusy(true);
        try {
            InputImage image = InputImage.fromBitmap(bitmap, 0);
            ocrRecognizer().process(image)
                    .addOnSuccessListener(text -> {
                        if (destroyed || isFinishing()) return;
                        setBusy(false);
                        showReview(text);
                    })
                    .addOnFailureListener(e -> {
                        if (destroyed || isFinishing()) return;
                        setBusy(false);
                        showStatus(getString(R.string.scan_failed));
                    });
        } catch (RuntimeException e) {
            setBusy(false);
            showStatus(getString(R.string.scan_failed));
        }
    }

    /**
     * Creates the bundled ML Kit recognizer only when OCR is actually needed.
     * This keeps the existing on-device implementation intact while allowing
     * the review UI to be exercised without initializing native OCR.
     */
    private TextRecognizer ocrRecognizer() {
        if (recognizer == null) {
            recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        }
        return recognizer;
    }

    /** Downscales to ~1600 px and applies EXIF rotation, limiting memory use. */
    private static Bitmap decodeScaled(String path) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null;

        int sample = 1;
        int max = Math.max(bounds.outWidth, bounds.outHeight);
        while (max / sample > MAX_IMAGE_DIMENSION) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap decoded = BitmapFactory.decodeFile(path, options);
        if (decoded == null) return null;

        int rotation = readRotation(path);
        if (rotation == 0) return decoded;
        Matrix matrix = new Matrix();
        matrix.postRotate(rotation);
        try {
            Bitmap rotated = Bitmap.createBitmap(decoded, 0, 0,
                    decoded.getWidth(), decoded.getHeight(), matrix, true);
            if (rotated != decoded) decoded.recycle();
            return rotated;
        } catch (RuntimeException e) {
            return decoded;
        }
    }

    /**
     * Lightweight, on-device OCR preparation: upscale small images and apply
     * gentle grayscale contrast. This keeps the existing ML Kit recognizer and
     * offline behavior while improving small or low-contrast document text.
     */
    private static Bitmap prepareForOcr(Bitmap source) {
        if (source == null) return null;
        int longest = Math.max(source.getWidth(), source.getHeight());
        int targetLongest = longest < 1200 ? 1200 : longest;
        float scale = (float) targetLongest / longest;
        int width = Math.max(1, Math.round(source.getWidth() * scale));
        int height = Math.max(1, Math.round(source.getHeight() * scale));

        Bitmap output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        ColorMatrix grayscale = new ColorMatrix();
        grayscale.setSaturation(0f);
        ColorMatrix contrast = new ColorMatrix(new float[]{
                1.18f, 0f, 0f, 0f, -18f,
                0f, 1.18f, 0f, 0f, -18f,
                0f, 0f, 1.18f, 0f, -18f,
                0f, 0f, 0f, 1f, 0f
        });
        grayscale.postConcat(contrast);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(grayscale));
        paint.setFilterBitmap(true);
        canvas.drawBitmap(source, 0f, 0f, paint);
        return output;
    }

    private static int readRotation(String path) {
        try {
            ExifInterface exif = new ExifInterface(path);
            int orientation = exif.getAttributeInt(ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL);
            switch (orientation) {
                case ExifInterface.ORIENTATION_ROTATE_90:
                    return 90;
                case ExifInterface.ORIENTATION_ROTATE_180:
                    return 180;
                case ExifInterface.ORIENTATION_ROTATE_270:
                    return 270;
                default:
                    return 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private void showReview(Text text) {
        String recognized = text == null ? "" : ScanParser.cleanForReview(text.getText());
        showReview(recognized, ocrConfidences(text));
    }

    /** Populates the review screen; package-private for navigation regression tests. */
    void showReview(String recognized, Map<String, Float> confidenceByLine) {
        String cleaned = ScanParser.cleanForReview(recognized);
        originalText.setText(cleaned);
        textInput.setText(cleaned);
        reviewCard.setVisibility(View.VISIBLE);
        againButton.setVisibility(View.VISIBLE);
        List<ScanParser.Candidate> parsed = ScanParser.parse(cleaned, confidenceByLine);
        setCandidates(parsed, parsed.isEmpty() ? null : parsed.get(0));
        if (parsed.isEmpty()) {
            showStatus(getString(R.string.scan_no_result));
        } else {
            hideStatus();
        }
    }

    /** Collects ML Kit element confidence per normalized line, when available. */
    private static Map<String, Float> ocrConfidences(Text text) {
        Map<String, Float> result = new HashMap<>();
        if (text == null) return result;
        for (TextBlock block : text.getTextBlocks()) {
            for (Line line : block.getLines()) {
                float sum = 0f;
                int count = 0;
                for (Element element : line.getElements()) {
                    float confidence = element.getConfidence();
                    if (confidence >= 0f) {
                        sum += confidence;
                        count++;
                    }
                }
                if (count > 0) {
                    result.put(ScanParser.normalizeOcrText(line.getText()), sum / count);
                }
            }
        }
        return result;
    }

    private void setCandidates(List<ScanParser.Candidate> values,
            ScanParser.Candidate preferred) {
        candidates = values == null ? new ArrayList<>() : new ArrayList<>(values);
        candidatesGroup.removeAllViews();
        selected = null;
        for (int i = 0; i < candidates.size(); i++) {
            ScanParser.Candidate candidate = candidates.get(i);
            RadioButton button = new RadioButton(this);
            button.setId(View.generateViewId());
            button.setTag(i);
            button.setText(candidate.preview);
            button.setTextColor(getResources().getColor(R.color.text_primary));
            button.setMinHeight(48);
            button.setPadding(button.getPaddingLeft(), 12,
                    button.getPaddingRight(), 12);
            candidatesGroup.addView(button, new RadioGroup.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        int preferredIndex = indexOf(preferred);
        if (preferredIndex >= 0 && preferredIndex < candidatesGroup.getChildCount()) {
            ((RadioButton) candidatesGroup.getChildAt(preferredIndex)).setChecked(true);
        } else {
            applyCandidateToFields(null, true);
        }
        valuesLabel.setVisibility(candidates.isEmpty() ? View.GONE : View.VISIBLE);
        updateUseButton();
    }

    private int indexOf(ScanParser.Candidate preferred) {
        if (preferred == null) return -1;
        for (int i = 0; i < candidates.size(); i++) {
            ScanParser.Candidate candidate = candidates.get(i);
            if (candidate == preferred || (candidate.value.equals(preferred.value)
                    && candidate.type.equals(preferred.type)
                    && candidate.source.equals(preferred.source))) {
                return i;
            }
        }
        return -1;
    }

    private void onReviewFieldsChanged() {
        String value = fieldText(valueInput);
        String unit = fieldText(unitInput);
        String context = fieldText(textInput);
        ScanParser.Candidate candidate = ScanParser.fromFields(value, unit, context);
        selected = candidate;
        applyCandidateToFields(candidate, false);
    }

    private void applyCandidateToFields(ScanParser.Candidate candidate, boolean writeValues) {
        updatingFields = true;
        if (writeValues) {
            valueInput.setText(candidate == null ? "" : candidate.value);
            unitInput.setText(candidate == null ? "" : candidate.source, false);
        }
        updateReviewMetadata(candidate);
        updatingFields = false;
        updateUseButton();
    }

    private void updateReviewMetadata(ScanParser.Candidate candidate) {
        if (candidate == null) {
            categoryText.setText("");
            confidenceText.setText("");
            issueText.setText("");
            issueText.setVisibility(View.GONE);
            return;
        }
        categoryText.setText(getString(R.string.scan_category_label,
                ScanUnitDictionary.displayCategory(candidate.type, candidate.category)));
        String confidence = candidate.confidence < 0
                ? getString(R.string.scan_confidence_unavailable)
                : candidate.confidence + "%";
        confidenceText.setText(getString(R.string.scan_confidence_label, confidence));
        if (candidate.issue.isEmpty()) {
            issueText.setText("");
            issueText.setVisibility(View.GONE);
        } else {
            issueText.setText(candidate.issue);
            issueText.setVisibility(View.VISIBLE);
        }
    }

    private void updateUseButton() {
        useButton.setEnabled(!busy && selected != null);
    }

    private void confirmSelection() {
        if (ScanParser.normalizeNumber(fieldText(valueInput)) == null) {
            Toast.makeText(this, R.string.scan_invalid_value, Toast.LENGTH_SHORT).show();
            return;
        }
        ScanParser.Candidate candidate = selected;
        if (candidate == null) {
            candidate = ScanParser.fromFields(fieldText(valueInput), fieldText(unitInput),
                    fieldText(textInput));
            selected = candidate;
        }
        if (candidate == null) {
            Toast.makeText(this, R.string.scan_no_selection, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!candidate.canHandOff()) {
            if (candidate.canConfirmWithWarning()) {
                showLowConfidenceConfirmation(candidate);
            } else {
                showCorrectionDialog(candidate);
            }
            return;
        }

        final ConversionHandoff handoff = createHandoff(candidate);
        if (handoff == null) return;
        new AlertDialog.Builder(this)
                .setTitle(R.string.scan_confirm_title)
                .setMessage(getString(R.string.scan_confirm_detailed,
                        fieldText(originalText), handoff.getSource(), handoff.getValue()))
                .setPositiveButton(R.string.confirm, (dialog, which) -> startConverter(handoff))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    /**
     * Low-confidence text is never trusted automatically. The user must choose
     * Confirm and Convert, edit the fields, or cancel.
     */
    private void showLowConfidenceConfirmation(ScanParser.Candidate candidate) {
        String category = ScanUnitDictionary.displayCategory(candidate.type, candidate.category);
        String message = getString(R.string.scan_low_confidence_message,
                candidate.value, candidate.source, category);
        if (!candidate.issue.isEmpty()) {
            message = candidate.issue + "\n\n" + message;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.scan_low_confidence_title)
                .setMessage(message)
                .setPositiveButton(R.string.scan_confirm_convert,
                        (dialog, which) -> handOff(candidate))
                .setNeutralButton(R.string.scan_edit_values,
                        (dialog, which) -> focusReviewFields())
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void focusReviewFields() {
        valueInput.requestFocus();
        valueInput.selectAll();
    }

    /** Builds and validates the typed handoff, reporting invalid data to the user. */
    private ConversionHandoff createHandoff(ScanParser.Candidate candidate) {
        ConversionHandoff handoff = ConversionHandoff.create(
                candidate.type, candidate.category, candidate.source, candidate.value,
                fieldText(originalText), candidate.confidence / 100f,
                settingsManager.getDecimalPrecision(), settingsManager.getNumberFormat(),
                candidate.toConfigTargets());
        if (handoff == null) {
            Toast.makeText(this, R.string.scan_handoff_error, Toast.LENGTH_LONG).show();
        }
        return handoff;
    }

    private void handOff(ScanParser.Candidate candidate) {
        ConversionHandoff handoff = createHandoff(candidate);
        if (handoff != null) startConverter(handoff);
    }

    private void startConverter(ConversionHandoff handoff) {
        Class<?> target = ConversionConfig.TYPE_TIME.equals(handoff.getType())
                ? TimeActivity.class : MultiConvertActivity.class;
        NavigationHelper.startWithHandoff(this, target, handoff);
        finish();
    }

    /** Explains an uncertain/unsupported recognition and offers safe alternatives. */
    private void showCorrectionDialog(ScanParser.Candidate candidate) {
        String message = candidate.issue.isEmpty()
                ? getString(R.string.scan_unsupported_unit) : candidate.issue;
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle(R.string.scan_choose_supported)
                .setMessage(message);
        final String[] options = candidate.options.toArray(new String[0]);
        if (options.length > 0) {
            builder.setItems(options, (dialog, which) -> {
                unitInput.setText(options[which]);
                onReviewFieldsChanged();
                if (selected != null && selected.canHandOff()) confirmSelection();
            });
        }
        builder.setNeutralButton(R.string.scan_edit_values,
                (dialog, which) -> focusReviewFields());
        builder.setNegativeButton(R.string.cancel, null).show();
    }

    private static String fieldText(TextView field) {
        return field == null || field.getText() == null ? "" : field.getText().toString().trim();
    }

    private static List<String> supportedSuggestions() {
        Set<String> unique = new LinkedHashSet<>();
        unique.addAll(ScanUnitDictionary.supportedOptions(ConversionConfig.TYPE_UNIT, null));
        unique.addAll(ScanUnitDictionary.supportedOptions(ConversionConfig.TYPE_TIME, null));
        unique.addAll(ScanUnitDictionary.supportedOptions(ConversionConfig.TYPE_CURRENCY, null));
        return new ArrayList<>(unique);
    }

    private void startOver() {
        deleteTempFiles();
        setCandidates(new ArrayList<>(), null);
        textInput.setText("");
        reviewCard.setVisibility(View.GONE);
        againButton.setVisibility(View.GONE);
        setBusy(false);
        hideStatus();
    }

    private void cancelAndFinish() {
        deleteTempFiles();
        finish();
    }

    private void setBusy(boolean value) {
        busy = value;
        progress.setVisibility(value ? View.VISIBLE : View.GONE);
        captureButton.setEnabled(!value);
        pickButton.setEnabled(!value);
        updateUseButton();
    }

    private void showStatus(String message) {
        statusText.setText(message);
        statusText.setVisibility(View.VISIBLE);
    }

    private void hideStatus() {
        statusText.setText("");
        statusText.setVisibility(View.GONE);
    }

    private void deleteTempFiles() {
        File[] files = scanDir.listFiles();
        if (files == null) return;
        for (File file : files) {
            if (file.getName().startsWith("scan_")) {
                //noinspection ResultOfMethodCallIgnored
                file.delete();
            }
        }
        scanFile = null;
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        deleteTempFiles();
        if (recognizer != null) {
            recognizer.close();
            recognizer = null;
        }
        super.onDestroy();
    }
}
