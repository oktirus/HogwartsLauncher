package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

/** Active spell shortcut button in dock header: colored dot + spell name + magic star glyph. */
public class SpellShortcutButton extends LinearLayout {
    private final View dotView;
    private final TextView nameView;
    private final GlyphIconView starIcon;
    private final RectF borderRect = new RectF();
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean isFocusedState = false;
    private int dotColor = HogwartsTheme.COLOR_ACCENT;

    public SpellShortcutButton(Context context) {
        this(context, null);
    }

    public SpellShortcutButton(Context context, AttributeSet attrs) {
        super(context, attrs);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setWillNotDraw(false);

        int padH = HogwartsTheme.dp(context, 8);
        int padV = HogwartsTheme.dp(context, 5);
        setPadding(padH, padV, padH, padV);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(HogwartsTheme.dp(context, 1.2f));
        borderPaint.setColor(HogwartsTheme.COLOR_ACCENT);

        bgPaint.setStyle(Paint.Style.FILL);
        bgPaint.setColor(Color.parseColor("#883a293d"));

        dotView = new View(context) {
            private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override
            protected void onDraw(Canvas canvas) {
                p.setColor(dotColor);
                canvas.drawCircle(getWidth() / 2f, getHeight() / 2f, getWidth() / 2f, p);
            }
        };
        int dotSize = HogwartsTheme.dp(context, 6);
        addView(dotView, new LayoutParams(dotSize, dotSize));

        nameView = new TextView(context);
        nameView.setTypeface(HogwartsTheme.getUiBold(context));
        nameView.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        nameView.setTextSize(11);
        LayoutParams nLp = new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nLp.setMargins(HogwartsTheme.dp(context, 6), 0, HogwartsTheme.dp(context, 6), 0);
        addView(nameView, nLp);

        starIcon = new GlyphIconView(context);
        starIcon.setGlyph(GlyphIconView.Glyph.WAND_STAR);
        starIcon.setIconColor(HogwartsTheme.COLOR_ACCENT);
        int sSize = HogwartsTheme.dp(context, 16);
        addView(starIcon, new LayoutParams(sSize, sSize));

        setOnFocusChangeListener((v, hasFocus) -> {
            isFocusedState = hasFocus;
            invalidate();
        });
    }

    public void setTechnique(String name, int color) {
        nameView.setText(name);
        this.dotColor = color;
        starIcon.setIconColor(color);
        dotView.invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (isFocusedState) {
            float s = borderPaint.getStrokeWidth();
            borderRect.set(s, s, getWidth() - s, getHeight() - s);
            float r = HogwartsTheme.dp(getContext(), 6);
            canvas.drawRoundRect(borderRect, r, r, bgPaint);
            canvas.drawRoundRect(borderRect, r, r, borderPaint);
        }
        super.onDraw(canvas);
    }
}
