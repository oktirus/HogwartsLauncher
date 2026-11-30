package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

public class ToastOverlay extends FrameLayout {
    private final TextView messageView;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideRunnable = () -> setVisibility(GONE);

    public ToastOverlay(Context context) {
        super(context);
        setVisibility(GONE);

        messageView = new TextView(context);
        messageView.setTextColor(Color.parseColor("#231811"));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(HogwartsTheme.COLOR_PAPER);
        bg.setCornerRadius(dp(6));
        bg.setStroke(dp(1), HogwartsTheme.COLOR_ACCENT);
        messageView.setBackground(bg);
        messageView.setTypeface(HogwartsTheme.getUiBold(context));
        messageView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        messageView.setPadding(dp(22), dp(12), dp(22), dp(12));
        messageView.setGravity(Gravity.CENTER);

        LayoutParams lp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = dp(32);
        addView(messageView, lp);
    }

    public void show(String message, long durationMs) {
        handler.removeCallbacks(hideRunnable);
        messageView.setText(message);
        setVisibility(VISIBLE);
        handler.postDelayed(hideRunnable, durationMs);
    }

    public void hide() {
        handler.removeCallbacks(hideRunnable);
        setVisibility(GONE);
    }

    private int dp(int value) {
        return HogwartsTheme.dp(getContext(), value);
    }
}
