package ua.hogwarts.tv.launcher.panels;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.*;

import ua.hogwarts.tv.launcher.apps.AppManager;
import ua.hogwarts.tv.launcher.model.AppItem;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.views.DockView;
import ua.hogwarts.tv.launcher.views.SpellFocusView;
import ua.hogwarts.tv.launcher.views.SpellRenderer;
import ua.hogwarts.tv.launcher.views.TVKeyHelper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Wide 4-column application catalog ("Бібліотека застосунків") with search, filter, and spell focus layer. */
public class LibraryPanel extends FrameLayout {
    public interface OnLibraryActionListener {
        void onAppLaunch(AppItem app);
        void onAppContextMenuRequested(View view, AppItem app);
        void onOrderPanelRequested();
        void onCloseRequested();
        void onAppFocused(View view, AppItem app);
    }

    private final AppManager appManager;
    private final SideSheetContainer sheetContainer;
    private final ScrollView scrollView;
    private final LinearLayout content;
    private final EditText searchInput;
    private final TextView countView;
    private final Button filterButton;
    private final GridLayout grid;
    private final SpellFocusView focusView;
    private boolean observingFocus;
    private final ViewTreeObserver.OnGlobalFocusChangeListener focusListener =
            (oldFocus, newFocus) -> updateAuraTarget(newFocus);
    private final ViewTreeObserver.OnScrollChangedListener scrollListener = this::invalidateAura;

    private int computedColumnCount = 4;
    private int computedCardWidth = 0;
    private boolean filterPinnedOnly = false;
    private OnLibraryActionListener listener;

    private final Map<String, Bitmap> iconCache = new HashMap<>();

    public LibraryPanel(Context context, AppManager appManager, DockView dockView, SpellRenderer spellRenderer) {
        super(context);
        this.appManager = appManager;

        sheetContainer = new SideSheetContainer(context, true, "Гоґвортс · Кінохроніки", "Бібліотека застосунків");
        sheetContainer.setOnCloseListener(() -> {
            if (listener != null) listener.onCloseRequested();
        });

        scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);

        content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        searchInput = new EditText(context);
        searchInput.setHint("Знайти застосунок…");
        searchInput.setHintTextColor(HogwartsTheme.COLOR_MUTED);
        searchInput.setTextColor(HogwartsTheme.COLOR_PAPER);
        searchInput.setTextSize(14);
        searchInput.setTypeface(HogwartsTheme.getUi(context));
        searchInput.setSingleLine(true);
        searchInput.setPadding(HogwartsTheme.dp(context, 16), HogwartsTheme.dp(context, 12),
                HogwartsTheme.dp(context, 16), HogwartsTheme.dp(context, 12));

