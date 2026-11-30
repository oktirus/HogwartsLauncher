package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.*;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;

import ua.hogwarts.tv.launcher.R;
import ua.hogwarts.tv.launcher.game.RunnerCue;
import ua.hogwarts.tv.launcher.game.RunnerPhysics;
import ua.hogwarts.tv.launcher.prefs.PreferencesManager;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Full-width Hogwarts Runner mini-game ("Політ над замком") with 3 heroes
 * (Гаррі на мітлі, Гедвіґа, Золотий снич), high-DPI adaptive header, D-pad + touch controls,
 * reusable Path/Paint hot-path objects, and clean bitmap lifecycle.
 */
public class HogwartsRunnerView extends View {
    private final PreferencesManager prefs;
    private final RunnerPhysics runner;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint framePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path stageClipPath = new Path();
    private final Path turretPath = new Path();

    private final Map<String, Bitmap> bitmaps = new HashMap<>();
    private final java.util.Set<String> pendingBitmaps = new java.util.HashSet<>();
    private final java.util.concurrent.ThreadPoolExecutor bitmapExecutor = new java.util.concurrent.ThreadPoolExecutor(
            1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS, new java.util.concurrent.LinkedBlockingQueue<>());
    private final Handler bitmapHandler = new Handler(Looper.getMainLooper());
    private volatile long bitmapGeneration;
    private volatile boolean disposed;

    private final RectF stageRect = new RectF();
    private final RectF harryTab = new RectF();
    private final RectF hedwigTab = new RectF();
    private final RectF snitchTab = new RectF();
    private final RectF pauseButton = new RectF();
    private final RectF closeButton = new RectF();
    private final RectF slideButton = new RectF();
    private final RectF jumpButton = new RectF();
    private final RectF world = new RectF(0, 0, (float) RunnerPhysics.W, (float) RunnerPhysics.H);
    private final Rect spriteSrc = new Rect();
    private final RectF spriteDst = new RectF();
    private final LinearGradient skyGrad = new LinearGradient(0, 0, 0, (float) RunnerPhysics.GROUND,
            Color.parseColor("#091521"), Color.parseColor("#182c3d"), Shader.TileMode.CLAMP);
    private final LinearGradient groundGrad = new LinearGradient(0, (float) RunnerPhysics.GROUND,
            0, (float) RunnerPhysics.H, Color.parseColor("#1b2a36"), Color.parseColor("#09111a"), Shader.TileMode.CLAMP);

    private float scoreLeft;
    private float bestLeft;
    private float scoreTop;

    private Runnable onExitListener;
    private Consumer<RunnerCue> onSoundListener;
    private Runnable onStopSounds;

