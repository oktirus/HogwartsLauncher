package ua.hogwarts.tv.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

import ua.hogwarts.tv.launcher.apps.AppManager;
import ua.hogwarts.tv.launcher.apps.HomeRedirectService;
import ua.hogwarts.tv.launcher.apps.HomeScreenSetup;
import ua.hogwarts.tv.launcher.audio.AudioController;
import ua.hogwarts.tv.launcher.model.AppItem;
import ua.hogwarts.tv.launcher.model.CatalogData;
import ua.hogwarts.tv.launcher.model.Quote;
import ua.hogwarts.tv.launcher.model.Scene;
import ua.hogwarts.tv.launcher.model.Technique;
import ua.hogwarts.tv.launcher.panels.*;
import ua.hogwarts.tv.launcher.prefs.PreferencesManager;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;
import ua.hogwarts.tv.launcher.updates.UpdateController;
import ua.hogwarts.tv.launcher.views.*;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private PreferencesManager prefs;
    private AppManager appManager;
    private HomeScreenSetup homeScreenSetup;
    private AudioController audioController;
    private SpellRenderer spellRenderer;

    private FrameLayout rootLayout;
    private LinearLayout mainShell;
    private CastleBackgroundView backgroundView;
    private SpellFocusView spellFocusView;
    private DockView dockView;
    private ToastOverlay toastOverlay;
    private AmbientOverlay ambientOverlay;

    private TextView timeView;
    private TextView dateView;
    private TextView updateNotice;
    private LauncherResourceMonitor resources;
    private HeroTitleView heroTitleView;
    private TextView heroDescView;
    private TextView quoteAuthorView;
    private OutlinedGlyphButton sceneChoiceBtn;
    private SpellShortcutButton spellBtn;
    private LinearLayout brandHeader;
    private OutlinedGlyphButton gameBtn;
    private OutlinedGlyphButton settingsBtn;

    private FrameLayout modalContainer;
    private FrameLayout contextMenuContainer;
    private LibraryPanel libraryPanel;
    private OrderPanel orderPanel;
    private ScenesPanel scenesPanel;
    private SpellsPanel spellsPanel;
    private SettingsPanel settingsPanel;
    private HogwartsRunnerView runnerGameView;
    private View activePanel = null;
    private View lastFocusedView = null;
    private String lastFocusedPackage = null;
    private boolean lastFocusedIsLibrary = false;
    private boolean activityResumed;
    private UpdateController updateController;
    private final Runnable updateCheckRunnable = new Runnable() {
        @Override public void run() {
            if (!activityResumed) return;
            updateController.checkAutomatically();
            mainHandler.postDelayed(this, 60_000L);
        }
    };
    private boolean appInventoryReady;
    private boolean focusFirstAppOnHomeEntry = true;
    private ViewTreeObserver.OnGlobalFocusChangeListener focusChangeListener;
    private final ViewTreeObserver.OnGlobalLayoutListener homeEntryLayoutListener = () -> {
        if (focusFirstAppOnHomeEntry) restoreHomeFocus();
    };

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Runnable rotationRunnable;
    private Runnable idleRunnable;
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            updateClock();
            mainHandler.postDelayed(this, 10000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );

        prefs = new PreferencesManager(this);
        appManager = new AppManager(this, prefs);
        homeScreenSetup = new HomeScreenSetup(this, savedInstanceState);
        if (HomeRedirectService.ACTION_REDIRECTED_HOME.equals(getIntent().getAction())) {
            homeScreenSetup.onRedirectedHome();
        }
        updateController = new UpdateController(this, () -> activityResumed && hasWindowFocus()
                && activePanel == null && ambientOverlay != null && ambientOverlay.getVisibility() != View.VISIBLE
                && !isContextMenuOpen()
                && !homeScreenSetup.isPromptShowing() && !audioController.isLaunching()
                && !updateController.isShowing(), this::showAvailableUpdate);
        audioController = new AudioController(this, prefs);
        spellRenderer = new SpellRenderer(this);

        buildLayout();
        updateController.restoreAvailability();

        applyScene(prefs.getScene(), false);
        applyTechnique(prefs.getTechnique());
        dockView.render();
        wireSpatialNavigation();
        updateClock();
        restoreHomeFocus();

        audioController.updateMusic();
        setupTimers();
        resetIdleTimer();
    }

    private void buildLayout() {
        rootLayout = new FrameLayout(this);
        rootLayout.setBackgroundColor(HogwartsTheme.COLOR_BG);

        backgroundView = new CastleBackgroundView(this);
        backgroundView.setMotionEnabled(prefs.isMotionEnabled());
        rootLayout.addView(backgroundView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        mainShell = new LinearLayout(this);
        mainShell.setOrientation(LinearLayout.VERTICAL);
        mainShell.setPadding(dp(40), dp(20), dp(40), dp(8));

        mainShell.addView(createTopBar());

        LinearLayout heroSection = createHeroSection();
        mainShell.addView(heroSection, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1.0f
        ));

        mainShell.addView(createAppSection());
        mainShell.addView(createFooter());

        spellFocusView = new SpellFocusView(this, spellRenderer);
        spellFocusView.setMotionEnabled(prefs.isMotionEnabled());
        spellFocusView.setTechnique(prefs.getTechnique());
        rootLayout.addView(spellFocusView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        mainShell.setElevation(10f);
        rootLayout.addView(mainShell, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        modalContainer = new FrameLayout(this);
        modalContainer.setVisibility(View.GONE);
        modalContainer.setElevation(50f);
        rootLayout.addView(modalContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        ambientOverlay = new AmbientOverlay(this);
        ambientOverlay.setVisibility(View.GONE);
        ambientOverlay.setElevation(60f);
        ambientOverlay.setOnAmbientExitListener(this::exitAmbient);
        rootLayout.addView(ambientOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        toastOverlay = new ToastOverlay(this);
        rootLayout.addView(toastOverlay, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        contextMenuContainer = new FrameLayout(this);
        contextMenuContainer.setVisibility(View.GONE);
        contextMenuContainer.setElevation(70f);
        rootLayout.addView(contextMenuContainer, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT
        ));

        setContentView(rootLayout);
        focusChangeListener = (oldFocus, newFocus) -> {
            if (isInside(newFocus, dockView)) {
                spellFocusView.setTargetView(newFocus);
            } else if (newFocus != null && newFocus != rootLayout) {
                spellFocusView.setTargetView(null);
            }
            if (activePanel == null && newFocus != null && newFocus != rootLayout
                    && !isInside(newFocus, modalContainer) && !isInside(newFocus, ambientOverlay)
                    && !isInside(newFocus, contextMenuContainer)) rememberHomeFocus(newFocus);
        };
        rootLayout.getViewTreeObserver().addOnGlobalFocusChangeListener(focusChangeListener);
        rootLayout.getViewTreeObserver().addOnGlobalLayoutListener(homeEntryLayoutListener);
    }

    private LinearLayout createTopBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)
        ));

        // Non-focusable engraved cinema header: Crest + "Гоґвортс" / "КІНОХРОНІКИ"
        brandHeader = new LinearLayout(this);
        brandHeader.setOrientation(LinearLayout.HORIZONTAL);
        brandHeader.setGravity(Gravity.CENTER_VERTICAL);
        brandHeader.setFocusable(false);
        brandHeader.setClickable(false);

        GlyphIconView crest = new GlyphIconView(this);
        crest.setGlyph(GlyphIconView.Glyph.HOGWARTS_CREST);
        crest.setIconColor(HogwartsTheme.COLOR_ACCENT);
        LinearLayout.LayoutParams crestLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        crestLp.setMarginEnd(dp(10));
        brandHeader.addView(crest, crestLp);

        LinearLayout titleStack = new LinearLayout(this);
        titleStack.setOrientation(LinearLayout.VERTICAL);

        TextView brandTitle = new TextView(this);
        brandTitle.setText("Гоґвортс");
        brandTitle.setTextColor(HogwartsTheme.COLOR_PAPER);
        brandTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        brandTitle.setLetterSpacing(0.04f);
        brandTitle.setTypeface(HogwartsTheme.getDisplayBold(this));
        brandTitle.setShadowLayer(12f, 0f, 2f, 0xcc040a10);
        titleStack.addView(brandTitle);

        TextView brandSub = new TextView(this);
        brandSub.setText("КІНОХРОНІКИ");
        brandSub.setTextColor(HogwartsTheme.COLOR_GOLD);
        brandSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
        brandSub.setLetterSpacing(0.24f);
        brandSub.setTypeface(HogwartsTheme.getUiBold(this));
        titleStack.addView(brandSub);

        brandHeader.addView(titleStack);
        bar.addView(brandHeader);

        bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1.0f));

        LinearLayout topStatus = new LinearLayout(this);
        topStatus.setOrientation(LinearLayout.HORIZONTAL);
        topStatus.setGravity(Gravity.CENTER_VERTICAL);

        updateNotice = new TextView(this);
        updateNotice.setTextColor(HogwartsTheme.COLOR_ACCENT);
        updateNotice.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        updateNotice.setTypeface(HogwartsTheme.getUiBold(this));
        updateNotice.setSingleLine(true);
        updateNotice.setEllipsize(android.text.TextUtils.TruncateAt.END);
        updateNotice.setMaxWidth(dp(140));
        updateNotice.setPaddingRelative(0, 0, dp(12), 0);
        updateNotice.setVisibility(View.GONE);
        topStatus.addView(updateNotice);

        LinearLayout clockLayout = new LinearLayout(this);
        clockLayout.setOrientation(LinearLayout.VERTICAL);
        clockLayout.setGravity(Gravity.END);
        clockLayout.setPadding(0, 0, dp(12), 0);

        timeView = new TextView(this);
        timeView.setTextColor(HogwartsTheme.COLOR_PAPER);
        timeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        timeView.setTypeface(HogwartsTheme.getDisplayBold(this));
        timeView.setShadowLayer(8f, 0f, 2f, 0xaa040a10);
        clockLayout.addView(timeView);

        dateView = new TextView(this);
        dateView.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        dateView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        dateView.setTypeface(HogwartsTheme.getUi(this));
        clockLayout.addView(dateView);

        topStatus.addView(clockLayout);

        gameBtn = new OutlinedGlyphButton(this);
        gameBtn.setBorderless(true);
        gameBtn.setGlyph(GlyphIconView.Glyph.BROOM_GAME);
        gameBtn.setIconSize(20);
        gameBtn.setContentDescription("Мінігра: Політ над замком");
        gameBtn.setOnClickListener(v -> openGame());
        topStatus.addView(gameBtn);

        settingsBtn = new OutlinedGlyphButton(this);
        settingsBtn.setBorderless(true);
        settingsBtn.setGlyph(GlyphIconView.Glyph.GRIMOIRE);
        settingsBtn.setIconSize(19);
        settingsBtn.setContentDescription("Налаштування");
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        );
        slp.setMargins(dp(6), 0, 0, 0);
        settingsBtn.setLayoutParams(slp);
        settingsBtn.setOnClickListener(v -> openSettings());
        topStatus.addView(settingsBtn);

        bar.addView(topStatus);
        return bar;
    }

    private void showAvailableUpdate(String versionName) {
        updateNotice.setText(versionName == null ? null : "Нова версія " + versionName);
        updateNotice.setVisibility(versionName == null ? View.GONE : View.VISIBLE);
    }

    private LinearLayout createHeroSection() {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.BOTTOM);
        hero.setPadding(0, 0, 0, dp(8));

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        hero.addView(copy, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        heroTitleView = new HeroTitleView(this);
        copy.addView(heroTitleView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        heroDescView = new TextView(this);
        heroDescView.setTextColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        heroDescView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        heroDescView.setTypeface(HogwartsTheme.getUi(this));
        heroDescView.setMaxWidth(dp(410));
        heroDescView.setShadowLayer(8f, 0f, 2f, 0xaa040a10);
        heroDescView.setPadding(0, dp(4), 0, 0);
        copy.addView(heroDescView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        quoteAuthorView = new TextView(this);
        quoteAuthorView.setTextColor(HogwartsTheme.COLOR_GOLD);
        quoteAuthorView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        quoteAuthorView.setTypeface(HogwartsTheme.getUiBold(this));
        quoteAuthorView.setPadding(0, dp(3), 0, dp(10));
        copy.addView(quoteAuthorView);

        sceneChoiceBtn = new OutlinedGlyphButton(this);
        sceneChoiceBtn.setPill(true);
        sceneChoiceBtn.setGlyph(GlyphIconView.Glyph.CHAPTERS);
        sceneChoiceBtn.setOnClickListener(v -> openScenes());
        sceneChoiceBtn.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ));
        copy.addView(sceneChoiceBtn);

        return hero;
    }

    private LinearLayout createAppSection() {
        LinearLayout section = new LinearLayout(this);
        section.setOrientation(LinearLayout.VERTICAL);

        LinearLayout heading = new LinearLayout(this);
        heading.setOrientation(LinearLayout.HORIZONTAL);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPaddingRelative(dp(4), dp(4), 0, dp(4));

        GlyphIconView sealIcon = new GlyphIconView(this);
        sealIcon.setGlyph(GlyphIconView.Glyph.WAX_SEAL);
        sealIcon.setIconColor(HogwartsTheme.COLOR_ACCENT);
        int sealSize = dp(18);
        LinearLayout.LayoutParams sealLp = new LinearLayout.LayoutParams(sealSize, sealSize);
        sealLp.setMarginEnd(dp(8));
        heading.addView(sealIcon, sealLp);

        TextView title = new TextView(this);
        title.setText("Улюблені застосунки");
        title.setTextColor(HogwartsTheme.COLOR_PAPER);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setTypeface(HogwartsTheme.getUiBold(this));
        heading.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        spellBtn = new SpellShortcutButton(this);
        spellBtn.setOnClickListener(v -> openTechniques());
        heading.addView(spellBtn);

        section.addView(heading);

        dockView = new DockView(this, appManager);
        dockView.setOnDockItemClickListener(new DockView.OnDockItemClickListener() {
            @Override public void onAppClick(AppItem app) { launchApp(app); }
            @Override public void onAppLongClick(View view, AppItem app, int position) {
                showContextMenu(app, true, position, view);
            }
            @Override public void onLibraryClick() { openLibrary(); }
        });
        dockView.setOnDockItemFocusListener(new DockView.OnDockItemFocusListener() {
            @Override public void onItemFocused(View view, AppItem app) {
                if (activePanel != null || (ambientOverlay != null && ambientOverlay.getVisibility() == View.VISIBLE)) return;
                lastFocusedView = view;
                lastFocusedPackage = app != null ? app.getPackageName() : null;
                lastFocusedIsLibrary = false;
                spellFocusView.setTargetView(view);
                resetIdleTimer();
            }
            @Override public void onLibraryFocused(View view) {
                if (activePanel != null || (ambientOverlay != null && ambientOverlay.getVisibility() == View.VISIBLE)) return;
                lastFocusedView = view;
                lastFocusedPackage = null;
                lastFocusedIsLibrary = true;
                spellFocusView.setTargetView(view);
                resetIdleTimer();
            }
            @Override public void onDockFocusCleared() {
                spellFocusView.setTargetView(null);
            }
        });
        section.addView(dockView);

        return section;
    }

    private LinearLayout createFooter() {
        LinearLayout footer = new LinearLayout(this);
        footer.setOrientation(LinearLayout.HORIZONTAL);
        footer.setGravity(Gravity.CENTER_VERTICAL);
        footer.setPadding(0, dp(12), 0, dp(4));

        TextView guide = new TextView(this);
        guide.setText("↔ обрати  |  OK відкрити  |  Затиснути OK — дії  |  ☰ налаштування");
        guide.setTextColor(HogwartsTheme.COLOR_MUTED);
        guide.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        guide.setTypeface(HogwartsTheme.getUi(this));
        footer.addView(guide, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView resourceStats = new TextView(this);
        resourceStats.setTextColor(HogwartsTheme.COLOR_PAPER);
        resourceStats.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        resourceStats.setTypeface(HogwartsTheme.getUi(this));
        resourceStats.setSingleLine(true);
        resourceStats.setPaddingRelative(dp(8), 0, dp(12), 0);
        resourceStats.setVisibility(View.GONE);
        footer.addView(resourceStats);
        resources = new LauncherResourceMonitor(resourceStats, mainHandler);

        TextView tag = new TextView(this);
        tag.setText("Гоґвортс · Кінохроніки");
        tag.setTextColor(HogwartsTheme.COLOR_ACCENT);
        tag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tag.setTypeface(HogwartsTheme.getUiBold(this));
        footer.addView(tag);

        return footer;
    }

    public void wireSpatialNavigation() {
        View firstCard = dockView != null ? dockView.getFirstCard() : null;
        View archiveCard = dockView != null ? dockView.getArchiveCard() : null;

        if (sceneChoiceBtn != null) {
            if (sceneChoiceBtn.getId() == View.NO_ID) sceneChoiceBtn.setId(View.generateViewId());
            if (firstCard != null) {
                if (firstCard.getId() == View.NO_ID) firstCard.setId(View.generateViewId());
                firstCard.setNextFocusUpId(sceneChoiceBtn.getId());
                firstCard.setNextFocusLeftId(firstCard.getId());
                sceneChoiceBtn.setNextFocusDownId(firstCard.getId());
            }
            if (gameBtn != null) {
                if (gameBtn.getId() == View.NO_ID) gameBtn.setId(View.generateViewId());
                sceneChoiceBtn.setNextFocusUpId(gameBtn.getId());
                sceneChoiceBtn.setNextFocusRightId(spellBtn != null ? spellBtn.getId() : gameBtn.getId());
            }
        }

        if (gameBtn != null && settingsBtn != null) {
            if (gameBtn.getId() == View.NO_ID) gameBtn.setId(View.generateViewId());
            if (settingsBtn.getId() == View.NO_ID) settingsBtn.setId(View.generateViewId());
            gameBtn.setNextFocusRightId(settingsBtn.getId());
            settingsBtn.setNextFocusLeftId(gameBtn.getId());
            if (sceneChoiceBtn != null) {
                gameBtn.setNextFocusLeftId(sceneChoiceBtn.getId());
            }
        }

        if (spellBtn != null) {
            if (spellBtn.getId() == View.NO_ID) spellBtn.setId(View.generateViewId());
            if (archiveCard != null) {
                if (archiveCard.getId() == View.NO_ID) archiveCard.setId(View.generateViewId());
                archiveCard.setNextFocusUpId(spellBtn.getId());
                archiveCard.setNextFocusRightId(archiveCard.getId());
                spellBtn.setNextFocusDownId(archiveCard.getId());
            }
            if (sceneChoiceBtn != null) {
                spellBtn.setNextFocusLeftId(sceneChoiceBtn.getId());
            }
            if (gameBtn != null) {
                if (gameBtn.getId() == View.NO_ID) gameBtn.setId(View.generateViewId());
                spellBtn.setNextFocusUpId(gameBtn.getId());
                gameBtn.setNextFocusDownId(spellBtn.getId());
                if (settingsBtn != null) settingsBtn.setNextFocusDownId(spellBtn.getId());
            }
        }
    }

    private void updateClock() {
        Date now = new Date();
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", new Locale("uk", "UA"));
        SimpleDateFormat dateFmt = new SimpleDateFormat("EEEE, d MMMM", new Locale("uk", "UA"));
        if (timeView != null) timeView.setText(timeFmt.format(now));
        if (dateView != null) dateView.setText(dateFmt.format(now));
    }

    private void applyScene(String sceneId, boolean animate) {
        Scene scene = CatalogData.SCENES.stream()
                .filter(s -> s.getId().equals(sceneId)).findFirst().orElse(CatalogData.SCENES.get(0));
        prefs.setScene(scene.getId());
        backgroundView.setScene(scene, animate);

        Quote q = CatalogData.QUOTES.get(scene.getId());
        if (q != null) {
            heroTitleView.setTitle(scene.getTitle());
            heroDescView.setText("«" + q.getText() + "»");
            quoteAuthorView.setText("— " + q.getCharacter());
        }

        if (sceneChoiceBtn != null) {
            sceneChoiceBtn.setText(scene.getName());
            sceneChoiceBtn.setContentDescription("Обрати розділ: " + scene.getName());
        }
    }

    private void applyTechnique(String techniqueId) {
        Technique tech = CatalogData.TECHNIQUES.stream()
                .filter(t -> t.getId().equals(techniqueId)).findFirst().orElse(CatalogData.TECHNIQUES.get(0));
        prefs.setTechnique(tech.getId());
        spellRenderer.trimMemory(SpellRenderer.platesFor(tech.getId()));
        spellFocusView.setTechnique(tech.getId());
        if (spellBtn != null) {
            spellBtn.setTechnique(tech.getName(), tech.getColor());
        }
    }

    private void launchApp(AppItem app) {
        if (audioController.isLaunching()) return;

        spellFocusView.triggerBurst();
        if (prefs.isAudioEnabled()) {
            String techId = prefs.getTechnique();
            Technique t = CatalogData.TECHNIQUES.stream()
                    .filter(x -> x.getId().equals(techId)).findFirst().orElse(null);
            String name = t != null ? t.getName() : "Чари";
            toastOverlay.show(name + "… Back — скасувати", 8000);
        }

        audioController.launchWithTechnique(prefs.getTechnique(), () -> {
            toastOverlay.hide();
            appManager.launchApp(app.getPackageName());
        });
    }

    private void showPanel(View panel) {
        if (activePanel == panel) return;
        if (activePanel == null) {
            rememberHomeFocus();
            focusFirstAppOnHomeEntry = false;
        }
        closeActivePanel();
        activePanel = panel;
        mainShell.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        modalContainer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        backgroundView.setDecorPaused(true);
        spellFocusView.setTargetView(null);
        modalContainer.removeAllViews();
        modalContainer.addView(panel);
        modalContainer.setVisibility(View.VISIBLE);
        updateResourceDisplay();
        panel.requestFocus();
    }

    private boolean isInside(View view, View ancestor) {
        for (View current = view; current != null; ) {
            if (current == ancestor) return true;
            android.view.ViewParent parent = current.getParent();
            current = parent instanceof View ? (View) parent : null;
        }
        return false;
    }

    private void rememberHomeFocus() {
        rememberHomeFocus(rootLayout.findFocus());
    }

    private void rememberHomeFocus(View focused) {
        if (focused == null || isInside(focused, modalContainer) || isInside(focused, ambientOverlay) || isInside(focused, contextMenuContainer)) return;
        lastFocusedView = focused;
        Object tag = focused.getTag();
        lastFocusedPackage = tag instanceof AppItem ? ((AppItem) tag).getPackageName() : null;
        lastFocusedIsLibrary = "archive".equals(tag);
    }

    private void restoreHomeFocus() {
        if (!activityResumed || activePanel != null || ambientOverlay.getVisibility() == View.VISIBLE
                || isContextMenuOpen()) return;
        View target = focusFirstAppOnHomeEntry ? dockView.getFirstCard() : null;
        if (!focusFirstAppOnHomeEntry && lastFocusedIsLibrary) {
            target = dockView.getArchiveCard();
        } else if (!focusFirstAppOnHomeEntry && lastFocusedPackage != null) {
            target = dockView.findCardByPackage(lastFocusedPackage);
        }
        if (target == null && lastFocusedView != null && lastFocusedView.isAttachedToWindow()) {
            target = lastFocusedView;
        }
        if (target == null) {
            target = dockView.getFirstCard();
        }
        if (target != null) {
            lastFocusedView = target;
            boolean inDock = isInside(target, dockView);
            spellFocusView.setTargetView(inDock ? target : null);
            target.requestFocusFromTouch();
            if (target.requestFocus() && appInventoryReady && target.isLaidOut()) focusFirstAppOnHomeEntry = false;
            final View fTarget = target;
            fTarget.post(() -> {
                if (!activityResumed || activePanel != null || ambientOverlay.getVisibility() == View.VISIBLE
                        || !fTarget.isAttachedToWindow() || lastFocusedView != fTarget) return;
                fTarget.requestFocusFromTouch();
                if (fTarget.requestFocus()) {
                    spellFocusView.setTargetView(isInside(fTarget, dockView) ? fTarget : null);
                    if (appInventoryReady && fTarget.isLaidOut()) focusFirstAppOnHomeEntry = false;
                }
            });
        }
    }

    public void closeActivePanel() {
        closeContextMenu(false);
        if (activePanel != null) {
            View closing = activePanel;
            if (closing instanceof HogwartsRunnerView) {
                ((HogwartsRunnerView) closing).release();
                runnerGameView = null;
            } else if (closing == scenesPanel) {
                scenesPanel.release();
                scenesPanel = null;
            } else if (closing == spellsPanel) {
                spellsPanel.release();
                spellsPanel = null;
            } else if (closing == libraryPanel) {
                libraryPanel.close();
                libraryPanel = null;
            } else if (closing == orderPanel) {
                orderPanel = null;
            } else if (closing == settingsPanel) {
                audioController.stopTechniquePreview();
                settingsPanel = null;
            }
            modalContainer.removeAllViews();
            modalContainer.setVisibility(View.GONE);
            modalContainer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            activePanel = null;
            mainShell.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            spellRenderer.trimMemory(SpellRenderer.platesFor(prefs.getTechnique()));
            backgroundView.setDecorPaused(false);
            backgroundView.setMotionEnabled(prefs.isMotionEnabled());
            spellFocusView.setMotionEnabled(prefs.isMotionEnabled());
            spellFocusView.setTechnique(prefs.getTechnique());
            updateResourceDisplay();
            setupTimers();
            resetIdleTimer();
            wireSpatialNavigation();
            restoreHomeFocus();
            updateController.onHomeAvailable();
        }
    }

    private void openLibrary() {
        if (libraryPanel == null) {
            libraryPanel = new LibraryPanel(this, appManager, dockView, spellRenderer);
            libraryPanel.setOnLibraryActionListener(new LibraryPanel.OnLibraryActionListener() {
                @Override public void onAppLaunch(AppItem app) { launchApp(app); }
                @Override public void onAppContextMenuRequested(View view, AppItem app) {
                    showContextMenu(app, false, -1, view);
                }
                @Override public void onOrderPanelRequested() { openOrder(); }
                @Override public void onCloseRequested() { closeActivePanel(); }
                @Override public void onAppFocused(View view, AppItem app) {
                    audioController.playFocusSound();
                }
            });
        }
        libraryPanel.setTechnique(prefs.getTechnique());
        libraryPanel.setMotionEnabled(prefs.isMotionEnabled());
        showPanel(libraryPanel);
        libraryPanel.open();
        audioController.playUiSound();
    }

    private void openOrder() {
        if (orderPanel == null) {
            orderPanel = new OrderPanel(this, appManager, dockView);
            orderPanel.setOnOrderActionListener(new OrderPanel.OnOrderActionListener() {
                @Override public void onBackToLibraryRequested() { openLibrary(); }
                @Override public void onCloseRequested() { closeActivePanel(); }
            });
        }
        showPanel(orderPanel);
        orderPanel.renderList();
        audioController.playUiSound();
    }

    private void openScenes() {
        if (scenesPanel == null) {
            scenesPanel = new ScenesPanel(this, prefs);
            scenesPanel.setOnSceneSelectedListener(new ScenesPanel.OnSceneSelectedListener() {
                @Override public void onSceneSelected(Scene scene) {
                    applyScene(scene.getId(), true);
                    closeActivePanel();
                }
                @Override public void onCloseRequested() { closeActivePanel(); }
            });
        }
        showPanel(scenesPanel);
        scenesPanel.renderScenes();
        audioController.playUiSound();
    }

    private void openTechniques() {
        if (spellsPanel == null) {
            spellsPanel = new SpellsPanel(this, prefs, spellRenderer);
            spellsPanel.setOnTechniqueSelectedListener(new SpellsPanel.OnTechniqueSelectedListener() {
                @Override public void onTechniqueSelected(Technique technique) {
                    applyTechnique(technique.getId());
                    View first = dockView.getFirstCard();
                    if (first != null) {
                        lastFocusedView = first;
                        lastFocusedPackage = first.getTag() instanceof AppItem ? ((AppItem) first.getTag()).getPackageName() : null;
                        lastFocusedIsLibrary = false;
                    }
                    closeActivePanel();
                    if (first != null) {
                        spellFocusView.setTargetView(first);
                        first.requestFocusFromTouch();
                        first.requestFocus();
                        first.post(() -> {
                            first.requestFocusFromTouch();
                            first.requestFocus();
                            spellFocusView.setTargetView(first);
                        });
                    }
                    spellFocusView.triggerBurst();
                    audioController.playUiSound();
                }
                @Override public void onCloseRequested() { closeActivePanel(); }
            });
        }
        showPanel(spellsPanel);
        spellsPanel.renderTechniques();
        audioController.playUiSound();
    }

    private void openSettings() {
        if (settingsPanel == null) {
            settingsPanel = new SettingsPanel(this, prefs, audioController);
            settingsPanel.setOnSettingsActionListener(new SettingsPanel.OnSettingsActionListener() {
                @Override public void onTechniquesRequested() { openTechniques(); }
                @Override public void onAmbientRequested() { enterAmbient(); }
                @Override public void onSystemSettingsRequested(String target) { appManager.openSettings(target); }
                @Override public void onHomeScreenRequested() { homeScreenSetup.openSelection(); }
                @Override public void onHomeRedirectRequested() { homeScreenSetup.showRedirectSettings(); }
                @Override public void onUpdatesRequested() { updateController.checkManually(); }
                @Override public void onRefreshAppsRequested() {
                    appManager.reloadAppsAsync(() -> {
                        if (!activityResumed || isDestroyed()) return;
                        dockView.render();
                        wireSpatialNavigation();
                        toastOverlay.show("Бібліотеку застосунків оновлено", 2500);
                    });
                }
                @Override public void onAboutRequested() { showAboutDialog(); }
                @Override public void onResourcesChanged() { updateResourceDisplay(); }
                @Override public void onCloseRequested() { closeActivePanel(); }
            });
        }
        showPanel(settingsPanel);
        updateHomeSettingsStatus();
        settingsPanel.focusInitial();
        audioController.playUiSound();
    }

    private void updateHomeSettingsStatus() {
        if (settingsPanel == null) return;
        settingsPanel.setHomeScreenActive(homeScreenSetup.isDefaultHome());
        settingsPanel.setHomeRedirectEnabled(HomeRedirectService.isEnabled(this));
    }

    private void updateResourceDisplay() {
        resources.setActive(activityResumed && mainShell.getVisibility() == View.VISIBLE
                && !(activePanel instanceof HogwartsRunnerView)
                && prefs.shouldShowResources());
    }

    private void openGame() {
        if (runnerGameView == null) {
            audioController.prepareRunnerSounds();
            runnerGameView = new HogwartsRunnerView(this, prefs);
            runnerGameView.setOnExitListener(this::closeActivePanel);
            runnerGameView.setSoundCallbacks(audioController::playRunnerSound, audioController::stopRunnerSounds);
        }
        showPanel(runnerGameView);
        runnerGameView.onResumeLifecycle();
        audioController.playUiSound();
    }

    private void showAboutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Гоґвортс · Кінохроніки")
                .setMessage("Нативний Android TV лаунчер у стилі кінофільмів про Гаррі Поттера (35mm естетика Гоґвортсу).\n"
                        + "Розробник: Oktirus\n\n"
                        + "• Широкоекранні кінематографічні сцени Гоґвортсу з паралаксом і світлом свічок\n"
                        + "• Вільні реалістичні кінореквізити-іконки без рамок\n"
                        + "• 6 чарів навігації: Золотий снич, Патронус, Люмос, Фенікс, Часоворот і Совина пошта\n"
                        + "• Улюблені застосунки у власному порядку та мінігра «Політ над замком»\n\n"
                        + "Побудовано на Android Views та hardware-accelerated Custom Canvas без WebView.\n"
                        + "Фанатський некомерційний проєкт. Права на фільми й твори про Гаррі Поттера належать їхнім правовласникам.")
                .setPositiveButton("Зрозуміло", null)
                .show();
    }

    private View lastContextMenuOriginView;

    private boolean isContextMenuOpen() {
        return contextMenuContainer != null && contextMenuContainer.getVisibility() == View.VISIBLE;
    }

    public void showContextMenu(AppItem app, boolean isFromDock, int dockPosition, View originView) {
        if (!activityResumed || isDestroyed() || isFinishing()) return;
        this.lastContextMenuOriginView = originView;
        mainShell.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        if (activePanel != null && modalContainer != null) {
            modalContainer.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        }
        contextMenuContainer.removeAllViews();
        List<AppItem> dockApps = appManager.getDockApps();
        AppContextMenuPanel panel = new AppContextMenuPanel(this, app, isFromDock,
                dockPosition, dockApps.size(), new AppContextMenuPanel.OnContextMenuActionListener() {
            @Override public void onLaunch(AppItem a) { closeContextMenu(); launchApp(a); }

            @Override
            public void onTogglePin(AppItem a) {
                lastContextMenuOriginView = null;
                closeContextMenu();
                boolean nowPinned = appManager.togglePin(a.getPackageName());
                if (dockView != null) dockView.render();
                wireSpatialNavigation();
                if (libraryPanel != null) libraryPanel.renderApps();
                if (orderPanel != null) orderPanel.renderList();
                audioController.playUiSound();
                String message = "☆ Прибрано з обраного";
                if (nowPinned) {
                    boolean visibleOnHome = dockView.findCardByPackage(a.getPackageName()) != null;
                    message = visibleOnHome ? "★ Додано до обраного й показано на головному екрані"
                            : "★ Додано до обраного · поза головним екраном";
                }
                toastOverlay.show(message, 2500);
                if (activePanel == libraryPanel && libraryPanel != null) {
                    View newCard = libraryPanel.findCardByPackage(a.getPackageName());
                    if (newCard != null) newCard.post(newCard::requestFocus);
                } else if (dockView != null) {
                    View newCard = dockView.findCardByPackage(a.getPackageName());
                    if (newCard != null) newCard.post(newCard::requestFocus);
                    else restoreHomeFocus();
                } else {
                    restoreHomeFocus();
                }
            }

            @Override
            public void onMove(AppItem a, int direction) {
                lastContextMenuOriginView = null;
                closeContextMenu();
                appManager.moveFavorite(a.getPackageName(), direction);
                if (dockView != null) dockView.render();
                wireSpatialNavigation();
                if (orderPanel != null) orderPanel.renderList();
                audioController.playUiSound();
                if (dockView != null) {
                    View newCard = dockView.findCardByPackage(a.getPackageName());
                    if (newCard != null) newCard.post(newCard::requestFocus);
                }
            }

            @Override public void onOpenOrder() { lastContextMenuOriginView = null; closeContextMenu(); openOrder(); }
            @Override public void onAppInfo(AppItem a) { closeContextMenu(); openAppInfo(a); }
            @Override public void onDismiss() { closeContextMenu(); }
        });

        contextMenuContainer.addView(panel);
        contextMenuContainer.setVisibility(View.VISIBLE);
        audioController.playUiSound();
    }

    public void closeContextMenu() { closeContextMenu(true); }

    private void closeContextMenu(boolean restoreFocus) {
        if (isContextMenuOpen()) {
            contextMenuContainer.removeAllViews();
            contextMenuContainer.setVisibility(View.GONE);
            if (modalContainer != null) modalContainer.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            if (activePanel == null) mainShell.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
            if (restoreFocus && lastContextMenuOriginView != null && lastContextMenuOriginView.isAttachedToWindow()) {
                lastContextMenuOriginView.requestFocus();
            } else if (restoreFocus && activePanel == null) {
                restoreHomeFocus();
            }
            lastContextMenuOriginView = null;
        }
    }

    public void openAppInfo(AppItem app) {
        if (app == null) return;
        try {
            Intent intent = new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(android.net.Uri.parse("package:" + app.getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
        } catch (Exception e) {
            Toast.makeText(this, "Не вдалося відкрити налаштування", Toast.LENGTH_SHORT).show();
        }
    }

    private void enterAmbient() {
        if (activePanel == null) rememberHomeFocus();
        audioController.stopTechniquePreview();
        closeActivePanel();
        spellFocusView.setTargetView(null);
        ambientOverlay.start();
        mainShell.setVisibility(View.INVISIBLE);
        updateResourceDisplay();
        mainShell.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        backgroundView.setDecorPaused(true);
    }

    private void exitAmbient() {
        ambientOverlay.stop();
        mainShell.setVisibility(View.VISIBLE);
        updateResourceDisplay();
        mainShell.setDescendantFocusability(ViewGroup.FOCUS_AFTER_DESCENDANTS);
        backgroundView.setDecorPaused(false);
        resetIdleTimer();
        restoreHomeFocus();
        updateController.onHomeAvailable();
    }

    private void setupTimers() {
        mainHandler.removeCallbacks(clockRunnable);
        mainHandler.post(clockRunnable);
        setupRotationTimer();
    }

    private void setupRotationTimer() {
        if (rotationRunnable != null) mainHandler.removeCallbacks(rotationRunnable);
        int rotSec = prefs.getRotationSeconds();
        if (rotSec > 0) {
            rotationRunnable = new Runnable() {
                @Override
                public void run() {
                    if (activePanel == null && ambientOverlay.getVisibility() != View.VISIBLE) {
                        int currentIndex = 0;
                        for (int i = 0; i < CatalogData.SCENES.size(); i++) {
                            if (CatalogData.SCENES.get(i).getId().equals(prefs.getScene())) {
                                currentIndex = i;
                                break;
                            }
                        }
                        int nextIndex = (currentIndex + 1) % CatalogData.SCENES.size();
                        applyScene(CatalogData.SCENES.get(nextIndex).getId(), true);
                    }
                    mainHandler.postDelayed(this, rotSec * 1000L);
                }
            };
            mainHandler.postDelayed(rotationRunnable, rotSec * 1000L);
        }
    }

    private void resetIdleTimer() {
        if (idleRunnable != null) mainHandler.removeCallbacks(idleRunnable);
        int idleSec = prefs.getIdleSeconds();
        if (idleSec > 0) {
            idleRunnable = () -> {
                if (activePanel == null && ambientOverlay.getVisibility() != View.VISIBLE
                        && !homeScreenSetup.isPromptShowing() && !updateController.isShowing()) {
                    enterAmbient();
                } else {
                    resetIdleTimer();
                }
            };
            mainHandler.postDelayed(idleRunnable, idleSec * 1000L);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        resetIdleTimer();

        int keyCode = event.getKeyCode();
        boolean back = keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE;
        boolean menu = keyCode == KeyEvent.KEYCODE_MENU;
        if (event.getAction() == KeyEvent.ACTION_DOWN && (back || menu) && event.getRepeatCount() > 0) {
            return true;
        }

        if (isContextMenuOpen()) {
            if (event.getAction() == KeyEvent.ACTION_DOWN && (back || menu)) {
                closeContextMenu();
                return true;
            }
            return super.dispatchKeyEvent(event);
        }

        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            if (back) {
                if (audioController.cancelPendingLaunch()) {
                    toastOverlay.hide();
                    updateController.onHomeAvailable();
                    return true;
                }
                if (ambientOverlay.getVisibility() == View.VISIBLE) {
                    exitAmbient();
                    return true;
                }
                if (activePanel != null) {
                    if (activePanel != settingsPanel || !settingsPanel.goBack()) closeActivePanel();
                    return true;
                }
                View firstCard = dockView != null ? dockView.getFirstCard() : null;
                if (firstCard != null) firstCard.requestFocus();
                return true;
            }

            if (menu) {
                if (ambientOverlay.getVisibility() == View.VISIBLE) {
                    exitAmbient();
                    return true;
                }
                if (activePanel instanceof HogwartsRunnerView) {
                    return runnerGameView.onKeyDown(keyCode, event);
                }
                if (settingsPanel != null && activePanel == settingsPanel) {
                    closeActivePanel();
                } else {
                    openSettings();
                }
                return true;
            }
        }

        if (event.getAction() != KeyEvent.ACTION_DOWN || !activityResumed || activePanel != null
                || ambientOverlay.getVisibility() == View.VISIBLE) {
            return super.dispatchKeyEvent(event);
        }
        final int direction;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_LEFT: direction = View.FOCUS_LEFT; break;
            case KeyEvent.KEYCODE_DPAD_RIGHT: direction = View.FOCUS_RIGHT; break;
            case KeyEvent.KEYCODE_DPAD_UP: direction = View.FOCUS_UP; break;
            case KeyEvent.KEYCODE_DPAD_DOWN: direction = View.FOCUS_DOWN; break;
            default: return super.dispatchKeyEvent(event);
        }

        View before = rootLayout.findFocus();
        boolean handled = super.dispatchKeyEvent(event);
        View after = rootLayout.findFocus();
        if (!handled && before != null && after == before) {
            View next = before.focusSearch(direction);
            if (next != before && isInside(next, dockView) && next.requestFocus(direction)) {
                after = next;
                handled = true;
            }
        }
        if (after != before && isInside(after, dockView)) {
            focusFirstAppOnHomeEntry = false;
            audioController.playFocusSound();
        }
        return handled;
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        boolean redirected = HomeRedirectService.ACTION_REDIRECTED_HOME.equals(intent.getAction());
        if (redirected) homeScreenSetup.onRedirectedHome();
        if (redirected
                || (Intent.ACTION_MAIN.equals(intent.getAction()) && intent.hasCategory(Intent.CATEGORY_HOME))) {
            updateController.cancel();
            focusFirstAppOnHomeEntry = true;
            audioController.cancelPendingLaunch();
            audioController.stopTechniquePreview();
            toastOverlay.hide();
            if (ambientOverlay.getVisibility() == View.VISIBLE) exitAmbient();
            closeActivePanel();
            restoreHomeFocus();
            updateController.onHomeAvailable();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (!hasFocus) TVKeyHelper.cancelPendingPress(getWindow().getDecorView().findFocus());
        if (hasFocus && homeScreenSetup != null) {
            homeScreenSetup.onWindowFocus();
            updateHomeSettingsStatus();
        }
        if (hasFocus && activityResumed && activePanel == null && !updateController.isShowing()
                && (ambientOverlay == null || ambientOverlay.getVisibility() != View.VISIBLE)) {
            restoreHomeFocus();
            homeScreenSetup.showFirstRunPrompt();
            updateController.onHomeAvailable();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        homeScreenSetup.saveState(outState);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (homeScreenSetup != null) homeScreenSetup.onActivityResult(requestCode);
    }

    @Override
    protected void onResume() {
        super.onResume();
        activityResumed = true;
        updateResourceDisplay();
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                        | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        );
        appManager.reloadAppsAsync(() -> {
            if (!activityResumed || isDestroyed()) return;
            appInventoryReady = true;
            dockView.render();
            wireSpatialNavigation();
            if (activePanel == null && ambientOverlay.getVisibility() != View.VISIBLE) {
                restoreHomeFocus();
            } else if (activePanel == libraryPanel && libraryPanel != null) {
                libraryPanel.renderGrid();
            }
        });
        dockView.render();
        if (activePanel == null && ambientOverlay.getVisibility() != View.VISIBLE) {
            restoreHomeFocus();
        }
        if (ambientOverlay != null) ambientOverlay.resume();
        backgroundView.resume();
        backgroundView.setDecorPaused(activePanel != null || ambientOverlay.getVisibility() == View.VISIBLE);
        backgroundView.setMotionEnabled(prefs.isMotionEnabled());
        if (spellFocusView != null) {
            spellFocusView.setMotionEnabled(prefs.isMotionEnabled());
            spellFocusView.resume();
        }
        if (libraryPanel != null) libraryPanel.resume();
        if (activePanel instanceof HogwartsRunnerView) {
            ((HogwartsRunnerView) activePanel).onResumeLifecycle();
        } else if (activePanel == scenesPanel && scenesPanel != null) {
            scenesPanel.renderScenes();
        } else if (activePanel == spellsPanel && spellsPanel != null) {
            spellsPanel.renderTechniques();
        }
        audioController.resumeMusic();
        homeScreenSetup.onResume();
        updateHomeSettingsStatus();
        updateController.onResume();
        updateController.onHomeAvailable();
        mainHandler.removeCallbacks(updateCheckRunnable);
        mainHandler.postDelayed(updateCheckRunnable, 3000);
        setupTimers();
        resetIdleTimer();
    }

    @Override
    protected void onPause() {
        activityResumed = false;
        updateResourceDisplay();
        TVKeyHelper.cancelPendingPress(getWindow().getDecorView().findFocus());
        closeContextMenu(false);
        mainHandler.removeCallbacks(updateCheckRunnable);
        updateController.cancel();
        audioController.cancelPendingLaunch();
        toastOverlay.hide();
        audioController.pauseMusic();
        backgroundView.pause();
        if (spellFocusView != null) spellFocusView.pause();
        if (libraryPanel != null) libraryPanel.pause();
        if (runnerGameView != null) runnerGameView.onPauseLifecycle();
        if (ambientOverlay != null) ambientOverlay.pause();
        if (rotationRunnable != null) mainHandler.removeCallbacks(rotationRunnable);
        if (idleRunnable != null) mainHandler.removeCallbacks(idleRunnable);
        mainHandler.removeCallbacks(clockRunnable);
        super.onPause();
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_RUNNING_LOW) {
            if (spellsPanel != null) spellsPanel.clearCache();
            if (scenesPanel != null) scenesPanel.clearCache();
            if (spellRenderer != null) spellRenderer.clearCache();
            if (activityResumed) {
                if (activePanel == scenesPanel && scenesPanel != null) scenesPanel.renderScenes();
                if (activePanel == spellsPanel && spellsPanel != null) spellsPanel.renderTechniques();
                if (libraryPanel != null) libraryPanel.resume();
                if (spellFocusView != null) spellFocusView.invalidate();
            }
        }
    }

    @Override
    protected void onDestroy() {
        closeContextMenu(false);
        resources.close();
        mainHandler.removeCallbacksAndMessages(null);
        if (focusChangeListener != null && rootLayout != null && rootLayout.getViewTreeObserver().isAlive()) {
            rootLayout.getViewTreeObserver().removeOnGlobalFocusChangeListener(focusChangeListener);
            rootLayout.getViewTreeObserver().removeOnGlobalLayoutListener(homeEntryLayoutListener);
        }
        if (runnerGameView != null) runnerGameView.release();
        if (spellsPanel != null) spellsPanel.release();
        if (scenesPanel != null) scenesPanel.release();
        if (libraryPanel != null) libraryPanel.close();
        if (dockView != null) dockView.release();
        if (backgroundView != null) backgroundView.release();
        if (ambientOverlay != null) ambientOverlay.pause();
        if (spellRenderer != null) spellRenderer.release();
        appManager.release();
        if (homeScreenSetup != null) homeScreenSetup.close();
        if (updateController != null) updateController.close();
        audioController.release();
        super.onDestroy();
    }

    private int dp(int value) {
        return HogwartsTheme.dp(this, value);
    }
}
