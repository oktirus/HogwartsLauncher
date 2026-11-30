package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

/** Outlined parchment-and-gold button for chapter selector and top bar actions. */
public class OutlinedGlyphButton extends LinearLayout {
    private final GlyphIconView iconView;
    private final TextView labelView;
    private final RectF borderRect = new RectF();
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean isFocusedState = false;
    private boolean isPill = false;
    private boolean isBorderless = false;
    private final int normalBorderColor = Color.parseColor("#55e6b84c");
    private final int focusedBorderColor = HogwartsTheme.COLOR_ACCENT;
    private final int normalBgColor = Color.parseColor("#7a1f1726");
    private final int focusedBgColor = Color.parseColor("#cc3a293d");
    private final float cornerRadius;

    public OutlinedGlyphButton(Context context) {
        this(context, null);
    }

    public OutlinedGlyphButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setWillNotDraw(false);

        cornerRadius = HogwartsTheme.dp(context, 8);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(HogwartsTheme.dp(context, 1.2f));
        bgPaint.setStyle(Paint.Style.FILL);

        int padH = HogwartsTheme.dp(context, 12);
        int padV = HogwartsTheme.dp(context, 7);
        setPadding(padH, padV, padH, padV);

        iconView = new GlyphIconView(context);
        int iconSize = HogwartsTheme.dp(context, 16);
        addView(iconView, new LayoutParams(iconSize, iconSize));

        labelView = new TextView(context);
        labelView.setTypeface(HogwartsTheme.getUiBold(context));
        labelView.setTextColor(HogwartsTheme.COLOR_PAPER);
        labelView.setTextSize(11);
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(HogwartsTheme.dp(context, 8), 0, 0, 0);
        addView(labelView, lp);
        labelView.setVisibility(GONE);

        setOnFocusChangeListener((v, hasFocus) -> {
            isFocusedState = hasFocus;
            iconView.setIconColor(hasFocus ? HogwartsTheme.COLOR_ACCENT : HogwartsTheme.COLOR_PAPER);
            invalidate();
        });
    }

    public void setPill(boolean pill) {
        this.isPill = pill;
        invalidate();
    }

    public void setBorderless(boolean borderless) {
        this.isBorderless = borderless;
        if (borderless) {
            int p = HogwartsTheme.dp(getContext(), 7);
            setPadding(p, p, p, p);
        }
        invalidate();
    }

    public void setGlyph(GlyphIconView.Glyph glyph) {
        iconView.setGlyph(glyph);
    }

    public void setText(String text) {
        if (text != null && !text.isEmpty()) {
            labelView.setText(text);
            labelView.setVisibility(VISIBLE);
        } else {
            labelView.setVisibility(GONE);
        }
    }

    public void setIconSize(int sizeDp) {
        int px = HogwartsTheme.dp(getContext(), sizeDp);
        iconView.setLayoutParams(new LayoutParams(px, px));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isBorderless && !isFocusedState) {
            super.onDraw(canvas);
            return;
        }

        float stroke = borderPaint.getStrokeWidth();
        borderRect.set(stroke, stroke, getWidth() - stroke, getHeight() - stroke);
        float r = isPill ? (getHeight() / 2f) : cornerRadius;

        if (!isBorderless || isFocusedState) {
            bgPaint.setColor(isFocusedState ? focusedBgColor : normalBgColor);
            canvas.drawRoundRect(borderRect, r, r, bgPaint);

            borderPaint.setColor(isFocusedState ? focusedBorderColor : normalBorderColor);
            canvas.drawRoundRect(borderRect, r, r, borderPaint);
        }

        super.onDraw(canvas);
    }
}
