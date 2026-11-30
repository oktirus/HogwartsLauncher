package ua.hogwarts.tv.launcher.panels;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import ua.hogwarts.tv.launcher.model.CatalogData;
import ua.hogwarts.tv.launcher.model.Technique;
import ua.hogwarts.tv.launcher.prefs.PreferencesManager;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.views.SpellRenderer;

import java.util.HashMap;
import java.util.Map;

/**
 * Wide side-sheet spell gallery ("Чари навігації") with 6 strictly STATIC preview cards.
 * Zero background 60fps loops in the picker.
 */
public class SpellsPanel extends FrameLayout {
    public interface OnTechniqueSelectedListener {
        void onTechniqueSelected(Technique technique);
        void onCloseRequested();
    }

    private final PreferencesManager prefs;
    private final SpellRenderer renderer;
    private final SideSheetContainer sheetContainer;
    private final ScrollView scrollView;
    private final GridLayout grid;
    private final Map<String, Bitmap> previewBitmaps = new HashMap<>();
    private final Map<String, ImageView> previewViews = new HashMap<>();

    private int computedColumnCount = 3;
    private int computedCardWidth = 0;
    private boolean isListenerRegistered = false;
    private OnTechniqueSelectedListener listener;

    private final SpellRenderer.OnBitmapLoadedListener bitmapListener = name -> {
        String spellId = (name != null && name.startsWith("golden_snitch")) ? "golden_snitch" : name;
        ImageView iv = previewViews.get(spellId);
        if (iv != null) {
            Bitmap old = previewBitmaps.remove(spellId);
            if (old != null && !old.isRecycled()) old.recycle();
            Bitmap updated = getOrCreateStaticPreview(spellId, iv.getWidth(), iv.getHeight());
            if (updated != null) iv.setImageBitmap(updated);
        }
    };

    public SpellsPanel(Context context, PreferencesManager prefs, SpellRenderer renderer) {
        super(context);
        this.prefs = prefs;
        this.renderer = renderer;
        registerListener();

        sheetContainer = new SideSheetContainer(context, true, "Гоґвортс · Кінохроніки", "Чари навігації");
        sheetContainer.setOnCloseListener(() -> {
            if (listener != null) listener.onCloseRequested();
        });

        scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);

