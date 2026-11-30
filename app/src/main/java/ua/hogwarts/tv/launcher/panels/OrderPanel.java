package ua.hogwarts.tv.launcher.panels;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import ua.hogwarts.tv.launcher.R;
import ua.hogwarts.tv.launcher.apps.AppManager;
import ua.hogwarts.tv.launcher.model.AppItem;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.views.DockView;
import ua.hogwarts.tv.launcher.views.GlyphIconView;

import java.util.List;

/** Favorite ordering side-sheet ("Порядок обраного") with D-pad up/down/remove actions. */
public class OrderPanel extends FrameLayout {
    public interface OnOrderActionListener {
        void onBackToLibraryRequested();
        void onCloseRequested();
    }

    private final AppManager appManager;
    private final DockView dockView;
    private final SideSheetContainer sheetContainer;
    private final LinearLayout listContainer;
    private final TextView countView;

    private OnOrderActionListener listener;
    private String focusTargetPackage = null;
    private boolean focusTargetIsDown = false;

    public OrderPanel(Context context, AppManager appManager, DockView dockView) {
        super(context);
        this.appManager = appManager;
        this.dockView = dockView;

        sheetContainer = new SideSheetContainer(context, false, "Гоґвортс · Кінохроніки", "Порядок обраного");
        sheetContainer.setOnCloseListener(() -> {
            if (listener != null) listener.onCloseRequested();
        });

        ScrollView scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView note = new TextView(context);
        note.setText("Стрілки ↑ та ↓ змінюють позицію застосунку, а ✕ прибирає з обраного. Перші шість позицій видно на головному екрані. Зміни зберігаються одразу.");
        note.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        note.setTextSize(11);
        note.setTypeface(HogwartsTheme.getUi(context));
        note.setPadding(0, 0, 0, HogwartsTheme.dp(context, 8));
        content.addView(note);

        countView = new TextView(context);
        countView.setTextColor(HogwartsTheme.COLOR_GOLD);
        countView.setTextSize(12);
        countView.setTypeface(HogwartsTheme.getUiBold(context));
        countView.setPadding(0, 0, 0, HogwartsTheme.dp(context, 14));
        content.addView(countView);

        listContainer = new LinearLayout(context);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        content.addView(listContainer);

        TextView backLink = new TextView(context);
        backLink.setText("До бібліотеки застосунків →");
        backLink.setTextColor(HogwartsTheme.COLOR_GOLD);
        backLink.setTextSize(13);
        backLink.setTypeface(HogwartsTheme.getUiBold(context));
        backLink.setFocusable(true);
        backLink.setFocusableInTouchMode(true);
        backLink.setClickable(true);
        backLink.setPadding(0, HogwartsTheme.dp(context, 18), 0, HogwartsTheme.dp(context, 24));
        backLink.setOnClickListener(v -> {
            if (listener != null) listener.onBackToLibraryRequested();
        });
        backLink.setOnFocusChangeListener((v, hasFocus) -> {
            backLink.setTextColor(hasFocus ? HogwartsTheme.COLOR_ACCENT : HogwartsTheme.COLOR_GOLD);
        });
        content.addView(backLink);

        scrollView.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        sheetContainer.setBodyView(scrollView);
        addView(sheetContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setOnOrderActionListener(OnOrderActionListener listener) {
        this.listener = listener;
    }

    public void renderList() { renderOrderList(); }

    public void renderOrderList() {
        listContainer.removeAllViews();
        List<AppItem> favorites = appManager.getPinnedApps();
        countView.setText("Обраних застосунків: " + favorites.size() + ".");

        int count = favorites.size();
        View viewToFocus = null;

        for (int i = 0; i < count; i++) {
            AppItem app = favorites.get(i);
            LinearLayout row = createOrderRow(app, i + 1, i == 0, i == count - 1, i < 6);
            listContainer.addView(row);

            if (app.getPackageName().equals(focusTargetPackage)) {
                View preferred = focusTargetIsDown ? row.findViewById(R.id.order_down) : row.findViewById(R.id.order_up);
                if (preferred != null && preferred.isFocusable()) {
                    viewToFocus = preferred;
                } else {
                    View alternate = focusTargetIsDown ? row.findViewById(R.id.order_up) : row.findViewById(R.id.order_down);
                    if (alternate != null && alternate.isFocusable()) viewToFocus = alternate;
                    else viewToFocus = row.findViewById(R.id.order_remove);
                }
            }
        }

        if (viewToFocus != null) {
            final View fView = viewToFocus;
            post(fView::requestFocus);
        } else if (favorites.isEmpty()) {
            post(() -> sheetContainer.getCloseButton().requestFocus());
        }
        focusTargetPackage = null;
    }

    private LinearLayout createOrderRow(AppItem app, int position, boolean isFirst, boolean isLast, boolean isTopSix) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(HogwartsTheme.dp(getContext(), 14), HogwartsTheme.dp(getContext(), 10),
                HogwartsTheme.dp(getContext(), 14), HogwartsTheme.dp(getContext(), 10));

        GradientDrawable gd = new GradientDrawable();
        gd.setColor(HogwartsTheme.COLOR_CARD_BG);
        gd.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
        gd.setStroke(HogwartsTheme.dp(getContext(), 1), Color.parseColor("#33e6b84c"));
        row.setBackground(gd);

        TextView numView = new TextView(getContext());
        numView.setText(String.valueOf(position));
        numView.setTextColor(HogwartsTheme.COLOR_GOLD);
        numView.setTextSize(13);
        numView.setTypeface(HogwartsTheme.getUiBold(getContext()));
        numView.setPadding(0, 0, HogwartsTheme.dp(getContext(), 14), 0);
        row.addView(numView);

        ImageView iconView = new ImageView(getContext());
        int iconSize = HogwartsTheme.dp(getContext(), 36);
        row.addView(iconView, new LinearLayout.LayoutParams(iconSize, iconSize));
        if (app.getSystemIcon() != null) iconView.setImageDrawable(app.getSystemIcon());

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);
        textCol.setPadding(HogwartsTheme.dp(getContext(), 12), 0, HogwartsTheme.dp(getContext(), 12), 0);

        TextView titleView = new TextView(getContext());
        titleView.setText(app.getName());
        titleView.setTextColor(HogwartsTheme.COLOR_PAPER);
        titleView.setTextSize(13);
        titleView.setTypeface(HogwartsTheme.getUiBold(getContext()));
        textCol.addView(titleView);

        TextView subView = new TextView(getContext());
        subView.setText(isTopSix ? "На головному екрані" : "У бібліотеці");
        subView.setTextColor(isTopSix ? HogwartsTheme.COLOR_EMERALD : HogwartsTheme.COLOR_MUTED);
        subView.setTextSize(10);
        subView.setTypeface(HogwartsTheme.getUi(getContext()));
        textCol.addView(subView);

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        FrameLayout upBtn = createArrowButton(GlyphIconView.Glyph.ARROW_UP, isFirst, () -> {
            focusTargetPackage = app.getPackageName();
            focusTargetIsDown = false;
            appManager.moveFavorite(app.getPackageName(), -1);
            if (dockView != null) dockView.render();
            renderOrderList();
        });
        upBtn.setId(R.id.order_up);
        row.addView(upBtn);

        FrameLayout downBtn = createArrowButton(GlyphIconView.Glyph.ARROW_DOWN, isLast, () -> {
            focusTargetPackage = app.getPackageName();
            focusTargetIsDown = true;
            appManager.moveFavorite(app.getPackageName(), 1);
            if (dockView != null) dockView.render();
            renderOrderList();
        });
        downBtn.setId(R.id.order_down);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(
                HogwartsTheme.dp(getContext(), 36), HogwartsTheme.dp(getContext(), 36)
        );
        dLp.setMargins(HogwartsTheme.dp(getContext(), 8), 0, 0, 0);
        downBtn.setLayoutParams(dLp);
        row.addView(downBtn);

        FrameLayout removeBtn = createArrowButton(GlyphIconView.Glyph.CLOSE, false, () -> {
            List<AppItem> favorites = appManager.getPinnedApps();
            String nextFocusPkg = null;
            if (favorites != null && favorites.size() > 1) {
                int appIdx = -1;
                for (int i = 0; i < favorites.size(); i++) {
                    if (favorites.get(i).getPackageName().equals(app.getPackageName())) { appIdx = i; break; }
                }
                if (appIdx >= 0) {
                    if (appIdx < favorites.size() - 1) nextFocusPkg = favorites.get(appIdx + 1).getPackageName();
                    else if (appIdx > 0) nextFocusPkg = favorites.get(appIdx - 1).getPackageName();
                }
            }
            focusTargetPackage = nextFocusPkg;
            focusTargetIsDown = false;
            appManager.togglePin(app.getPackageName());
            if (dockView != null) dockView.render();
            renderOrderList();
        });
        LinearLayout.LayoutParams rmLp = new LinearLayout.LayoutParams(
                HogwartsTheme.dp(getContext(), 36), HogwartsTheme.dp(getContext(), 36)
        );
        rmLp.setMargins(HogwartsTheme.dp(getContext(), 8), 0, 0, 0);
        removeBtn.setLayoutParams(rmLp);
        removeBtn.setId(R.id.order_remove);
        row.addView(removeBtn);

        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rLp.setMargins(0, HogwartsTheme.dp(getContext(), 4), 0, HogwartsTheme.dp(getContext(), 4));
        row.setLayoutParams(rLp);
        return row;
    }

