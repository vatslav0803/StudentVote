package ua.polissia.studentvote.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/** Горизонтальна стовпчикова діаграма результатів (без сторонніх бібліотек). */
public class BarChartView extends View {
    public static class Bar {
        final String label;
        final long value;
        final double percent;
        final boolean highlight;

        public Bar(String label, long value, double percent, boolean highlight) {
            this.label = label;
            this.value = value;
            this.percent = percent;
            this.highlight = highlight;
        }
    }

    private final List<Bar> bars = new ArrayList<>();
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;

    public BarChartView(Context context) {
        this(context, null);
    }

    public BarChartView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        trackPaint.setColor(Color.parseColor("#EEF3FA"));
        textPaint.setColor(Color.parseColor("#1B1F24"));
        textPaint.setTextSize(14 * getResources().getDisplayMetrics().scaledDensity);
    }

    public void setBars(List<Bar> data) {
        bars.clear();
        bars.addAll(data);
        requestLayout();
        invalidate();
    }

    private float rowHeight() {
        return 56 * density;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        int h = (int) (Math.max(1, bars.size()) * rowHeight() + 8 * density);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        double max = 0;
        for (Bar b : bars) max = Math.max(max, b.value);
        float width = getWidth();
        float radius = 6 * density;
        for (int i = 0; i < bars.size(); i++) {
            Bar b = bars.get(i);
            float top = i * rowHeight();
            canvas.drawText(b.label, 0, top + 18 * density, textPaint);
            String value = b.value + " (" + String.valueOf(b.percent).replace('.', ',') + " %)";
            float vw = textPaint.measureText(value);
            canvas.drawText(value, width - vw, top + 18 * density, textPaint);
            RectF track = new RectF(0, top + 26 * density, width, top + 44 * density);
            canvas.drawRoundRect(track, radius, radius, trackPaint);
            float fill = max == 0 ? 0 : (float) (b.value / max) * width;
            barPaint.setColor(Color.parseColor(b.highlight ? "#F2B705" : "#1F4E8C"));
            if (fill > 0) canvas.drawRoundRect(new RectF(0, track.top, Math.max(fill, 2 * radius), track.bottom), radius, radius, barPaint);
        }
    }
}
