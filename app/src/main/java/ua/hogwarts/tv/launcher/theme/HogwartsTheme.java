package ua.hogwarts.tv.launcher.theme;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;

/**
 * Harry Potter Warner Bros. Film Aesthetic design tokens
 * (Stuart Craig production design, Michael Seresin / Bruno Delbonnel / Eduardo Serra cinematography).
 * Deep Scottish Highland teal-obsidian slate, moonlit silver typography, warm Great Hall candlelight amber,
 * Patronus/Goblet-of-Fire ice-blue spell glow, and Philosopher + Montserrat cinema typography.
 */
public final class HogwartsTheme {
    private HogwartsTheme() {}

    public static final int COLOR_BG = Color.parseColor("#081018");
    public static final int COLOR_INK = Color.parseColor("#0c1722");
    public static final int COLOR_PAPER = Color.parseColor("#e6eff7");
    public static final int COLOR_ACCENT = Color.parseColor("#e6b655");
    public static final int COLOR_GOLD = Color.parseColor("#f3d68b");
    public static final int COLOR_SILVER = Color.parseColor("#c9d9e8");
    public static final int COLOR_MAGIC_BLUE = Color.parseColor("#6bc5ff");
    public static final int COLOR_CRIMSON = Color.parseColor("#a83232");
    public static final int COLOR_EMERALD = Color.parseColor("#4d9a7a");
    public static final int COLOR_MUTED = Color.parseColor("#8ea5ba");
    public static final int COLOR_MUTED_LIGHT = Color.parseColor("#c2d4e4");
    public static final int COLOR_WHITE = Color.WHITE;
    public static final int COLOR_PANEL_START = Color.parseColor("#111e2b");
    public static final int COLOR_PANEL_END = Color.parseColor("#081018");
    public static final int COLOR_CARD_BG = Color.parseColor("#0f1b27");
    public static final int COLOR_CARD_ACTIVE = Color.parseColor("#1a2d40");
    public static final int COLOR_CARD_BORDER = Color.parseColor("#e6b655");
    public static final int COLOR_BUTTON_BG = Color.parseColor("#122130");
    public static final int COLOR_BUTTON_FOCUS = Color.parseColor("#1e354a");
    public static final int COLOR_TRANSLUCENT_DARK = Color.parseColor("#8c081018");

    private static Typeface uiRegular;
    private static Typeface uiBold;
    private static Typeface displayRegular;
    private static Typeface displayBold;
    private static Typeface displayItalicBold;

    public static synchronized Typeface getUi(Context context) {
        if (uiRegular == null) {
            try {
                uiRegular = Typeface.createFromAsset(context.getAssets(), "fonts/Montserrat.ttf");
            } catch (Exception e) {
                uiRegular = Typeface.SANS_SERIF;
            }
        }
        return uiRegular;
    }

    public static synchronized Typeface getUiBold(Context context) {
        if (uiBold == null) {
            try {
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    uiBold = new Typeface.Builder(context.getAssets(), "fonts/Montserrat.ttf")
                            .setFontVariationSettings("'wght' 700")
                            .build();
                }
            } catch (Exception ignored) {}
            if (uiBold == null) {
                try {
                    uiBold = Typeface.create(getUi(context), Typeface.BOLD);
                } catch (Exception e) {
                    uiBold = getUi(context);
                }
            }
        }
        return uiBold != null ? uiBold : getUi(context);
    }

    public static synchronized Typeface getDisplay(Context context) {
        if (displayRegular == null) {
            try {
                displayRegular = Typeface.createFromAsset(context.getAssets(), "fonts/Philosopher-Regular.ttf");
            } catch (Exception e) {
                displayRegular = Typeface.SERIF;
            }
        }
        return displayRegular;
    }

    public static synchronized Typeface getDisplayBold(Context context) {
        if (displayBold == null) {
            try {
                displayBold = Typeface.createFromAsset(context.getAssets(), "fonts/Philosopher-Bold.ttf");
            } catch (Exception e) {
                displayBold = Typeface.create(getDisplay(context), Typeface.BOLD);
            }
        }
        return displayBold != null ? displayBold : getDisplay(context);
    }

    public static synchronized Typeface getDisplayItalicBold(Context context) {
        if (displayItalicBold == null) {
            try {
                displayItalicBold = Typeface.createFromAsset(context.getAssets(), "fonts/Philosopher-BoldItalic.ttf");
            } catch (Exception e) {
                displayItalicBold = Typeface.create(getDisplayBold(context), Typeface.BOLD_ITALIC);
            }
        }
        return displayItalicBold != null ? displayItalicBold : getDisplayBold(context);
    }

    public static int dp(Context context, float value) {
        return (int) TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, context.getResources().getDisplayMetrics()
        );
    }

    public static GradientDrawable createPanelBackground() {
        GradientDrawable gd = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{COLOR_PANEL_START, COLOR_PANEL_END}
        );
        gd.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        return gd;
    }

    public static GradientDrawable createRoundedBorder(int bgColor, int borderColor, float radiusPx, float strokePx) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(bgColor);
        gd.setCornerRadius(radiusPx);
        if (strokePx > 0) {
            gd.setStroke((int) strokePx, borderColor);
        }
        return gd;
    }
}
