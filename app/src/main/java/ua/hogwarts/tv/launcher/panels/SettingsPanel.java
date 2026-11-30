package ua.hogwarts.tv.launcher.panels;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import ua.hogwarts.tv.launcher.R;
import ua.hogwarts.tv.launcher.audio.AudioController;
import ua.hogwarts.tv.launcher.model.CatalogData;
import ua.hogwarts.tv.launcher.model.HighlightSound;
import ua.hogwarts.tv.launcher.model.MusicTrack;
import ua.hogwarts.tv.launcher.model.Technique;
import ua.hogwarts.tv.launcher.prefs.PreferencesManager;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.views.HogwartsSeekBar;
import ua.hogwarts.tv.launcher.views.HogwartsSwitch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Grouped settings grimoire ("Книга налаштувань") with 5 submenus
 * (Вигляд, Звук і музика, Домашній екран, Система, Про Гоґвортс та ресурси)
 * plus silent entry to "Нічний Гоґвортс" (Ambient) and live crossfade track countdown.
 */
public class SettingsPanel extends FrameLayout {
    public interface OnSettingsActionListener {
        void onTechniquesRequested();
        void onAmbientRequested();
        void onSystemSettingsRequested(String target);
        void onHomeScreenRequested();
        void onHomeRedirectRequested();
        void onUpdatesRequested();
        void onRefreshAppsRequested();
        void onAboutRequested();
        void onResourcesChanged();
        void onCloseRequested();
    }

    private final PreferencesManager prefs;
    private final AudioController audioController;
    private final SideSheetContainer sheetContainer;
    private final ScrollView scrollView;
    private final LinearLayout mainMenu;
    private LinearLayout content;
    private View openedGroup;
    private TextView musicCountdown;
    private final Runnable musicCountdownTick = this::refreshMusicCountdown;

    private TextView homeScreenValueText;
    private TextView homeRedirectValueText;
    private HogwartsSwitch audioSwitch;

    private OnSettingsActionListener listener;

