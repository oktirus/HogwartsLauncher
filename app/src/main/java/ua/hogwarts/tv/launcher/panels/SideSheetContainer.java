package ua.hogwarts.tv.launcher.panels;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.views.GlyphIconView;

/**
 * Illustrated book folio side-sheet container sliding from the right
 * with antique burgundy-plum leather gradient, gilded book-foil left rim,
 * Philosopher cinema chapter heading, and close button.
 */
public class SideSheetContainer extends FrameLayout {
    public interface OnCloseListener {
        void onClose();
    }

    private final boolean isWide;
    private final FrameLayout sheetLayout;
    private final TextView subtitleView;
    private final TextView titleView;
    private final FrameLayout closeButton;
    private final FrameLayout bodyContainer;

    private final Paint scrimPaint = new Paint();
    private final Paint goldRimPaint = new Paint();

    private OnCloseListener closeListener;

    public SideSheetContainer(Context context, boolean isWide, String subtitle, String title) {
        super(context);
        this.isWide = isWide;

        setFocusable(false);
        setFocusableInTouchMode(false);
        setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);

        scrimPaint.setColor(Color.parseColor("#a6071018"));
        goldRimPaint.setColor(HogwartsTheme.COLOR_ACCENT);
        goldRimPaint.setStrokeWidth(HogwartsTheme.dp(context, 2f));
        goldRimPaint.setStyle(Paint.Style.STROKE);

        setOnClickListener(v -> {
            if (closeListener != null) closeListener.onClose();
        });

        sheetLayout = new FrameLayout(context);
        sheetLayout.setClickable(true);

        GradientDrawable bg = new GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{HogwartsTheme.COLOR_PANEL_START, HogwartsTheme.COLOR_PANEL_END}
        );
        sheetLayout.setBackground(bg);
        sheetLayout.setPadding(
                HogwartsTheme.dp(context, 36),
                HogwartsTheme.dp(context, 30),
                HogwartsTheme.dp(context, 36),
                HogwartsTheme.dp(context, 24)
        );

        LinearLayout verticalBox = new LinearLayout(context);
        verticalBox.setOrientation(LinearLayout.VERTICAL);

        LinearLayout headerLayout = new LinearLayout(context);
        headerLayout.setOrientation(LinearLayout.HORIZONTAL);
        headerLayout.setGravity(Gravity.CENTER_VERTICAL);
        headerLayout.setPadding(0, 0, 0, HogwartsTheme.dp(context, 10));

        LinearLayout titleCol = new LinearLayout(context);
        titleCol.setOrientation(LinearLayout.VERTICAL);

        subtitleView = new TextView(context);
        subtitleView.setText(subtitle != null ? subtitle : "Гоґвортс · Кінохроніки");
        subtitleView.setTextColor(HogwartsTheme.COLOR_GOLD);
        subtitleView.setTextSize(11);
        subtitleView.setTypeface(HogwartsTheme.getUiBold(context));
        titleCol.addView(subtitleView);

        titleView = new TextView(context);
        titleView.setText(title);
        titleView.setTextColor(HogwartsTheme.COLOR_PAPER);
        titleView.setTextSize(34);
        titleView.setTypeface(HogwartsTheme.getDisplayBold(context));
        titleCol.addView(titleView);

        headerLayout.addView(titleCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        closeButton = new FrameLayout(context);
        int cbSize = HogwartsTheme.dp(context, 38);
        closeButton.setLayoutParams(new LinearLayout.LayoutParams(cbSize, cbSize));
        closeButton.setFocusable(true);

        GradientDrawable cbBg = new GradientDrawable();
        cbBg.setColor(Color.parseColor("#55122130"));
        cbBg.setCornerRadius(HogwartsTheme.dp(context, 6));
        cbBg.setStroke(HogwartsTheme.dp(context, 1), Color.parseColor("#55e6b84c"));
        closeButton.setBackground(cbBg);

        GlyphIconView closeIcon = new GlyphIconView(context);
        closeIcon.setGlyph(GlyphIconView.Glyph.CLOSE);
        closeIcon.setIconColor(HogwartsTheme.COLOR_PAPER);
        int iconSize = HogwartsTheme.dp(context, 16);
        closeButton.addView(closeIcon, new FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER));

        closeButton.setOnClickListener(v -> {
            if (closeListener != null) closeListener.onClose();
        });

        closeButton.setOnFocusChangeListener((v, hasFocus) -> {
            GradientDrawable d = new GradientDrawable();
            d.setColor(hasFocus ? HogwartsTheme.COLOR_BUTTON_FOCUS : Color.parseColor("#55122130"));
            d.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
            d.setStroke(HogwartsTheme.dp(getContext(), hasFocus ? 2 : 1),
                    hasFocus ? HogwartsTheme.COLOR_ACCENT : Color.parseColor("#55e6b84c"));
            v.setBackground(d);
        });

        headerLayout.addView(closeButton);
        verticalBox.addView(headerLayout);

        View goldRule = new View(context);
        goldRule.setBackgroundColor(Color.parseColor("#33e6b84c"));
        LinearLayout.LayoutParams ruleLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, HogwartsTheme.dp(context, 1));
        ruleLp.bottomMargin = HogwartsTheme.dp(context, 14);
        verticalBox.addView(goldRule, ruleLp);

        bodyContainer = new FrameLayout(context);
        verticalBox.addView(bodyContainer, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f
        ));

        sheetLayout.addView(verticalBox, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ));

        addView(sheetLayout);
    }

    public void setOnCloseListener(OnCloseListener listener) {
        this.closeListener = listener;
    }

    public void setTitle(String title) {
        titleView.setText(title);
    }

    public void setBodyView(View view) {
        bodyContainer.removeAllViews();
        if (view != null) {
            bodyContainer.addView(view, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ));
        }
    }

    public View getCloseButton() {
        return closeButton;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);

        if (w > 0) {
            int sheetW = isWide
                    ? Math.min(HogwartsTheme.dp(getContext(), 1050), (int) (w * 0.95f))
                    : Math.min(HogwartsTheme.dp(getContext(), 680), (int) (w * 0.94f));
            LayoutParams lp = (LayoutParams) sheetLayout.getLayoutParams();
            if (lp != null) {
                lp.width = sheetW;
                lp.height = LayoutParams.MATCH_PARENT;
                lp.gravity = Gravity.END;
                sheetLayout.setLayoutParams(lp);
            }
        }

        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        int sheetLeft = sheetLayout.getLeft();
        if (sheetLeft > 0) {
            canvas.drawRect(0, 0, sheetLeft, getHeight(), scrimPaint);
            canvas.drawLine(sheetLeft, 0, sheetLeft, getHeight(), goldRimPaint);
        }
        super.dispatchDraw(canvas);
    }
}
