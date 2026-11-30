package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.View;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

/**
 * Cinematic Hogwarts chapter hero title using Philosopher Bold (line 1, moonlit silver)
 * and Philosopher Bold Italic (line 2, warm candlelight gold).
 */
public class HeroTitleView extends View {
    private final Paint line1Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line2Paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private String line1 = "Світло";
    private String line2 = "у темряві.";
    private final Rect bounds1 = new Rect();
    private final Rect bounds2 = new Rect();

    public HeroTitleView(Context context) {
        super(context);
        init();
    }

    public HeroTitleView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        line1Paint.setTypeface(HogwartsTheme.getDisplayBold(getContext()));
        line1Paint.setFakeBoldText(false);
        line1Paint.setLetterSpacing(0.03f);
        line1Paint.setColor(HogwartsTheme.COLOR_PAPER);
        line1Paint.setShadowLayer(20f, 0f, 4f, 0xcc040a10);

        line2Paint.setTypeface(HogwartsTheme.getDisplayItalicBold(getContext()));
        line2Paint.setFakeBoldText(false);
        line2Paint.setLetterSpacing(0.02f);
        line2Paint.setColor(HogwartsTheme.COLOR_GOLD);
        line2Paint.setShadowLayer(20f, 0f, 4f, 0xcc040a10);
    }

    public void setTitle(String htmlTitle) {
        if (htmlTitle == null || htmlTitle.isEmpty()) {
            line1 = "";
            line2 = "";
        } else {
            String clean = htmlTitle.replace("</em>", "");
            if (clean.contains("<br>")) {
                String[] parts = clean.split("<br>", 2);
                line1 = parts[0].replace("<em>", "").trim();
                line2 = parts[1].replace("<em>", "").trim();
            } else if (clean.contains("<em>")) {
                String[] parts = clean.split("<em>", 2);
                line1 = parts[0].trim();
                line2 = parts[1].trim();
            } else {
                line1 = clean.trim();
                line2 = "";
            }
        }
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float textSize = HogwartsTheme.dp(getContext(), 74);
        float lineHeight = line2.isEmpty() ? 1.15f : 1.98f;
        int height = resolveSize((int) (textSize * lineHeight), heightMeasureSpec);
        textSize = Math.min(textSize, height / lineHeight);
        line1Paint.setTextSize(textSize);
        line2Paint.setTextSize(textSize * 0.98f);

        line1Paint.getTextBounds(line1, 0, line1.length(), bounds1);
        if (!line2.isEmpty()) {
            line2Paint.getTextBounds(line2, 0, line2.length(), bounds2);
        } else {
            bounds2.setEmpty();
        }

        int width = (int) (Math.max(bounds1.width(), bounds2.width()) + HogwartsTheme.dp(getContext(), 44));
        setMeasuredDimension(resolveSize(width, widthMeasureSpec), height);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float textSize = line1Paint.getTextSize();
        float y1 = textSize * 0.88f;
        canvas.drawText(line1, HogwartsTheme.dp(getContext(), 2), y1, line1Paint);

        if (!line2.isEmpty()) {
            float y2 = y1 + textSize * 0.86f;
            canvas.drawText(line2, HogwartsTheme.dp(getContext(), 6), y2, line2Paint);
        }
    }
}