    private long lastTime = 0;
    private boolean isPausedByLifecycle = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if ("running".equals(runner.status) && !isPausedByLifecycle && isAttachedToWindow()
                    && getWindowVisibility() == VISIBLE && isShown()) {
                long now = SystemClock.uptimeMillis();
                double dt = lastTime > 0 ? (now - lastTime) / 1000.0 : 0.016;
                if (dt > 0.05) dt = 0.05;
                lastTime = now;

                boolean airborne = runner.y > 0.0;
                int clearedBefore = runner.cleared;
                runner.step(dt);
                if ("over".equals(runner.status)) {
                    saveBestScore();
                    stopSounds();
                    playSound(RunnerCue.HIT);
                } else {
                    if (airborne && runner.y == 0.0) playSound(RunnerCue.LAND);
                    if (runner.cleared > clearedBefore) playSound(RunnerCue.CLEAR);
                }
                invalidate();
                if ("running".equals(runner.status)) postDelayed(this, 16);
            }
        }
    };

    public HogwartsRunnerView(Context context, PreferencesManager prefs) {
        super(context);
        this.prefs = prefs;
        this.runner = new RunnerPhysics(prefs.getRunnerHero());
        setFocusable(true);
        setFocusableInTouchMode(true);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        framePaint.setStyle(Paint.Style.STROKE);
        framePaint.setStrokeWidth(HogwartsTheme.dp(context, 1.5f));
        framePaint.setColor(Color.parseColor("#77e6b84c"));
        loadBitmaps();
    }

    public void setOnExitListener(Runnable listener) { this.onExitListener = listener; }

    public void setSoundCallbacks(Consumer<RunnerCue> play, Runnable stop) {
        this.onSoundListener = play;
        this.onStopSounds = stop;
    }

    private void playSound(RunnerCue cue) {
        if (!disposed && !isPausedByLifecycle && isAttachedToWindow() && onSoundListener != null) {
            onSoundListener.accept(cue);
        }
    }

    private void stopSounds() {
        if (onStopSounds != null) onStopSounds.run();
    }

    private void loadBitmaps() {
        loadBitmapAsync("bg", "game/hogwarts-skyline.webp");
        loadBitmapAsync("obs-cauldron", "game/obstacle-cauldron.webp");
        loadBitmapAsync("obs-tower", "game/obstacle-tower.webp");
        loadBitmapAsync("obs-bludger", "game/obstacle-bludger.webp");
        loadBitmapAsync("snitch-idle", "effects/effect-golden_snitch-idle.webp");
        loadBitmapAsync("snitch-jump", "effects/effect-golden_snitch-jump.webp");
        loadHeroBitmaps(runner.hero);
    }

    private void loadHeroBitmaps(String hero) {
        if ("snitch".equals(hero)) return;
        loadBitmapAsync(hero + "-motion", "game/game-" + hero + "-motion.webp");
        loadBitmapAsync(hero + "-slide", "game/game-" + hero + "-slide.webp");
    }

    private void loadBitmapAsync(final String key, final String assetPath) {
        if (disposed || bitmaps.containsKey(key) || bitmapExecutor.isShutdown()) return;
        synchronized (pendingBitmaps) {
            if (!pendingBitmaps.add(key)) return;
        }
        final long gen = bitmapGeneration;
        try {
            bitmapExecutor.execute(() -> {
                Bitmap bmp = null;
                try (InputStream is = getContext().getAssets().open(assetPath)) {
                    bmp = BitmapFactory.decodeStream(is);
                } catch (Exception ignored) {}

                final Bitmap finalBmp = bmp;
                bitmapHandler.post(() -> {
                    synchronized (pendingBitmaps) { pendingBitmaps.remove(key); }
                    boolean staleHero = (key.endsWith("-motion") || key.endsWith("-slide"))
                            && !key.startsWith(runner.hero + "-");
                    if (disposed || gen != bitmapGeneration || staleHero || finalBmp == null) {
                        if (finalBmp != null) finalBmp.recycle();
                        return;
                    }
                    bitmaps.put(key, finalBmp);
                    invalidate();
                });
            });
        } catch (java.util.concurrent.RejectedExecutionException ignored) {
            synchronized (pendingBitmaps) { pendingBitmaps.remove(key); }
        }
    }

    public void startGame() {
        if ("running".equals(runner.status)) return;
        runner.start();
        lastTime = SystemClock.uptimeMillis();
        removeCallbacks(tickRunnable);
        post(tickRunnable);
        playSound(RunnerCue.START);
        invalidate();
    }

    public void pauseGame() {
        if ("running".equals(runner.status)) {
            runner.status = "paused";
            removeCallbacks(tickRunnable);
            invalidate();
        }
        stopSounds();
    }

    public void resumeGame() {
        if (!"paused".equals(runner.status)) return;
        runner.status = "running";
        lastTime = SystemClock.uptimeMillis();
        removeCallbacks(tickRunnable);
        post(tickRunnable);
        invalidate();
    }

    public void togglePause() {
        if ("running".equals(runner.status)) pauseGame();
        else if ("paused".equals(runner.status)) resumeGame();
        else startGame();
    }

    public void jump() {
        if ("ready".equals(runner.status) || "over".equals(runner.status)) {
            startGame();
            return;
        }
        if ("paused".equals(runner.status)) {
            resumeGame();
            return;
        }
        if (runner.jump()) playSound(RunnerCue.JUMP);
        invalidate();
    }

    public void crouch() {
        if ("running".equals(runner.status)) {
            runner.crouch();
            playSound(RunnerCue.SLIDE);
            invalidate();
        }
    }

    public void selectHero(String hero) {
        if (hero == null || hero.equals(runner.hero)) return;
        saveBestScore();
        runner.setHero(hero);
        prefs.setRunnerHero(runner.hero);
        runner.reset();
        removeCallbacks(tickRunnable);
        evictOtherHeroBitmaps(runner.hero);
        loadHeroBitmaps(runner.hero);
        invalidate();
    }

    private void evictOtherHeroBitmaps(String keepHero) {
        String keepMotion = keepHero + "-motion";
        String keepSlide = keepHero + "-slide";
        java.util.Iterator<Map.Entry<String, Bitmap>> it = bitmaps.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bitmap> entry = it.next();
            String key = entry.getKey();
            if ((key.endsWith("-motion") || key.endsWith("-slide"))
                    && !key.equals(keepMotion) && !key.equals(keepSlide)) {
                Bitmap bmp = entry.getValue();
                if (bmp != null && !bmp.isRecycled()) bmp.recycle();
                it.remove();
            }
        }
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.runner_jump, "Стрибок"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.runner_slide, "Присісти"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.runner_pause, "Пауза"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.runner_hero, "Змінити героя"));
        info.addAction(new AccessibilityNodeInfo.AccessibilityAction(R.id.runner_exit, "Вихід"));
    }

    @Override
    public boolean performAccessibilityAction(int action, Bundle arguments) {
        if (action == R.id.runner_jump) { jump(); return true; }
        if (action == R.id.runner_slide) { crouch(); return true; }
        if (action == R.id.runner_pause) { togglePause(); return true; }
        if (action == R.id.runner_hero) { cycleHero(1); return true; }
        if (action == R.id.runner_exit) {
            if (onExitListener != null) onExitListener.run();
            return true;
        }
        return super.performAccessibilityAction(action, arguments);
    }

    public void cycleHero(int delta) {
        String[] ids = RunnerPhysics.HERO_IDS;
        int idx = 0;
        for (int i = 0; i < ids.length; i++) {
            if (ids[i].equals(runner.hero)) { idx = i; break; }
        }
        int next = (idx + delta + ids.length) % ids.length;
        selectHero(ids[next]);
    }

    public RunnerPhysics getRunner() { return runner; }

    private void saveBestScore() {
        prefs.setRunnerBest(runner.hero, runner.getScore());
    }

    public void onPauseLifecycle() {
        isPausedByLifecycle = true;
        pauseGame();
    }

    public void onResumeLifecycle() {
        isPausedByLifecycle = false;
        requestFocus();
        invalidate();
    }

    public void release() {
        disposed = true;
        bitmapGeneration++;
        saveBestScore();
        removeCallbacks(tickRunnable);
        stopSounds();
        bitmapHandler.removeCallbacksAndMessages(null);
        bitmapExecutor.shutdownNow();
        synchronized (pendingBitmaps) { pendingBitmaps.clear(); }
        for (Bitmap bmp : bitmaps.values()) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
        bitmaps.clear();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP || keyCode == KeyEvent.KEYCODE_SPACE
                || keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) {
            jump();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            crouch();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
            cycleHero(-1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
            cycleHero(1);
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_P) {
            togglePause();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_BACK || keyCode == KeyEvent.KEYCODE_ESCAPE) {
            if (onExitListener != null) onExitListener.run();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_DOWN) return super.onTouchEvent(event);
        float x = event.getX();
        float y = event.getY();
        if (getWidth() <= 0 || getHeight() <= 0 || Float.isNaN(x) || Float.isNaN(y)) return false;

        if (closeButton.contains(x, y)) {
            if (onExitListener != null) onExitListener.run();
            return true;
        }
        if (pauseButton.contains(x, y)) { togglePause(); return true; }
        if (harryTab.contains(x, y)) { selectHero("harry"); return true; }
        if (hedwigTab.contains(x, y)) { selectHero("hedwig"); return true; }
        if (snitchTab.contains(x, y)) { selectHero("snitch"); return true; }
        if (slideButton.contains(x, y)) { crouch(); return true; }
        if (jumpButton.contains(x, y) || stageRect.contains(x, y)) { jump(); return true; }
        return super.onTouchEvent(event);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) layoutHud(w, h);
    }

    private void layoutHud(int w, int h) {
        boolean compact = w < HogwartsTheme.dp(getContext(), 720);
        float padX = HogwartsTheme.dp(getContext(), compact ? 14 : 28);
        float padTop = HogwartsTheme.dp(getContext(), compact ? 10 : 20);
        float btnH = HogwartsTheme.dp(getContext(), compact ? 26 : 34);
        float gap = HogwartsTheme.dp(getContext(), compact ? 5 : 8);

        float closeW = HogwartsTheme.dp(getContext(), compact ? 56 : 92);
        float pauseW = HogwartsTheme.dp(getContext(), compact ? 62 : 96);
        float headerTop = padTop + HogwartsTheme.dp(getContext(), compact ? 2 : 8);

        closeButton.set(w - padX - closeW, headerTop, w - padX, headerTop + btnH);
        pauseButton.set(closeButton.left - gap - pauseW, headerTop, closeButton.left - gap, headerTop + btnH);

        float tabW = compact
                ? Math.max(HogwartsTheme.dp(getContext(), 48), (pauseButton.left - padX - gap * 4) / 3f)
                : Math.min(HogwartsTheme.dp(getContext(), 112), Math.max(HogwartsTheme.dp(getContext(), 78), w * 0.105f));
        float tabsY = compact ? headerTop + btnH + gap : headerTop;
        float tabsRight = compact ? w - padX : pauseButton.left - gap * 2;
        if (compact) {
            tabW = Math.min(HogwartsTheme.dp(getContext(), 96), (w - padX * 2 - gap * 2) / 3f);
            harryTab.set(padX, tabsY, padX + tabW, tabsY + btnH);
            hedwigTab.set(harryTab.right + gap, tabsY, harryTab.right + gap + tabW, tabsY + btnH);
            snitchTab.set(hedwigTab.right + gap, tabsY, hedwigTab.right + gap + tabW, tabsY + btnH);
        } else {
            snitchTab.set(tabsRight - tabW, tabsY, tabsRight, tabsY + btnH);
            hedwigTab.set(snitchTab.left - gap - tabW, tabsY, snitchTab.left - gap, tabsY + btnH);
            harryTab.set(hedwigTab.left - gap - tabW, tabsY, hedwigTab.left - gap, tabsY + btnH);
        }

        scoreLeft = padX;
        bestLeft = padX + HogwartsTheme.dp(getContext(), compact ? 105 : 155);
        scoreTop = padTop + HogwartsTheme.dp(getContext(), compact ? 24 : 34);

        float headerBottom = Math.max(Math.max(pauseButton.bottom, snitchTab.bottom), scoreTop + HogwartsTheme.dp(getContext(), 22));
        float ctrlH = HogwartsTheme.dp(getContext(), compact ? 28 : 36);
        float ctrlW = HogwartsTheme.dp(getContext(), compact ? 98 : 126);
        float bottomPad = HogwartsTheme.dp(getContext(), compact ? 10 : 16);
        float ctrlY = h - bottomPad - ctrlH;
        float stageTop = headerBottom + HogwartsTheme.dp(getContext(), compact ? 8 : 12);
        float stageBottom = Math.max(stageTop + HogwartsTheme.dp(getContext(), 60), ctrlY - HogwartsTheme.dp(getContext(), 10));

        stageRect.set(padX, stageTop, w - padX, stageBottom);
        jumpButton.set(w - padX - ctrlW, ctrlY, w - padX, ctrlY + ctrlH);
        slideButton.set(jumpButton.left - gap - ctrlW, ctrlY, jumpButton.left - gap, ctrlY + ctrlH);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        if (stageRect.isEmpty()) layoutHud(w, h);
        canvas.drawColor(Color.parseColor("#ff071018"));

        renderHeader(canvas);
        renderStage(canvas);
        renderControls(canvas);
    }

    private void renderHeader(Canvas canvas) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setTypeface(HogwartsTheme.getDisplayBold(getContext()));
        paint.setColor(HogwartsTheme.COLOR_PAPER);
        paint.setTextSize(HogwartsTheme.dp(getContext(), 22));
        canvas.drawText("Політ над замком", scoreLeft, HogwartsTheme.dp(getContext(), 30), paint);

        paint.setTypeface(HogwartsTheme.getUi(getContext()));
        paint.setColor(HogwartsTheme.COLOR_MUTED_LIGHT);
        paint.setTextSize(HogwartsTheme.dp(getContext(), 12));
        canvas.drawText("Відстань: " + runner.getScore(), scoreLeft, scoreTop + HogwartsTheme.dp(getContext(), 22), paint);
        int best = Math.max(runner.getScore(), prefs.getRunnerBest(runner.hero));
        paint.setColor(HogwartsTheme.COLOR_GOLD);
        canvas.drawText("Рекорд: " + best, bestLeft, scoreTop + HogwartsTheme.dp(getContext(), 22), paint);

        drawPillButton(canvas, harryTab, "Гаррі", "harry".equals(runner.hero));
        drawPillButton(canvas, hedwigTab, "Гедвіґа", "hedwig".equals(runner.hero));
        drawPillButton(canvas, snitchTab, "Снич", "snitch".equals(runner.hero));
        drawPillButton(canvas, pauseButton, "running".equals(runner.status) ? "Пауза" : "Старт", false);
        drawPillButton(canvas, closeButton, "Вихід", false);
    }

    private void drawPillButton(Canvas canvas, RectF rect, String label, boolean active) {
        float r = HogwartsTheme.dp(getContext(), 6);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? HogwartsTheme.COLOR_BUTTON_FOCUS : HogwartsTheme.COLOR_BUTTON_BG);
        canvas.drawRoundRect(rect, r, r, paint);

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(HogwartsTheme.dp(getContext(), active ? 1.8f : 1.0f));
        paint.setColor(active ? HogwartsTheme.COLOR_ACCENT : Color.parseColor("#55e6b84c"));
        canvas.drawRoundRect(rect, r, r, paint);

        paint.setStyle(Paint.Style.FILL);
        paint.setColor(active ? HogwartsTheme.COLOR_GOLD : HogwartsTheme.COLOR_PAPER);
        paint.setTypeface(HogwartsTheme.getUiBold(getContext()));
        paint.setTextSize(HogwartsTheme.dp(getContext(), 12));
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(label, rect.centerX(), rect.centerY() + HogwartsTheme.dp(getContext(), 4.5f), paint);
        paint.setTextAlign(Paint.Align.LEFT);
    }

    private void renderStage(Canvas canvas) {
        float radius = HogwartsTheme.dp(getContext(), 10);
        stageClipPath.reset();
        stageClipPath.addRoundRect(stageRect, radius, radius, Path.Direction.CW);

        canvas.save();
        canvas.clipPath(stageClipPath);

        float scaleX = stageRect.width() / (float) RunnerPhysics.W;
        float scaleY = stageRect.height() / (float) RunnerPhysics.H;
        canvas.translate(stageRect.left, stageRect.top);
        canvas.scale(scaleX, scaleY);

        // 1. Seamless 35mm Hogwarts panorama background (or graceful gradient fallback)
        paint.reset();
        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
        Bitmap bgBmp = bitmaps.get("bg");
        if (bgBmp != null && !bgBmp.isRecycled()) {
            float tileW = (float) RunnerPhysics.W;
            float scroll = (float) ((runner.distance * 0.35) % tileW);
            if (scroll < 0f) scroll += tileW;
            spriteDst.set(-scroll, 0f, tileW - scroll, (float) RunnerPhysics.H);
            canvas.drawBitmap(bgBmp, null, spriteDst, paint);
            spriteDst.set(tileW - scroll, 0f, tileW * 2f - scroll, (float) RunnerPhysics.H);
            canvas.drawBitmap(bgBmp, null, spriteDst, paint);
            paint.setColor(Color.parseColor("#66e6b655"));
            canvas.drawRect(0, (float) RunnerPhysics.GROUND, (float) RunnerPhysics.W, (float) RunnerPhysics.GROUND + 2.5f, paint);
        } else {
            paint.setShader(skyGrad);
            canvas.drawRect(world, paint);
            paint.setShader(null);

            paint.setColor(Color.parseColor("#dce9f5"));
            canvas.drawCircle(1040f, 105f, 34f, paint);
            paint.setColor(Color.parseColor("#0f1e2c"));
            canvas.drawCircle(1054f, 97f, 30f, paint);

            float bgScroll = (float) ((runner.distance * 0.25) % 640.0);
            paint.setColor(Color.parseColor("#0c1824"));
            for (int i = -1; i < 4; i++) {
                float bx = i * 640f - bgScroll;
                turretPath.reset();
                turretPath.moveTo(bx, (float) RunnerPhysics.GROUND);
                turretPath.lineTo(bx + 70, 290f);
                turretPath.lineTo(bx + 115, 225f);
                turretPath.lineTo(bx + 160, 290f);
                turretPath.lineTo(bx + 280, 320f);
                turretPath.lineTo(bx + 320, 250f);
                turretPath.lineTo(bx + 360, 320f);
                turretPath.lineTo(bx + 540, 350f);
                turretPath.lineTo(bx + 640, (float) RunnerPhysics.GROUND);
                turretPath.close();
                canvas.drawPath(turretPath, paint);
            }

            paint.setShader(groundGrad);
            canvas.drawRect(0, (float) RunnerPhysics.GROUND, (float) RunnerPhysics.W, (float) RunnerPhysics.H, paint);
            paint.setShader(null);
            paint.setColor(Color.parseColor("#66e6b84c"));
            canvas.drawRect(0, (float) RunnerPhysics.GROUND, (float) RunnerPhysics.W, (float) RunnerPhysics.GROUND + 3f, paint);
        }

        // 2. Obstacles (photorealistic film prop sprites with procedural fallback)
        for (RunnerPhysics.Obstacle o : runner.obstacles) {
            Bitmap obsBmp = bitmaps.get("obs-" + o.kind);
            if (obsBmp != null && !obsBmp.isRecycled()) {
                paint.reset();
                paint.setAntiAlias(true);
                paint.setFilterBitmap(true);
                float pad = "bludger".equals(o.kind) ? 8f : 10f;
                spriteDst.set((float) o.x - pad, (float) o.y - pad,
                        (float) (o.x + o.w + pad), (float) (o.y + o.h + ("bludger".equals(o.kind) ? pad : 4f)));
                if ("bludger".equals(o.kind)) {
                    canvas.save();
                    float spin = (float) ((runner.elapsed * 320.0) % 360.0);
                    canvas.rotate(-spin, spriteDst.centerX(), spriteDst.centerY());
                    canvas.drawBitmap(obsBmp, null, spriteDst, paint);
                    canvas.restore();
                } else {
                    canvas.drawBitmap(obsBmp, null, spriteDst, paint);
                }
            } else if ("bludger".equals(o.kind)) {
                paint.setColor(Color.parseColor("#3a2730"));
                canvas.drawCircle((float) (o.x + o.w / 2), (float) (o.y + o.h / 2), (float) (o.w * 0.48), paint);
                paint.setColor(Color.parseColor("#b83b3b"));
                canvas.drawCircle((float) (o.x + o.w * 0.38), (float) (o.y + o.h * 0.38), 6f, paint);
            } else if ("cauldron".equals(o.kind)) {
                paint.setColor(Color.parseColor("#241f2a"));
                canvas.drawRoundRect((float) o.x, (float) o.y + 8f, (float) (o.x + o.w), (float) (o.y + o.h), 12f, 12f, paint);
                paint.setColor(Color.parseColor("#58a878"));
                canvas.drawOval((float) o.x + 8f, (float) o.y, (float) (o.x + o.w - 8f), (float) o.y + 14f, paint);
            } else {
                paint.setColor(Color.parseColor("#3b2c3d"));
                canvas.drawRect((float) o.x + 4f, (float) o.y + 16f, (float) (o.x + o.w - 4f), (float) (o.y + o.h), paint);
                turretPath.reset();
                turretPath.moveTo((float) o.x, (float) o.y + 18f);
                turretPath.lineTo((float) (o.x + o.w / 2), (float) o.y);
                turretPath.lineTo((float) (o.x + o.w), (float) o.y + 18f);
                turretPath.close();
                paint.setColor(Color.parseColor("#e6b84c"));
                canvas.drawPath(turretPath, paint);
            }
        }

        // 3. Hero rendering (grounded contact shadow + animated multi-frame sprite atlas)
        RunnerPhysics.Rect box = runner.box();
        RunnerPhysics.Pose pose = RunnerPhysics.poseFor(runner);
        float hy = (float) (box.y + pose.hop);

        paint.reset();
        paint.setAntiAlias(true);
        float shadowScale = Math.max(0.35f, 1f - (float) (runner.y / 260.0));
        paint.setColor(Color.argb((int) (90 * shadowScale), 4, 8, 14));
        spriteDst.set((float) (box.x + box.w * 0.5 - 38f * shadowScale), (float) RunnerPhysics.GROUND - 6f,
                (float) (box.x + box.w * 0.5 + 38f * shadowScale), (float) RunnerPhysics.GROUND + 6f);
        canvas.drawOval(spriteDst, paint);

        if ("snitch".equals(runner.hero)) {
            boolean fast = "running".equals(runner.status) && (runner.y > 1.0 || runner.duck > 0.0 || (pose.frame % 2 == 1));
            Bitmap snitchBmp = bitmaps.get(fast ? "snitch-jump" : "snitch-idle");
            if (snitchBmp == null || snitchBmp.isRecycled()) snitchBmp = bitmaps.get("snitch-idle");
            if (snitchBmp != null && !snitchBmp.isRecycled()) {
                paint.reset();
                paint.setFilterBitmap(true);
                float pad = runner.duck > 0.0 ? 8f : 18f;
                spriteDst.set((float) box.x - pad, hy - pad, (float) (box.x + box.w + pad), (float) (hy + box.h + 8f));
                canvas.drawBitmap(snitchBmp, null, spriteDst, paint);
            } else {
                drawHeroFallback(canvas, box, hy);
            }
        } else {
            boolean isSlide = "slide".equals(pose.mode);
            Bitmap sheet = bitmaps.get(runner.hero + (isSlide ? "-slide" : "-motion"));
            if (sheet != null && !sheet.isRecycled()) {
                int cols = isSlide ? 2 : 5;
                int idx = isSlide ? (pose.frame >= 2 ? 1 : 0) : Math.min(cols - 1, Math.max(0, pose.frame == 5 ? 0 : pose.frame));
                int fw = sheet.getWidth() / cols;
                int fh = sheet.getHeight();
                spriteSrc.set(idx * fw, 0, (idx + 1) * fw, fh);
                float drawW = isSlide ? 126f : 122f;
                float drawH = isSlide ? 68f : 112f;
                float cx = (float) (box.x + box.w * 0.5);
                float bottomY = (float) (hy + box.h + 6f);
                spriteDst.set(cx - drawW * 0.5f, bottomY - drawH, cx + drawW * 0.5f, bottomY);
                paint.reset();
                paint.setFilterBitmap(true);
                canvas.drawBitmap(sheet, spriteSrc, spriteDst, paint);
            } else {
                drawHeroFallback(canvas, box, hy);
            }
        }

        // State banner
        if (!"running".equals(runner.status)) {
            paint.setColor(Color.parseColor("#99081018"));
            canvas.drawRect(world, paint);
            paint.setColor(HogwartsTheme.COLOR_PAPER);
            paint.setTypeface(HogwartsTheme.getDisplayBold(getContext()));
            paint.setTextSize(54f);
            paint.setTextAlign(Paint.Align.CENTER);
            String title = "over".equals(runner.status) ? "Політ завершено"
                    : "paused".equals(runner.status) ? "Пауза" : runner.getHeroDef().name;
            canvas.drawText(title, (float) RunnerPhysics.W / 2f, 235f, paint);
            paint.setTypeface(HogwartsTheme.getUi(getContext()));
            paint.setColor(HogwartsTheme.COLOR_GOLD);
            paint.setTextSize(22f);
            canvas.drawText("OK / ↑ — стрибок  •  ↓ — пригнутися  •  ←/→ — змінити героя",
                    (float) RunnerPhysics.W / 2f, 290f, paint);
            paint.setTextAlign(Paint.Align.LEFT);
        }

        canvas.restore();
        canvas.drawRoundRect(stageRect, radius, radius, framePaint);
    }

    private void renderControls(Canvas canvas) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setTypeface(HogwartsTheme.getUi(getContext()));
        paint.setColor(HogwartsTheme.COLOR_MUTED);
        paint.setTextSize(HogwartsTheme.dp(getContext(), 11));
        canvas.drawText("↑ / OK — зліт   •   ↓ — нахил   •   ←/→ — герой   •   Back — вихід",
                scoreLeft, jumpButton.centerY() + HogwartsTheme.dp(getContext(), 4), paint);

        drawPillButton(canvas, slideButton, "↓ Нахил", false);
        drawPillButton(canvas, jumpButton, "↑ Зліт", true);
    }

    private void drawHeroFallback(Canvas canvas, RunnerPhysics.Rect box, float hy) {
        paint.setColor("hedwig".equals(runner.hero) ? Color.parseColor("#e6eff7")
                : "snitch".equals(runner.hero) ? HogwartsTheme.COLOR_ACCENT : HogwartsTheme.COLOR_CRIMSON);
        canvas.drawRoundRect((float) box.x, hy, (float) (box.x + box.w), (float) (hy + box.h), 14f, 14f, paint);
        paint.setColor(HogwartsTheme.COLOR_GOLD);
        canvas.drawCircle((float) (box.x + box.w * 0.65), hy + 18f, 6f, paint);
    }
}