    private FrameLayout createArrowButton(GlyphIconView.Glyph glyph, boolean disabled, Runnable action) {
        FrameLayout btn = new FrameLayout(getContext());
        int size = HogwartsTheme.dp(getContext(), 36);
        btn.setLayoutParams(new LinearLayout.LayoutParams(size, size));
        btn.setFocusable(!disabled);
        btn.setFocusableInTouchMode(!disabled);
        btn.setClickable(!disabled);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(HogwartsTheme.COLOR_BUTTON_BG);
        bg.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
        bg.setStroke(HogwartsTheme.dp(getContext(), 1), Color.parseColor("#44e6b84c"));
        btn.setBackground(bg);

        GlyphIconView icon = new GlyphIconView(getContext());
        icon.setGlyph(glyph);
        icon.setIconColor(disabled ? Color.parseColor("#44b5a89a") : HogwartsTheme.COLOR_PAPER);
        int iSize = HogwartsTheme.dp(getContext(), 16);
        btn.addView(icon, new FrameLayout.LayoutParams(iSize, iSize, Gravity.CENTER));

        if (!disabled) {
            btn.setOnClickListener(v -> action.run());
            btn.setOnFocusChangeListener((v, hasFocus) -> {
                GradientDrawable d = new GradientDrawable();
                d.setColor(hasFocus ? HogwartsTheme.COLOR_BUTTON_FOCUS : HogwartsTheme.COLOR_BUTTON_BG);
                d.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
                d.setStroke(HogwartsTheme.dp(getContext(), hasFocus ? 2 : 1),
                        hasFocus ? HogwartsTheme.COLOR_ACCENT : Color.parseColor("#44e6b84c"));
                v.setBackground(d);
            });
        } else {
            btn.setAlpha(0.35f);
        }
        return btn;
    }
}