    public SettingsPanel(Context context, PreferencesManager prefs, AudioController audioController) {
        super(context);
        this.prefs = prefs;
        this.audioController = audioController;

        sheetContainer = new SideSheetContainer(context, false, "Гоґвортс · Кінохроніки", "Налаштування");
        sheetContainer.setOnCloseListener(() -> {
            if (listener != null) listener.onCloseRequested();
        });

        scrollView = new ScrollView(context);
        scrollView.setVerticalScrollBarEnabled(false);

        mainMenu = createPage();
        buildSettingsRows(context);
        showPage(mainMenu, "Налаштування");
        sheetContainer.setBodyView(scrollView);
        addView(sheetContainer, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    public void setOnSettingsActionListener(OnSettingsActionListener listener) {
        this.listener = listener;
    }

    private void buildSettingsRows(Context context) {
        LinearLayout appearance = createPage();
        LinearLayout audio = createPage();
        LinearLayout home = createPage();
        LinearLayout system = createPage();
        LinearLayout about = createPage();

        addGroup("Вигляд", appearance);
        addGroup("Звук і музика", audio);
        addGroup("Домашній екран", home);
        addGroup("Система", system);
        addGroup("Про Гоґвортс та ресурси", about);

        View quietMoment = createNavigationLink("Нічний Гоґвортс", "Увійти", v -> {
            if (listener != null) listener.onAmbientRequested();
        });
        quietMoment.setSoundEffectsEnabled(false);
        mainMenu.addView(quietMoment);

        View techRow = createNavigationLink("Чари навігації", getTechniqueName(prefs.getTechnique()), v -> {
            if (listener != null) listener.onTechniquesRequested();
        });
        appearance.addView(techRow);

        HogwartsSwitch motionSwitch = new HogwartsSwitch(context);
        appearance.addView(createSwitchRow("Живий кадр", "Світло свічок, паралакс, політ снича та рухомі чари.",
                motionSwitch, prefs.isMotionEnabled(), (sw, checked) -> {
                    prefs.setMotionEnabled(checked);
                    audioController.playUiSound();
                }));

        Spinner rotSpinner = createStyledSpinner(context);
        setupRotationSpinner(rotSpinner);
        appearance.addView(createSpinnerRow("Зміна розділів", "Автоматична зміна ілюстрацій Гоґвортсу.", rotSpinner));

        Spinner idleSpinner = createStyledSpinner(context);
        setupIdleSpinner(idleSpinner);
        appearance.addView(createSpinnerRow("Режим спокою", "Автоматичний перехід у «Нічний Гоґвортс».", idleSpinner));

        Spinner soundSpinner = createStyledSpinner(context);
        setupHighlightSoundSpinner(soundSpinner);
        audio.addView(createSpinnerRow("Звук виділення", "Один спільний звук фокусу для всіх застосунків.", soundSpinner));

        audioSwitch = new HogwartsSwitch(context);
        audio.addView(createSwitchRow("Звуки чарів", "Навігація, закляття та ефекти мінігри.",
                audioSwitch, prefs.isAudioEnabled(), (sw, checked) -> {
                    prefs.setAudioEnabled(checked);
                    if (!checked) audioController.stopTechniquePreview();
                    audioController.updateMusic();
                    audioController.playUiSound();
                }));

        int currentFx = (int) (prefs.getVolume() * 100);
        audio.addView(createSliderRow("Гучність ефектів", "Окремий баланс для цього лаунчера.", currentFx, (sb, val) -> {
            prefs.setVolume(val / 100f);
        }));

        HogwartsSwitch musicSwitch = new HogwartsSwitch(context);
        audio.addView(createSwitchRow("Музика Гоґвортсу", "Спокійний чарівний фон із плавним переходом.",
                musicSwitch, prefs.isAmbienceEnabled(), (sw, checked) -> {
                    prefs.setAmbienceEnabled(checked);
                    audioController.updateMusic();
                }));

        Spinner musicSpinner = createStyledSpinner(context);
        setupMusicSpinner(musicSpinner);
        audio.addView(createSpinnerRow("Початкова мелодія", "Атмосфера замку та Великої зали.", musicSpinner));

        HogwartsSwitch rotationSwitch = new HogwartsSwitch(context);
        View rotationRow = createSwitchRow("Автоматично змінювати музику",
                "Плавний перехід між мелодіями.",
                rotationSwitch, prefs.isMusicRotationEnabled(), (sw, checked) -> {
                    prefs.setMusicRotationEnabled(checked);
                    audioController.updateMusic();
                    refreshMusicCountdown();
                });
        musicCountdown = rotationRow.findViewById(android.R.id.summary);
        audio.addView(rotationRow);

        int currentMusicVol = (int) (prefs.getMusicVolume() * 100);
        audio.addView(createSliderRow("Гучність музики", "Окремо від звуків навігації.", currentMusicVol, (sb, val) -> {
            prefs.setMusicVolume(val / 100f);
            audioController.updateMusic();
        }));

        audio.addView(createActionButton("Прослухати звук виділення", v -> {
            audioSwitch.setChecked(true);
            audioController.stopTechniquePreview();
            audioController.playFocusSound();
        }));
        audio.addView(createActionButton("Використати: " + getTechniqueName(prefs.getTechnique()), v -> {
            audioSwitch.setChecked(true);
            audioController.playTechniquePreview(prefs.getTechnique());
        }));

        View homeRow = createNavigationLink("Основний лаунчер", "Зробити основним", v -> {
            if (listener != null) listener.onHomeScreenRequested();
        });
        homeScreenValueText = homeRow.findViewById(android.R.id.text2);
        home.addView(homeRow);

        View redirectRow = createNavigationLink(context.getString(R.string.home_redirect_title),
                context.getString(R.string.home_redirect_disabled), v -> {
                    if (listener != null) listener.onHomeRedirectRequested();
                });
        homeRedirectValueText = redirectRow.findViewById(android.R.id.text2);
        home.addView(redirectRow);

        system.addView(createNavigationLink("Налаштування Android TV", "Система", v -> {
            if (listener != null) listener.onSystemSettingsRequested("system");
        }));
        system.addView(createNavigationLink("Налаштування мережі та Wi-Fi", "Wi-Fi", v -> {
            if (listener != null) listener.onSystemSettingsRequested("wifi");
        }));
        system.addView(createNavigationLink("Оновити бібліотеку застосунків", "Пересканувати", v -> {
            if (listener != null) listener.onRefreshAppsRequested();
        }));

        String installedVersion = "Перевірити версію";
        try {
            installedVersion = "v" + context.getPackageManager().getPackageInfo(context.getPackageName(), 0).versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException error) {
            android.util.Log.w("HogwartsSettings", "Installed version unavailable", error);
        }
        about.addView(createNavigationLink("Оновлення Гоґвортсу", installedVersion, v -> {
            if (listener != null) listener.onUpdatesRequested();
        }));

        HogwartsSwitch resourcesSwitch = new HogwartsSwitch(context);
        about.addView(createSwitchRow("Показувати CPU та RAM",
                "Використання ресурсів лаунчером на головному екрані.",
                resourcesSwitch, prefs.shouldShowResources(), (sw, checked) -> {
                    prefs.setShowResources(checked);
                    if (listener != null) listener.onResourcesChanged();
                }));
        about.addView(createNavigationLink("Про застосунок", "Довідка", v -> {
            if (listener != null) listener.onAboutRequested();
        }));
    }

    private LinearLayout createPage() {
        LinearLayout page = new LinearLayout(getContext());
        page.setOrientation(LinearLayout.VERTICAL);
        return page;
    }

    private void addGroup(String title, LinearLayout page) {
        mainMenu.addView(createNavigationLink(title, "›", row -> {
            openedGroup = row;
            showPage(page, title);
            focusInitial();
        }));
    }

    private void showPage(LinearLayout page, String title) {
        content = page;
        sheetContainer.setTitle(title);
        scrollView.removeAllViews();
        scrollView.addView(page, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        scrollView.scrollTo(0, 0);
        wireVerticalFocus(page);
        refreshMusicCountdown();
    }

    private void wireVerticalFocus(LinearLayout page) {
        View previous = sheetContainer.getCloseButton();
        if (previous.getId() == View.NO_ID) previous.setId(View.generateViewId());
        for (int i = 0; i < page.getChildCount(); i++) {
            View row = page.getChildAt(i);
            View target = row.getTag() instanceof View ? (View) row.getTag() : row;
            if (!target.isFocusable()) continue;
            if (target.getId() == View.NO_ID) target.setId(View.generateViewId());
            previous.setNextFocusDownId(target.getId());
            target.setNextFocusUpId(previous.getId());
            previous = target;
        }
        previous.setNextFocusDownId(View.NO_ID);
    }

    private void refreshMusicCountdown() {
        removeCallbacks(musicCountdownTick);
        if (musicCountdown == null || !isAttachedToWindow() || !musicCountdown.isShown()
                || getWindowVisibility() != View.VISIBLE) return;
        if (!prefs.isMusicRotationEnabled()) {
            musicCountdown.setText("Плавний перехід між мелодіями.");
            return;
        }
        long milliseconds = audioController.millisecondsUntilNextTrack();
        long seconds = (milliseconds + 999) / 1000;
        musicCountdown.setText(milliseconds < 0 ? "Очікування відтворення музики."
                : milliseconds == 0 ? "Починається наступний трек…"
                : String.format(Locale.ROOT, "Наступний трек через %d:%02d", seconds / 60, seconds % 60));
        postDelayed(musicCountdownTick, 500);
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        refreshMusicCountdown();
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        refreshMusicCountdown();
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(musicCountdownTick);
        super.onDetachedFromWindow();
    }

    public boolean goBack() {
        if (openedGroup == null) return false;
        View row = openedGroup;
        openedGroup = null;
        showPage(mainMenu, "Налаштування");
        focusRow(row);
        return true;
    }

    private View createSwitchRow(String title, String subtitle, HogwartsSwitch sw, boolean initial,
            HogwartsSwitch.OnCheckedChangeListener changeListener) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, HogwartsTheme.dp(getContext(), 10), 0, HogwartsTheme.dp(getContext(), 10));

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(getContext());
        tvTitle.setText(title);
        tvTitle.setTextColor(HogwartsTheme.COLOR_PAPER);
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(HogwartsTheme.getUiBold(getContext()));
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(getContext());
        tvSub.setText(subtitle);
        tvSub.setId(android.R.id.summary);
        tvSub.setTextColor(HogwartsTheme.COLOR_MUTED);
        tvSub.setTextSize(11);
        tvSub.setTypeface(HogwartsTheme.getUi(getContext()));
        textCol.addView(tvSub);

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        sw.setChecked(initial);
        sw.setOnCheckedChangeListener(changeListener);
        row.addView(sw);
        highlightControlRow(row, sw);

        return row;
    }

    private View createSliderRow(String title, String subtitle, int initial, HogwartsSeekBar.OnProgressChangeListener changeListener) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, HogwartsTheme.dp(getContext(), 10), 0, HogwartsTheme.dp(getContext(), 10));

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(getContext());
        tvTitle.setText(title);
        tvTitle.setTextColor(HogwartsTheme.COLOR_PAPER);
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(HogwartsTheme.getUiBold(getContext()));
        textCol.addView(tvTitle);