        LinearLayout content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);

        TextView note = new TextView(context);
        note.setText("Обери чари навігації. Вони супроводжуватимуть обраний застосунок. Усі шість прев’ю статичні, без фонового навантаження.");
        note.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        note.setTextSize(12);
        note.setTypeface(HogwartsTheme.getUi(context));
        note.setPadding(0, 0, 0, HogwartsTheme.dp(context, 16));
        content.addView(note);

        grid = new GridLayout(context);
        grid.setColumnCount(computedColumnCount);
        grid.setAlignmentMode(GridLayout.ALIGN_BOUNDS);
        content.addView(grid, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        TextView footerNote = new TextView(context);
        footerNote.setText("↑↓←→ — порівняти; OK — застосувати. Вибір зберігається одразу. Коли «Живий кадр» вимкнено, індикатор залишається спокійним і нерухомим.");
        footerNote.setTextColor(HogwartsTheme.COLOR_MUTED);
        footerNote.setTextSize(11);
        footerNote.setTypeface(HogwartsTheme.getUi(context));
        footerNote.setPadding(0, HogwartsTheme.dp(context, 20), 0, HogwartsTheme.dp(context, 24));
        content.addView(footerNote);

        scrollView.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));

        sheetContainer.setBodyView(scrollView);
        addView(sheetContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private synchronized void registerListener() {
        if (!isListenerRegistered && renderer != null) {
            renderer.addOnBitmapLoadedListener(bitmapListener);
            isListenerRegistered = true;
        }
    }

    private synchronized void unregisterListener() {
        if (isListenerRegistered && renderer != null) {
            renderer.removeOnBitmapLoadedListener(bitmapListener);
            isListenerRegistered = false;
        }
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        registerListener();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        unregisterListener();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = MeasureSpec.getSize(widthMeasureSpec);
        if (w > 0) {
            int sheetW = Math.min(HogwartsTheme.dp(getContext(), 1050), (int) (w * 0.95f));
            int pad = HogwartsTheme.dp(getContext(), 72);
            int availableWidth = Math.max(100, sheetW - pad);
            int margin = HogwartsTheme.dp(getContext(), 6);
            AdaptiveGridHelper.LayoutResult res = AdaptiveGridHelper.compute(
                    availableWidth, HogwartsTheme.dp(getContext(), 180), HogwartsTheme.dp(getContext(), 320), margin, 1, 3
            );
            if (res.columnCount != computedColumnCount || res.cardWidthPx != computedCardWidth) {
                computedColumnCount = res.columnCount;
                computedCardWidth = res.cardWidthPx;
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

    public void setOnTechniqueSelectedListener(OnTechniqueSelectedListener listener) {
        this.listener = listener;
    }

    public void renderTechniques() {
        previewViews.clear();
        grid.removeAllViews();
        String currentTechId = prefs.getTechnique();

        int availableWidth = getWidth() > 0 ? getWidth() : getResources().getDisplayMetrics().widthPixels;
        int sheetWidth = Math.min(HogwartsTheme.dp(getContext(), 1050), (int) (availableWidth * 0.95f));
        int netWidth = Math.max(100, sheetWidth - HogwartsTheme.dp(getContext(), 72));
        int margin = HogwartsTheme.dp(getContext(), 6);
        AdaptiveGridHelper.LayoutResult res = AdaptiveGridHelper.compute(
                netWidth, HogwartsTheme.dp(getContext(), 180), HogwartsTheme.dp(getContext(), 320), margin, 1, 3
        );
        computedColumnCount = res.columnCount;
        computedCardWidth = res.cardWidthPx;
        grid.setColumnCount(computedColumnCount);

        View selectedCard = null;
        View[] cards = new View[CatalogData.TECHNIQUES.size()];
        for (int i = 0; i < CatalogData.TECHNIQUES.size(); i++) {
            Technique tech = CatalogData.TECHNIQUES.get(i);
            boolean isSel = tech.getId().equals(currentTechId);
            View card = createTechniqueCard(tech, isSel);
            card.setId(View.generateViewId());
            cards[i] = card;
            grid.addView(card);
            if (isSel) selectedCard = card;
        }

        for (int i = 0; i < cards.length; i++) {
            int col = i % computedColumnCount;
            if (col < computedColumnCount - 1 && i + 1 < cards.length) {
                cards[i].setNextFocusRightId(cards[i + 1].getId());
            }
            if (col > 0 && i - 1 >= 0) {
                cards[i].setNextFocusLeftId(cards[i - 1].getId());
            }
            if (i + computedColumnCount < cards.length) {
                cards[i].setNextFocusDownId(cards[i + computedColumnCount].getId());
            }
            if (i - computedColumnCount >= 0) {
                cards[i].setNextFocusUpId(cards[i - computedColumnCount].getId());
            }
        }

        if (selectedCard != null) {
            final View fCard = selectedCard;
            fCard.requestFocus();
            post(() -> {
                fCard.requestFocusFromTouch();
                fCard.requestFocus();
            });
        }
    }

    private View createTechniqueCard(Technique tech, boolean isSelected) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setFocusable(true);
        card.setFocusableInTouchMode(true);
        card.setClickable(true);
        card.setPadding(HogwartsTheme.dp(getContext(), 14), 0,
                HogwartsTheme.dp(getContext(), 14), HogwartsTheme.dp(getContext(), 14));

        GridLayout.LayoutParams glp = new GridLayout.LayoutParams();
        glp.width = computedCardWidth > 0 ? computedCardWidth : HogwartsTheme.dp(getContext(), 260);
        glp.height = GridLayout.LayoutParams.WRAP_CONTENT;
        int m = HogwartsTheme.dp(getContext(), 6);
        glp.setMargins(m, m, m, m);
        card.setLayoutParams(glp);

        int cw = glp.width;
        ImageView previewImage = new ImageView(getContext());
        previewViews.put(tech.getId(), previewImage);
        int prevHeight = HogwartsTheme.dp(getContext(), 135);
        previewImage.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, prevHeight));
        previewImage.setScaleType(ImageView.ScaleType.FIT_CENTER);
        previewImage.setBackgroundColor(Color.TRANSPARENT);

        Bitmap staticBmp = getOrCreateStaticPreview(tech.getId(), cw, prevHeight);
        if (staticBmp != null) previewImage.setImageBitmap(staticBmp);
        card.addView(previewImage);

        int techColor = tech.getColor();

        TextView name = new TextView(getContext());
        name.setText(tech.getName());
        name.setTextColor(techColor);
        name.setTextSize(20);
        name.setTypeface(HogwartsTheme.getDisplayBold(getContext()));
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, HogwartsTheme.dp(getContext(), 4), 0, 0);
        card.addView(name);

        TextView owner = new TextView(getContext());
        owner.setText(tech.getOwner());
        owner.setTextColor(HogwartsTheme.COLOR_GOLD);
        owner.setTextSize(11);
        owner.setTypeface(HogwartsTheme.getUi(getContext()));
        owner.setGravity(Gravity.CENTER);
        owner.setPadding(0, HogwartsTheme.dp(getContext(), 2), 0, 0);
        card.addView(owner);

        TextView desc = new TextView(getContext());
        desc.setText(tech.getDescription());
        desc.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        desc.setTextSize(12);
        desc.setTypeface(HogwartsTheme.getUi(getContext()));
        desc.setGravity(Gravity.CENTER);
        desc.setMaxLines(2);
        desc.setPadding(0, HogwartsTheme.dp(getContext(), 5), 0, HogwartsTheme.dp(getContext(), 10));
        card.addView(desc);

        View divider = new View(getContext());
        divider.setBackgroundColor(Color.parseColor("#33e6b84c"));
        card.addView(divider, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, HogwartsTheme.dp(getContext(), 1)
        ));

        TextView state = new TextView(getContext());
        state.setText(isSelected ? "Обрано" : "Обрати чари");
        state.setTextColor(isSelected ? techColor : HogwartsTheme.COLOR_GOLD);
        state.setTextSize(12);
        state.setTypeface(HogwartsTheme.getUiBold(getContext()));
        state.setGravity(Gravity.CENTER);
        state.setPadding(0, HogwartsTheme.dp(getContext(), 9), 0, 0);
        card.addView(state);

        final GradientDrawable normalBg = new GradientDrawable();
        normalBg.setColor(isSelected ? HogwartsTheme.COLOR_CARD_ACTIVE : Color.parseColor("#881a1421"));
        normalBg.setCornerRadius(HogwartsTheme.dp(getContext(), 8));
        normalBg.setStroke(HogwartsTheme.dp(getContext(), isSelected ? 2 : 1),
                isSelected ? techColor : Color.parseColor("#44e6b84c"));
        card.setBackground(normalBg);

        card.setOnClickListener(v -> {
            prefs.setTechnique(tech.getId());
            if (listener != null) listener.onTechniqueSelected(tech);
        });

        card.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() == android.view.KeyEvent.ACTION_DOWN &&
                    (keyCode == android.view.KeyEvent.KEYCODE_DPAD_CENTER
                            || keyCode == android.view.KeyEvent.KEYCODE_ENTER
                            || keyCode == android.view.KeyEvent.KEYCODE_NUMPAD_ENTER)) {
                card.performClick();
                return true;
            }
            return false;
        });

        card.setOnFocusChangeListener((v, hasFocus) -> {
            v.setScaleX(hasFocus ? 1.03f : 1.0f);
            v.setScaleY(hasFocus ? 1.03f : 1.0f);
            GradientDrawable d = new GradientDrawable();
            d.setColor(hasFocus ? HogwartsTheme.COLOR_CARD_ACTIVE : (isSelected ? HogwartsTheme.COLOR_CARD_ACTIVE : Color.parseColor("#881a1421")));
            d.setCornerRadius(HogwartsTheme.dp(getContext(), 8));
            d.setStroke(HogwartsTheme.dp(getContext(), 2),
                    hasFocus ? techColor : (isSelected ? techColor : Color.parseColor("#44e6b84c")));
            v.setBackground(d);
        });

        return card;
    }

    private Bitmap getOrCreateStaticPreview(String id, int w, int h) {
        if (previewBitmaps.containsKey(id)) return previewBitmaps.get(id);
        int pw = Math.max(320, w);
        int ph = Math.max(210, h);
        Bitmap bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        if (renderer != null) renderer.drawStaticPreview(canvas, id, pw, ph);
        previewBitmaps.put(id, bmp);
        return bmp;
    }

    public void clearCache() {
        previewBitmaps.clear();
        previewViews.clear();
    }

    public void release() {
        unregisterListener();
        for (Bitmap bmp : previewBitmaps.values()) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
        previewBitmaps.clear();
        previewViews.clear();
    }
}
