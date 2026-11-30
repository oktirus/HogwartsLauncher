package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.*;
import android.util.AttributeSet;
import android.view.View;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

/**
 * Custom vector icon view rendering classic Hogwarts book-engraved glyphs on Canvas.
 */
public class GlyphIconView extends View {
    public enum Glyph {
        BROOM_GAME,
        GRIMOIRE,
        CHAPTERS,
        WAND_STAR,
        CLOSE,
        HOGWARTS_CREST,
        ARROW_UP,
        ARROW_DOWN,
        WAX_SEAL
    }

    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private Glyph glyph = Glyph.BROOM_GAME;
    private int iconColor = HogwartsTheme.COLOR_PAPER;

    public GlyphIconView(Context context) {
        super(context);
        init();
    }

    public GlyphIconView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(1.8f);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        strokePaint.setColor(iconColor);

        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(iconColor);
    }

    public void setGlyph(Glyph glyph) {
        this.glyph = glyph;
        invalidate();
    }

    public void setIconColor(int color) {
        this.iconColor = color;
        strokePaint.setColor(color);
        fillPaint.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        canvas.save();
        float scale = Math.min(w, h) / 24f;
        canvas.translate((w - 24f * scale) / 2f, (h - 24f * scale) / 2f);
        canvas.scale(scale, scale);

        strokePaint.setStrokeWidth(1.75f);

        switch (glyph) {
            case BROOM_GAME:
                // Winged Golden Snitch icon for mini-game
                canvas.drawCircle(12, 13, 3.6f, strokePaint);
                path.reset();
                // Left wing
                path.moveTo(8.8f, 11.8f);
                path.quadTo(4.2f, 9.2f, 2.0f, 6.2f);
                path.quadTo(4.5f, 11.8f, 8.2f, 13.6f);
                // Right wing
                path.moveTo(15.2f, 11.8f);
                path.quadTo(19.8f, 9.2f, 22.0f, 6.2f);
                path.quadTo(19.5f, 11.8f, 15.8f, 13.6f);
                canvas.drawPath(path, strokePaint);
                canvas.drawCircle(12, 13, 1.1f, fillPaint);
                break;

            case GRIMOIRE:
                // Open antique Hogwarts book / grimoire for Settings
                path.reset();
                path.moveTo(12, 6.5f);
                path.quadTo(7.5f, 4.5f, 3, 6.0f);
                path.lineTo(3, 18.5f);
                path.quadTo(7.5f, 17.0f, 12, 19.0f);
                path.quadTo(16.5f, 17.0f, 21, 18.5f);
                path.lineTo(21, 6.0f);
                path.quadTo(16.5f, 4.5f, 12, 6.5f);
                canvas.drawPath(path, strokePaint);
                canvas.drawLine(12, 6.5f, 12, 19.0f, strokePaint);
                canvas.drawLine(6, 10, 9.5f, 10.6f, strokePaint);
                canvas.drawLine(6, 13.5f, 9.5f, 14.1f, strokePaint);
                canvas.drawLine(18, 10, 14.5f, 10.6f, strokePaint);
                canvas.drawLine(18, 13.5f, 14.5f, 14.1f, strokePaint);
                break;

            case CHAPTERS:
                // Framed illustrated book plate for Scenes / Wallpapers
                path.reset();
                path.moveTo(3, 16);
                path.lineTo(3, 3.5f);
                path.lineTo(18.5f, 3.5f);
                canvas.drawPath(path, strokePaint);

                path.reset();
                path.addRoundRect(6.5f, 6.5f, 21f, 20.5f, 1.5f, 1.5f, Path.Direction.CW);
                canvas.drawPath(path, strokePaint);

                // Crescent moon + Gothic castle turret silhouette
                canvas.drawCircle(16.8f, 10.5f, 1.4f, fillPaint);
                path.reset();
                path.moveTo(7.5f, 18.5f);
                path.lineTo(10.5f, 13.5f);
                path.lineTo(12.2f, 15.8f);
                path.lineTo(14.5f, 12.2f);
                path.lineTo(16.8f, 16.2f);
                path.lineTo(20f, 18.5f);
                canvas.drawPath(path, strokePaint);
                break;

            case WAND_STAR:
                // Four-pointed enchanted book star + spark dots for Spells
                path.reset();
                path.moveTo(12, 2.2f);
                path.quadTo(13.2f, 10.8f, 21.8f, 12f);
                path.quadTo(13.2f, 13.2f, 12, 21.8f);
                path.quadTo(10.8f, 13.2f, 2.2f, 12f);
                path.quadTo(10.8f, 10.8f, 12, 2.2f);
                path.close();
                canvas.drawPath(path, strokePaint);
                canvas.drawCircle(18.5f, 5.5f, 1.1f, fillPaint);
                canvas.drawCircle(5.5f, 18.5f, 0.9f, fillPaint);
                break;

            case CLOSE:
                canvas.drawLine(5.5f, 5.5f, 18.5f, 18.5f, strokePaint);
                canvas.drawLine(5.5f, 18.5f, 18.5f, 5.5f, strokePaint);
                break;

            case ARROW_UP:
                canvas.drawLine(12, 19, 12, 5, strokePaint);
                path.reset();
                path.moveTo(6, 11);
                path.lineTo(12, 5);
                path.lineTo(18, 11);
                canvas.drawPath(path, strokePaint);
                break;

            case ARROW_DOWN:
                canvas.drawLine(12, 5, 12, 19, strokePaint);
                path.reset();
                path.moveTo(6, 13);
                path.lineTo(12, 19);
                path.lineTo(18, 13);
                canvas.drawPath(path, strokePaint);
                break;

            case WAX_SEAL:
                // Antique scalloped Hogwarts wax seal with diamond star
                canvas.drawCircle(12, 12, 8.8f, strokePaint);
                path.reset();
                path.moveTo(12, 6.2f);
                path.lineTo(14.0f, 10.2f);
                path.lineTo(17.8f, 12f);
                path.lineTo(14.0f, 13.8f);
                path.lineTo(12, 17.8f);
                path.lineTo(10.0f, 13.8f);
                path.lineTo(6.2f, 12f);
                path.lineTo(10.0f, 10.2f);
                path.close();
                canvas.drawPath(path, fillPaint);
                break;

            case HOGWARTS_CREST:
                // Classic book-engraved Gothic shield crest
                path.reset();
                path.moveTo(12, 2.5f);
                path.lineTo(19.5f, 5.2f);
                path.lineTo(19.5f, 12.2f);
                path.quadTo(19.5f, 18.5f, 12, 21.8f);
                path.quadTo(4.5f, 18.5f, 4.5f, 12.2f);
                path.lineTo(4.5f, 5.2f);
                path.close();
                canvas.drawPath(path, strokePaint);
                // Inner four-pointed star
                path.reset();
                path.moveTo(12, 7.0f);
                path.lineTo(13.5f, 10.7f);
                path.lineTo(17.0f, 12.0f);
                path.lineTo(13.5f, 13.3f);
                path.lineTo(12, 17.0f);
                path.lineTo(10.5f, 13.3f);
                path.lineTo(7.0f, 12.0f);
                path.lineTo(10.5f, 10.7f);
                path.close();
                canvas.drawPath(path, fillPaint);
                break;
        }

        canvas.restore();
    }
}