        TextView tvSub = new TextView(getContext());
        tvSub.setText(subtitle);
        tvSub.setTextColor(HogwartsTheme.COLOR_MUTED);
        tvSub.setTextSize(11);
        tvSub.setTypeface(HogwartsTheme.getUi(getContext()));
        textCol.addView(tvSub);

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        LinearLayout volumeControl = new LinearLayout(getContext());
        volumeControl.setOrientation(LinearLayout.HORIZONTAL);
        volumeControl.setGravity(Gravity.CENTER_VERTICAL);

        TextView valView = new TextView(getContext());
        valView.setId(android.R.id.text2);
        valView.setText(initial + "%");
        valView.setTextColor(HogwartsTheme.COLOR_ACCENT);
        valView.setTextSize(12);
        valView.setTypeface(HogwartsTheme.getUiBold(getContext()));
        valView.setPadding(HogwartsTheme.dp(getContext(), 9), 0, 0, 0);
        valView.setMinWidth(HogwartsTheme.dp(getContext(), 36));

        HogwartsSeekBar sb = new HogwartsSeekBar(getContext());
        sb.setMax(100);
        sb.setProgress(initial);
        sb.setOnProgressChangeListener((seekBar, val) -> {
            valView.setText(val + "%");
            if (changeListener != null) changeListener.onProgressChanged(seekBar, val);
        });
        volumeControl.addView(sb, new LinearLayout.LayoutParams(HogwartsTheme.dp(getContext(), 125), ViewGroup.LayoutParams.WRAP_CONTENT));
        volumeControl.addView(valView);