        GradientDrawable searchBg = new GradientDrawable();
        searchBg.setColor(HogwartsTheme.COLOR_CARD_BG);
        searchBg.setCornerRadius(HogwartsTheme.dp(context, 6));
        searchBg.setStroke(HogwartsTheme.dp(context, 1), Color.parseColor("#44e6b84c"));
        searchInput.setBackground(searchBg);

        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        sLp.setMargins(0, 0, 0, HogwartsTheme.dp(context, 16));
        searchInput.setLayoutParams(sLp);

        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { renderApps(); }
            @Override public void afterTextChanged(Editable s) {}
        });
        content.addView(searchInput);

        LinearLayout toolbar = new LinearLayout(context);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(0, 0, 0, HogwartsTheme.dp(context, 16));

        countView = new TextView(context);
        countView.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        countView.setTextSize(12);
        countView.setTypeface(HogwartsTheme.getUi(context));
        toolbar.addView(countView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        filterButton = createToolbarButton("Лише обране", v -> {
            filterPinnedOnly = !filterPinnedOnly;
            updateFilterButtonState();
            renderApps();
        });
        toolbar.addView(filterButton);

        Button orderButton = createToolbarButton("Порядок обраного", v -> {
            if (listener != null) listener.onOrderPanelRequested();
        });
        LinearLayout.LayoutParams oLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, HogwartsTheme.dp(context, 32)
        );
        oLp.setMargins(HogwartsTheme.dp(context, 10), 0, 0, 0);
        orderButton.setLayoutParams(oLp);
        toolbar.addView(orderButton);

        content.addView(toolbar);

        TextView remoteHint = new TextView(context);
        remoteHint.setText("OK — відкрити  •  Затиснути OK — меню дій та обраного");
        remoteHint.setTextColor(HogwartsTheme.COLOR_MUTED);
        remoteHint.setTextSize(11);
        remoteHint.setTypeface(HogwartsTheme.getUi(context));
        remoteHint.setPadding(0, 0, 0, HogwartsTheme.dp(context, 10));
        content.addView(remoteHint);

        grid = new GridLayout(context);
        grid.setColumnCount(computedColumnCount);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        content.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        scrollView.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        FrameLayout body = new FrameLayout(context);
        focusView = new SpellFocusView(context, spellRenderer);
        body.addView(focusView, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        scrollView.setElevation(10f);
        body.addView(scrollView, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        body.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> invalidateAura());
        sheetContainer.setBodyView(body);
        addView(sheetContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setOnLibraryActionListener(OnLibraryActionListener listener) {
        this.listener = listener;
    }

    public void open() { renderGrid(); }
    public void close() { release(); }
    public void pause() { focusView.pause(); }
    public void resume() { focusView.resume(); renderGrid(); }
    public void setTechnique(String technique) { focusView.setTechnique(technique); }
    public void setMotionEnabled(boolean enabled) { focusView.setMotionEnabled(enabled); }

    private void updateAuraTarget(View focused) {
        View card = focused;
        while (card != null && card.getParent() != grid) {
            card = card.getParent() instanceof View ? (View) card.getParent() : null;
        }
        focusView.setTargetView(card);
    }

    private void invalidateAura() { focusView.invalidate(); }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!observingFocus) {
            getViewTreeObserver().addOnGlobalFocusChangeListener(focusListener);
            getViewTreeObserver().addOnScrollChangedListener(scrollListener);
            observingFocus = true;
        }
    }

    private void stopObservingFocus() {
        if (observingFocus && getViewTreeObserver().isAlive()) {
            getViewTreeObserver().removeOnGlobalFocusChangeListener(focusListener);
            getViewTreeObserver().removeOnScrollChangedListener(scrollListener);
        }
        observingFocus = false;
    }

    @Override protected void onDetachedFromWindow() {
        stopObservingFocus();
        super.onDetachedFromWindow();
    }

    public void renderGrid() { renderApps(); }

    public View findCardByPackage(String packageName) {
        if (packageName == null) return null;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View item = grid.getChildAt(i);
            if (item != null && packageName.equals(item.getTag())) return item;
        }
        return null;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        if (w > 0) {
            int sheetW = Math.min(HogwartsTheme.dp(getContext(), 1050), (int) (w * 0.95f));
            int pad = HogwartsTheme.dp(getContext(), 72);
            int availableWidth = Math.max(100, sheetW - pad);
            int margin = HogwartsTheme.dp(getContext(), 6);
            computedColumnCount = 4;
            computedCardWidth = (availableWidth - margin * 2 * computedColumnCount) / computedColumnCount;
            if (computedColumnCount != grid.getColumnCount() || computedCardWidth > 0) {
                PickerGrid.reflowColumns(grid, computedColumnCount);
                applyCardWidths();
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    private void applyCardWidths() {
        if (computedCardWidth <= 0) return;
        for (int i = 0; i < grid.getChildCount(); i++) {
            View child = grid.getChildAt(i);
            GridLayout.LayoutParams lp = (GridLayout.LayoutParams) child.getLayoutParams();
            if (lp != null && lp.width != computedCardWidth) {
                lp.width = computedCardWidth;
                child.setLayoutParams(lp);
            }
        }
    }

    private Button createToolbarButton(String text, View.OnClickListener clickListener) {
        Button btn = new Button(getContext());
        btn.setText(text);
        btn.setTextColor(HogwartsTheme.COLOR_PAPER);
        btn.setTextSize(11);
        btn.setTypeface(HogwartsTheme.getUiBold(getContext()));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(true);
        btn.setPadding(HogwartsTheme.dp(getContext(), 12), 0, HogwartsTheme.dp(getContext(), 12), 0);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(HogwartsTheme.COLOR_BUTTON_BG);
        bg.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
        bg.setStroke(HogwartsTheme.dp(getContext(), 1), Color.parseColor("#55e6b84c"));
        btn.setBackground(bg);

        btn.setOnClickListener(clickListener);
        btn.setOnFocusChangeListener((v, hasFocus) -> {
            GradientDrawable d = new GradientDrawable();
            d.setColor(hasFocus ? HogwartsTheme.COLOR_BUTTON_FOCUS : HogwartsTheme.COLOR_BUTTON_BG);
            d.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
            d.setStroke(HogwartsTheme.dp(getContext(), hasFocus ? 2 : 1),
                    hasFocus ? HogwartsTheme.COLOR_ACCENT : Color.parseColor("#55e6b84c"));
            v.setBackground(d);
        });
        return btn;
    }

    private void updateFilterButtonState() {
        GradientDrawable bg = new GradientDrawable();
        if (filterPinnedOnly) {
            bg.setColor(HogwartsTheme.COLOR_PAPER);
            filterButton.setTextColor(HogwartsTheme.COLOR_INK);
        } else {
            bg.setColor(HogwartsTheme.COLOR_BUTTON_BG);
            filterButton.setTextColor(HogwartsTheme.COLOR_PAPER);
        }
        bg.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
        bg.setStroke(HogwartsTheme.dp(getContext(), 1), Color.parseColor("#55e6b84c"));
        filterButton.setBackground(bg);
    }

    public void renderApps() {
        View focusedCard = grid.getFocusedChild();
        String focusedPackage = focusedCard != null ? (String) focusedCard.getTag() : null;
        focusView.setTargetView(null);
        grid.removeAllViews();
        String query = searchInput.getText().toString().trim().toLowerCase(new Locale("uk", "UA"));

        List<AppItem> allApps = appManager.getAllApps();
        List<AppItem> filtered = new ArrayList<>();

        for (AppItem app : allApps) {
            if (filterPinnedOnly && !app.isPinned()) continue;
            if (!query.isEmpty() && !app.getName().toLowerCase(new Locale("uk", "UA")).contains(query)) continue;
            filtered.add(app);
        }

        countView.setText(filtered.size() + " застосунків");

        int availableWidth = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int sheetWidth = Math.min(HogwartsTheme.dp(getContext(), 1050), (int) (availableWidth * 0.95f));
        int netWidth = Math.max(100, sheetWidth - HogwartsTheme.dp(getContext(), 72));
        int margin = HogwartsTheme.dp(getContext(), 6);
        computedColumnCount = 4;
        computedCardWidth = (netWidth - margin * 2 * computedColumnCount) / computedColumnCount;
        grid.setColumnCount(computedColumnCount);

        if (filtered.isEmpty()) {
            TextView empty = new TextView(getContext());
            empty.setText("Не знайдено жодного застосунку.");
            empty.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
            empty.setTextSize(13);
            empty.setTypeface(HogwartsTheme.getUi(getContext()));
            empty.setPadding(0, HogwartsTheme.dp(getContext(), 40), 0, 0);
            empty.setGravity(Gravity.CENTER);
            grid.addView(empty);
            if (focusedPackage != null) sheetContainer.getCloseButton().requestFocus();
            return;
        }

        for (AppItem app : filtered) {
            grid.addView(createLibraryCard(app));
        }
        if (focusedPackage != null) {
            View replacement = findCardByPackage(focusedPackage);
            if (replacement != null) {
                replacement.requestFocus();
                updateAuraTarget(replacement);
            } else {
                sheetContainer.getCloseButton().requestFocus();
            }
        }
    }

    private View createLibraryCard(AppItem app) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setClickable(true);
        card.setTag(app.getPackageName());
        card.setPadding(HogwartsTheme.dp(getContext(), 10), HogwartsTheme.dp(getContext(), 10),
                HogwartsTheme.dp(getContext(), 10), HogwartsTheme.dp(getContext(), 8));

        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = computedCardWidth > 0 ? computedCardWidth : HogwartsTheme.dp(getContext(), 180);
        glp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        int m = HogwartsTheme.dp(getContext(), 6);
        glp.setMargins(m, m, m, m);
        card.setLayoutParams(glp);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.TRANSPARENT);
        bg.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
        card.setBackground(bg);

        ImageView iconView = new ImageView(getContext());
        int iconSize = HogwartsTheme.dp(getContext(), 80);
        iconView.setLayoutParams(new LinearLayout.LayoutParams(iconSize, iconSize));
        iconView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bindAppIcon(iconView, app);
        card.addView(iconView);

        TextView nameView = new TextView(getContext());
        nameView.setText(app.getName());
        nameView.setTextColor(HogwartsTheme.COLOR_PAPER);
        nameView.setTextSize(13);
        nameView.setTypeface(HogwartsTheme.getUiBold(getContext()));
        nameView.setSingleLine(true);
        nameView.setEllipsize(TextUtils.TruncateAt.END);
        nameView.setGravity(Gravity.CENTER);
        nameView.setPadding(0, HogwartsTheme.dp(getContext(), 6), 0, 0);
        card.addView(nameView);

        TextView descView = new TextView(getContext());
        descView.setText(app.getDescription());
        descView.setTextColor(HogwartsTheme.COLOR_MUTED);
        descView.setTextSize(10);
        descView.setTypeface(HogwartsTheme.getUi(getContext()));
        descView.setSingleLine(true);
        descView.setEllipsize(TextUtils.TruncateAt.END);
        descView.setGravity(Gravity.CENTER);
        card.addView(descView);

        TextView pinBadge = new TextView(getContext());
        pinBadge.setText(app.isPinned() ? "★ В обраному" : "");
        pinBadge.setTextColor(HogwartsTheme.COLOR_ACCENT);
        pinBadge.setTextSize(10);
        pinBadge.setTypeface(HogwartsTheme.getUiBold(getContext()));
        pinBadge.setPadding(0, HogwartsTheme.dp(getContext(), 4), 0, 0);
        pinBadge.setFocusable(false);
        pinBadge.setClickable(false);
        card.addView(pinBadge);

        card.setOnFocusChangeListener((v, hasFocus) -> {
            v.setScaleX(hasFocus ? 1.05f : 1.0f);
            v.setScaleY(hasFocus ? 1.05f : 1.0f);
            GradientDrawable d = new GradientDrawable();
            d.setColor(hasFocus ? Color.parseColor("#441a2d40") : Color.TRANSPARENT);
            d.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
            d.setStroke(HogwartsTheme.dp(getContext(), hasFocus ? 2 : 0),
                    hasFocus ? HogwartsTheme.COLOR_ACCENT : Color.TRANSPARENT);
            v.setBackground(d);
            if (hasFocus && listener != null) listener.onAppFocused(v, app);
        });

        TVKeyHelper.attach(card, new TVKeyHelper.OnTVCardClickListener() {
            @Override public void onClick(View v) { if (listener != null) listener.onAppLaunch(app); }
            @Override public void onLongClick(View v) { if (listener != null) listener.onAppContextMenuRequested(v, app); }
        });

        return card;
    }

    private void bindAppIcon(ImageView iconView, AppItem app) {
        String assetPath = app.getAssetPath();
        if (assetPath != null && app.getKind() != null && !app.getKind().isEmpty()) {
            Bitmap cached = iconCache.get(assetPath);
            if (cached != null) {
                iconView.setImageBitmap(cached);
                return;
            }
            try (InputStream is = getContext().getAssets().open(assetPath)) {
                Bitmap bmp = BitmapFactory.decodeStream(is);
                if (bmp != null) {
                    iconCache.put(assetPath, bmp);
                    iconView.setImageBitmap(bmp);
                    return;
                }
            } catch (Exception ignored) {}
        }
        if (app.getSystemIcon() != null) {
            iconView.setImageDrawable(app.getSystemIcon());
            return;
        }
        String monoKey = "mono:" + app.getName();
        Bitmap mono = iconCache.get(monoKey);
        if (mono == null) {
            mono = DockView.createMonogramBitmap(getContext(), app.getName());
            if (mono != null) iconCache.put(monoKey, mono);
        }
        if (mono != null) iconView.setImageBitmap(mono);
    }

    public void release() {
        stopObservingFocus();
        focusView.pause();
        focusView.setTargetView(null);
        grid.removeAllViews();
        for (Bitmap bmp : iconCache.values()) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
        iconCache.clear();
    }
}
