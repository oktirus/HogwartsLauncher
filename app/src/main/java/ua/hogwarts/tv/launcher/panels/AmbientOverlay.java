package ua.hogwarts.tv.launcher.panels;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.views.GlyphIconView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Calm ambient overlay ("Нічний Гоґвортс") hiding the Home shell
 * to display a single book-serif clock, date, and classic Hogwarts quote over the wallpaper.
 */
public class AmbientOverlay extends FrameLayout {
    public interface OnAmbientExitListener {
        void onAmbientExit();
    }

    private final TextView timeView;
    private final TextView dateView;
    private final FrameLayout exitBtn;
    private final Handler timeHandler = new Handler(Looper.getMainLooper());
    private OnAmbientExitListener exitListener;

    private final Runnable timeRunnable = new Runnable() {
        @Override
        public void run() {
            updateTime();
            timeHandler.postDelayed(this, 10000);
        }
    };

    public AmbientOverlay(Context context) {
        super(context);
        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{Color.parseColor("#a6071018"), Color.parseColor("#1a071018")}
        );
        setBackground(bg);
        setFocusable(true);
        setFocusableInTouchMode(true);
        setClickable(true);

        int padH = HogwartsTheme.dp(context, 56);
        int padV = HogwartsTheme.dp(context, 40);
        setPadding(padH, padV, padH, padV);

        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);

        LinearLayout brandBox = new LinearLayout(context);
        brandBox.setOrientation(LinearLayout.HORIZONTAL);
        brandBox.setGravity(Gravity.CENTER_VERTICAL);

        GlyphIconView crestIcon = new GlyphIconView(context);
        crestIcon.setGlyph(GlyphIconView.Glyph.HOGWARTS_CREST);
        crestIcon.setIconColor(HogwartsTheme.COLOR_ACCENT);
        int lSize = HogwartsTheme.dp(context, 24);
        brandBox.addView(crestIcon, new LinearLayout.LayoutParams(lSize, lSize));

        TextView brandText = new TextView(context);
        brandText.setText("Нічний Гоґвортс · Тиша Чорного озера");
        brandText.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        brandText.setTextSize(12);
        brandText.setTypeface(HogwartsTheme.getUi(context));
        brandText.setPadding(HogwartsTheme.dp(context, 10), 0, 0, 0);
        brandBox.addView(brandText);

        layout.addView(brandBox);

        View s1 = new View(context);
        layout.addView(s1, new LinearLayout.LayoutParams(1, 0, 1.0f));

        timeView = new TextView(context);
        timeView.setTextColor(HogwartsTheme.COLOR_PAPER);
        timeView.setTextSize(108);
        timeView.setTypeface(HogwartsTheme.getDisplayBold(context));
        timeView.setShadowLayer(25f, 0, 8f, Color.parseColor("#aa000000"));
        layout.addView(timeView);

        dateView = new TextView(context);
        dateView.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        dateView.setTextSize(16);
        dateView.setTypeface(HogwartsTheme.getUi(context));
        dateView.setPadding(0, HogwartsTheme.dp(context, 8), 0, 0);
        layout.addView(dateView);

        TextView quoteView = new TextView(context);
        quoteView.setText("«Щастя можна знайти навіть у найтемніші часи, якщо не забувати звертатися до світла.»");
        quoteView.setTextColor(HogwartsTheme.COLOR_GOLD);
        quoteView.setTextSize(22);
        quoteView.setMaxWidth(HogwartsTheme.dp(context, 490));
        quoteView.setTypeface(HogwartsTheme.getDisplayItalicBold(context));
        quoteView.setShadowLayer(12f, 0, 3f, Color.parseColor("#cc040a10"));
        quoteView.setPadding(0, HogwartsTheme.dp(context, 18), 0, 0);
        layout.addView(quoteView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        View s2 = new View(context);
        layout.addView(s2, new LinearLayout.LayoutParams(1, 0, 1.0f));

        exitBtn = new FrameLayout(context);
        exitBtn.setFocusable(true);
        exitBtn.setFocusableInTouchMode(true);
        exitBtn.setClickable(true);
        exitBtn.setPadding(HogwartsTheme.dp(context, 14), HogwartsTheme.dp(context, 8),
                HogwartsTheme.dp(context, 14), HogwartsTheme.dp(context, 8));

        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setColor(Color.parseColor("#66111e2b"));
        btnBg.setCornerRadius(HogwartsTheme.dp(context, 6));
        btnBg.setStroke(HogwartsTheme.dp(context, 1), Color.parseColor("#55e6b84c"));
        exitBtn.setBackground(btnBg);

        TextView exitText = new TextView(context);
        exitText.setText("OK / Back — повернутися");
        exitText.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        exitText.setTextSize(12);
        exitText.setTypeface(HogwartsTheme.getUi(context));
        exitBtn.addView(exitText);

        exitBtn.setOnClickListener(v -> exit());
        exitBtn.setOnFocusChangeListener((v, hasFocus) -> {
            GradientDrawable d = new GradientDrawable();
            d.setColor(hasFocus ? HogwartsTheme.COLOR_BUTTON_FOCUS : Color.parseColor("#66111e2b"));
            d.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
            d.setStroke(HogwartsTheme.dp(getContext(), hasFocus ? 2 : 1),
                    hasFocus ? HogwartsTheme.COLOR_ACCENT : Color.parseColor("#55e6b84c"));
            v.setBackground(d);
        });

        layout.addView(exitBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        addView(layout, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        setOnClickListener(v -> exit());
        updateTime();
    }

    public void setOnAmbientExitListener(OnAmbientExitListener listener) {
        this.exitListener = listener;
    }

    public void start() {
        setVisibility(VISIBLE);
        updateTime();
        timeHandler.removeCallbacks(timeRunnable);
        timeHandler.post(timeRunnable);
        post(exitBtn::requestFocus);
    }

    public void stop() {
        setVisibility(GONE);
        timeHandler.removeCallbacks(timeRunnable);
    }

    public void resume() {
        if (getVisibility() == VISIBLE) {
            updateTime();
            timeHandler.removeCallbacks(timeRunnable);
            timeHandler.post(timeRunnable);
            post(exitBtn::requestFocus);
        }
    }

    public void pause() {
        timeHandler.removeCallbacks(timeRunnable);
    }

    private void exit() {
        if (exitListener != null) exitListener.onAmbientExit();
    }

    private void updateTime() {
        Date now = new Date();
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", new Locale("uk", "UA"));
        SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d MMMM", new Locale("uk", "UA"));
        timeView.setText(timeFmt.format(now));
        dateView.setText(dateFmt.format(now));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateTime();
        timeHandler.postDelayed(timeRunnable, 10000);
        post(exitBtn::requestFocus);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        timeHandler.removeCallbacks(timeRunnable);
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_MENU) {
            exit();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}