        row.addView(volumeControl);
        highlightControlRow(row, sb);
        return row;
    }

    private View createNavigationLink(String title, String val, View.OnClickListener clickListener) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setFocusable(true);
        row.setFocusableInTouchMode(true);
        row.setClickable(true);
        row.setPadding(HogwartsTheme.dp(getContext(), 12), HogwartsTheme.dp(getContext(), 12),
                HogwartsTheme.dp(getContext(), 12), HogwartsTheme.dp(getContext(), 12));
        row.setBackground(focusBackground(HogwartsTheme.COLOR_BUTTON_BG, Color.parseColor("#44e6b84c")));

        TextView tv = new TextView(getContext());
        tv.setText(title);
        tv.setTextColor(HogwartsTheme.COLOR_PAPER);
        tv.setTextSize(14);
        tv.setTypeface(HogwartsTheme.getUiBold(getContext()));
        row.addView(tv, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));

        TextView tvVal = new TextView(getContext());
        tvVal.setId(android.R.id.text2);
        tvVal.setText(val);
        tvVal.setTextColor(HogwartsTheme.COLOR_GOLD);
        tvVal.setTextSize(12);
        tvVal.setTypeface(HogwartsTheme.getUi(getContext()));
        row.addView(tvVal);

        row.setOnClickListener(clickListener);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.setMargins(0, HogwartsTheme.dp(getContext(), 6), 0, HogwartsTheme.dp(getContext(), 6));
        row.setLayoutParams(lp);
        return row;
    }

    private Button createActionButton(String text, View.OnClickListener clickListener) {
        Button btn = new Button(getContext());
        btn.setText(text);
        btn.setTextColor(HogwartsTheme.COLOR_PAPER);
        btn.setTextSize(13);
        btn.setTypeface(HogwartsTheme.getUiBold(getContext()));
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(true);
        btn.setBackground(focusBackground(HogwartsTheme.COLOR_BUTTON_BG, Color.parseColor("#55e6b84c")));
        btn.setOnClickListener(clickListener);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, HogwartsTheme.dp(getContext(), 42)
        );
        lp.setMargins(0, HogwartsTheme.dp(getContext(), 6), 0, HogwartsTheme.dp(getContext(), 6));
        btn.setLayoutParams(lp);
        return btn;
    }

    private View createSpinnerRow(String title, String subtitle, Spinner spinner) {
        LinearLayout row = new LinearLayout(getContext());
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, HogwartsTheme.dp(getContext(), 8), 0, HogwartsTheme.dp(getContext(), 8));

        LinearLayout textCol = new LinearLayout(getContext());
        textCol.setOrientation(LinearLayout.VERTICAL);

        TextView tvTitle = new TextView(getContext());
        tvTitle.setText(title);
        tvTitle.setTextColor(HogwartsTheme.COLOR_PAPER);
        tvTitle.setTextSize(14);
        tvTitle.setTypeface(HogwartsTheme.getUiBold(getContext()));
        textCol.addView(tvTitle);

        if (subtitle != null && !subtitle.isEmpty()) {
            TextView tvSub = new TextView(getContext());
            tvSub.setText(subtitle);
            tvSub.setTextColor(HogwartsTheme.COLOR_MUTED);
            tvSub.setTextSize(11);
            tvSub.setTypeface(HogwartsTheme.getUi(getContext()));
            textCol.addView(tvSub);
        }

        row.addView(textCol, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f));
        row.addView(spinner);
        highlightControlRow(row, spinner);
        return row;
    }

    private Spinner createStyledSpinner(Context context) {
        Spinner spinner = new Spinner(context, Spinner.MODE_DROPDOWN);
        spinner.setFocusable(true);
        spinner.setFocusableInTouchMode(true);
        spinner.setBackground(focusBackground(HogwartsTheme.COLOR_CARD_BG, Color.parseColor("#77c7a45d")));
        spinner.setPopupBackgroundDrawable(new android.graphics.drawable.ColorDrawable(HogwartsTheme.COLOR_INK));

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                HogwartsTheme.dp(context, 195), HogwartsTheme.dp(context, 38)
        );
        spinner.setLayoutParams(lp);
        return spinner;
    }

    private ArrayAdapter<String> createThemedAdapter(Context context, List<String> items) {
        return new ArrayAdapter<String>(context, android.R.layout.simple_spinner_item, items) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View v = super.getView(position, convertView, parent);
                if (v instanceof TextView) {
                    TextView tv = (TextView) v;
                    tv.setTextColor(HogwartsTheme.COLOR_PAPER);
                    tv.setTextSize(12);
                    tv.setTypeface(HogwartsTheme.getUi(getContext()));
                    tv.setPadding(HogwartsTheme.dp(getContext(), 8), 0, HogwartsTheme.dp(getContext(), 8), 0);
                    tv.setSingleLine(true);
                    tv.setEllipsize(TextUtils.TruncateAt.END);
                }
                return v;
            }

            @Override
            public View getDropDownView(int position, View convertView, ViewGroup parent) {
                View v = super.getDropDownView(position, convertView, parent);
                if (v instanceof TextView) {
                    TextView tv = (TextView) v;
                    tv.setTextColor(HogwartsTheme.COLOR_PAPER);
                    tv.setTextSize(12);
                    tv.setTypeface(HogwartsTheme.getUi(getContext()));
                    tv.setBackground(stateBackground(HogwartsTheme.COLOR_INK, Color.TRANSPARENT,
                            new int[]{android.R.attr.state_focused, android.R.attr.state_selected,
                                    android.R.attr.state_pressed}));
                    tv.setSingleLine(false);
                    tv.setMinHeight(HogwartsTheme.dp(getContext(), 44));
                    tv.setPadding(HogwartsTheme.dp(getContext(), 12), HogwartsTheme.dp(getContext(), 10),
                            HogwartsTheme.dp(getContext(), 12), HogwartsTheme.dp(getContext(), 10));
                }
                return v;
            }
        };
    }

    private void highlightControlRow(ViewGroup row, View control) {
        row.setTag(control);
        int inset = HogwartsTheme.dp(getContext(), 10);
        row.setPadding(inset, row.getPaddingTop(), inset, row.getPaddingBottom());
        row.setBackground(focusBackground(Color.TRANSPARENT, Color.TRANSPARENT));
        control.setOnFocusChangeListener((view, focused) -> {
            row.setActivated(focused);
            view.invalidate();
            if (focused && row.getWidth() > 0 && row.getHeight() > 0) {
                row.requestRectangleOnScreen(new android.graphics.Rect(0, 0, row.getWidth(), row.getHeight()), true);
            }
        });
    }

    private StateListDrawable focusBackground(int normalColor, int normalBorderColor) {
        return stateBackground(normalColor, normalBorderColor,
                new int[]{android.R.attr.state_focused, android.R.attr.state_selected,
                        android.R.attr.state_activated, android.R.attr.state_pressed});
    }

    private StateListDrawable stateBackground(int normalColor, int normalBorderColor, int[] highlightedStates) {
        StateListDrawable states = new StateListDrawable();
        for (int state : highlightedStates) {
            states.addState(new int[]{state}, controlBackground(HogwartsTheme.COLOR_BUTTON_FOCUS,
                    HogwartsTheme.COLOR_ACCENT, 2));
        }
        states.addState(new int[]{}, controlBackground(normalColor, normalBorderColor, 1));
        return states;
    }

    private GradientDrawable controlBackground(int fill, int stroke, int widthDp) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(fill);
        background.setCornerRadius(HogwartsTheme.dp(getContext(), 6));
        background.setStroke(HogwartsTheme.dp(getContext(), widthDp), stroke);
        return background;
    }

    private void setupHighlightSoundSpinner(Spinner spinner) {
        List<String> names = new ArrayList<>();
        int selectedIndex = 0;
        String cur = prefs.getHighlightSound();
        for (int i = 0; i < CatalogData.HIGHLIGHT_SOUNDS.size(); i++) {
            HighlightSound hs = CatalogData.HIGHLIGHT_SOUNDS.get(i);
            names.add(hs.getName());
            if (hs.getId().equals(cur)) selectedIndex = i;
        }
        spinner.setAdapter(createThemedAdapter(getContext(), names));
        spinner.setSelection(selectedIndex);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                prefs.setHighlightSound(CatalogData.HIGHLIGHT_SOUNDS.get(pos).getId());
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    private void setupMusicSpinner(Spinner spinner) {
        List<String> names = new ArrayList<>();
        int selectedIndex = 0;
        String cur = prefs.getMusicTrack();
        for (int i = 0; i < CatalogData.MUSIC_TRACKS.size(); i++) {
            MusicTrack mt = CatalogData.MUSIC_TRACKS.get(i);
            names.add(mt.getName());
            if (mt.getId().equals(cur)) selectedIndex = i;
        }
        spinner.setAdapter(createThemedAdapter(getContext(), names));
        spinner.setSelection(selectedIndex);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                String selected = CatalogData.MUSIC_TRACKS.get(pos).getId();
                if (!selected.equals(prefs.getMusicTrack())) {
                    prefs.setMusicTrack(selected);
                    audioController.updateMusic();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    private void setupRotationSpinner(Spinner spinner) {
        String[] options = {"Вручну", "Кожні 60 секунд", "Кожні 3 хвилини", "Кожні 10 хвилин"};
        int[] seconds = {0, 60, 180, 600};
        int selectedIndex = 0;
        int cur = prefs.getRotationSeconds();
        for (int i = 0; i < seconds.length; i++) {
            if (seconds[i] == cur) selectedIndex = i;
        }
        spinner.setAdapter(createThemedAdapter(getContext(), Arrays.asList(options)));
        spinner.setSelection(selectedIndex);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                prefs.setRotationSeconds(seconds[pos]);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    private void setupIdleSpinner(Spinner spinner) {
        String[] options = {"Вимкнено", "Через 5 хвилин", "Через 15 хвилин"};
        int[] seconds = {0, 300, 900};
        int selectedIndex = 0;
        int cur = prefs.getIdleSeconds();
        for (int i = 0; i < seconds.length; i++) {
            if (seconds[i] == cur) selectedIndex = i;
        }
        spinner.setAdapter(createThemedAdapter(getContext(), Arrays.asList(options)));
        spinner.setSelection(selectedIndex);
        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                prefs.setIdleSeconds(seconds[pos]);
            }
            @Override public void onNothingSelected(AdapterView<?> p) {}
        });
    }

    private String getTechniqueName(String id) {
        for (Technique t : CatalogData.TECHNIQUES) {
            if (t.getId().equals(id)) return t.getName();
        }
        return CatalogData.TECHNIQUES.get(0).getName();
    }

    public void setHomeScreenActive(boolean active) {
        homeScreenValueText.setText(active ? "Гоґвортс · вибрано" : "Зробити основним");
    }

    public void setHomeRedirectEnabled(boolean enabled) {
        homeRedirectValueText.setText(enabled ? R.string.home_redirect_enabled : R.string.home_redirect_disabled);
    }

    public void focusInitial() {
        if (content.getChildCount() > 0) focusRow(content.getChildAt(0));
    }

    private void focusRow(View row) {
        post(() -> {
            if (row.getParent() == content && isAttachedToWindow()) {
                row.requestFocusFromTouch();
                row.requestFocus();
            }
        });
    }
}
