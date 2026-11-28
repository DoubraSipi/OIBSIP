package com.oibsip.todoapp;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.View;

/** Lightweight dependency-free bar chart for daily completion counts. */
public class TrendChartView extends View {

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int[] values = new int[7];
    private String[] labels = new String[7];

    public TrendChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        barPaint.setColor(getResources().getColor(R.color.accent, null));
        labelPaint.setColor(getResources().getColor(R.color.textSecondary, null));
        labelPaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setColor(getResources().getColor(R.color.textPrimary, null));
        valuePaint.setTextAlign(Paint.Align.CENTER);
        axisPaint.setColor(getResources().getColor(R.color.border, null));
        axisPaint.setStrokeWidth(2f);
        labelPaint.setTextSize(dp(12));
        valuePaint.setTextSize(dp(12));
    }

    public void setData(int[] completionCounts, String[] dayLabels) {
        if (completionCounts != null && dayLabels != null
                && completionCounts.length == dayLabels.length && completionCounts.length > 0) {
            values = completionCounts.clone();
            labels = dayLabels.clone();
        }
        StringBuilder description = new StringBuilder("Completions by day:");
        for (int i = 0; i < values.length; i++) {
            description.append(' ').append(i < labels.length && labels[i] != null ? labels[i] : "D")
                    .append(' ').append(values[i]);
        }
        setContentDescription(description.toString());
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int width = Math.max(getSuggestedMinimumWidth(),
                resolveSize(Math.round(dp(280)), widthMeasureSpec));
        int height = Math.max(getSuggestedMinimumHeight(),
                resolveSize(Math.round(dp(170)), heightMeasureSpec));
        setMeasuredDimension(width, Math.max(height, (int) dp(170)));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float padding = dp(16);
        float valueSpace = dp(24);
        float labelSpace = dp(26);
        float top = padding + valueSpace;
        float bottom = getHeight() - padding - labelSpace;
        if (bottom <= top) {
            return;
        }

        canvas.drawLine(padding, bottom, getWidth() - padding, bottom, axisPaint);
        int max = 1;
        for (int value : values) {
            max = Math.max(max, value);
        }
        float slot = (getWidth() - 2 * padding) / values.length;
        float barWidth = Math.max(dp(8), slot * 0.55f);
        float availableHeight = bottom - top;

        for (int i = 0; i < values.length; i++) {
            float center = padding + slot * i + slot / 2f;
            float barHeight = values[i] <= 0 ? 0 : availableHeight * values[i] / max;
            if (barHeight > 0) {
                canvas.drawRect(center - barWidth / 2f, bottom - barHeight,
                        center + barWidth / 2f, bottom, barPaint);
            }
            canvas.drawText(String.valueOf(values[i]), center,
                    bottom - barHeight - dp(6), valuePaint);
            String label = i < labels.length && labels[i] != null ? labels[i] : "";
            canvas.drawText(label, center, bottom + labelSpace - dp(6), labelPaint);
        }
    }

    private float dp(float value) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value,
                getResources().getDisplayMetrics());
    }
}
