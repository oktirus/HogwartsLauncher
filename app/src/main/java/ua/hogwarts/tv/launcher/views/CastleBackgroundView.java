package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import ua.hogwarts.tv.launcher.model.Scene;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Fullscreen 35mm cinematic Hogwarts film wallpaper renderer with gentle parallax,
 * deep teal-obsidian reading scrims, and thematic atmospheric particles
 * (floating candlelight motes, snowy owl feathers, parchment sparks, Hogsmeade snow, lake mist).
 */
public class CastleBackgroundView extends View {
    private static class Particle {
        float x, y, size, phase, speed;
    }

    private final List<Particle> particles = new ArrayList<>(28);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path featherPath = new Path();
    private final RectF dstRect = new RectF();

    private LinearGradient leftScrim;
    private LinearGradient bottomScrim;
    private int lastW = 0, lastH = 0;
    private static final int COLOR_DEFAULT_BG = Color.parseColor("#081018");

    private Bitmap currentBitmap;
    private Bitmap nextBitmap;
    private long crossfadeStartTime = 0;
    private boolean isCrossfading = false;

    private final java.util.concurrent.ThreadPoolExecutor bgExecutor = new java.util.concurrent.ThreadPoolExecutor(
            1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS, new java.util.concurrent.LinkedBlockingQueue<>());
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private volatile long bgGeneration = 0;
    private volatile boolean disposed;
    private boolean activityPaused;

    private Scene currentScene;
    private boolean isMotionEnabled = true;
    private boolean isDecorPaused = false;
    private long lastFrameTime = 0;
    private long decorFrameTime = 0;

    private final Runnable animationRunnable = new Runnable() {
        @Override
        public void run() {
            if (!canRenderFrames() || !isMotionEnabled || isDecorPaused) return;
            invalidate();
            postOnAnimation(this);
        }
    };

    private final Runnable crossfadeRunnable = new Runnable() {
        @Override
        public void run() {
            if (!canRenderFrames()) return;
            if (isCrossfading) {
                invalidate();
                postOnAnimation(this);
            }
        }
    };

    public CastleBackgroundView(Context context) {
        super(context);
        initParticles();
    }

    private void initParticles() {
        particles.clear();
        for (int i = 0; i < 28; i++) {
            Particle p = new Particle();
            p.x = (float) ((i * 0.137 % 1.0) * 1920);
            p.y = (float) ((i * 0.283 % 1.0) * 1080);
            p.size = 2.6f + (i % 4) * 1.3f;
            p.phase = (float) (i * 1.7);
            p.speed = 11f + (i % 6) * 4.5f;
            particles.add(p);
        }
    }

    public void setScene(Scene scene, boolean animate) {
        if (disposed) return;
        this.currentScene = scene;
        if (scene == null) return;

        final long gen = ++bgGeneration;
        final String assetPath = scene.getImageAsset();
        bgExecutor.getQueue().clear();

        bgExecutor.execute(() -> {
            if (disposed || gen != bgGeneration) return;
            Bitmap decoded = loadSceneBitmap(assetPath);
            if (decoded == null && !"scenes/scene-hogwarts_lake.jpg".equals(assetPath)) {
                decoded = loadSceneBitmap("scenes/scene-hogwarts_lake.jpg");
            }
            if (decoded != null) {
                final Bitmap ready = decoded;
                mainHandler.post(() -> {
                    synchronized (CastleBackgroundView.this) {
                        if (disposed || gen != bgGeneration) {
                            ready.recycle();
                            return;
                        }
                        applyNewSceneBitmap(ready, animate);
                    }
                });
            }
        });
    }

    private void applyNewSceneBitmap(Bitmap newBmp, boolean animate) {
        if (!animate || currentBitmap == null || activityPaused) {
            if (currentBitmap != null && currentBitmap != newBmp) {
                currentBitmap.recycle();
            }
            if (nextBitmap != null && nextBitmap != newBmp) {
                nextBitmap.recycle();
            }
            currentBitmap = newBmp;
            nextBitmap = null;
            isCrossfading = false;
            removeCallbacks(crossfadeRunnable);
            invalidate();
            return;
        }

        if (nextBitmap != null && nextBitmap != newBmp) {
            nextBitmap.recycle();
        }
        nextBitmap = newBmp;
        isCrossfading = true;
        crossfadeStartTime = android.os.SystemClock.uptimeMillis();
        removeCallbacks(crossfadeRunnable);
        postOnAnimation(crossfadeRunnable);
        invalidate();
    }

    private Bitmap loadSceneBitmap(String assetPath) {
        try (InputStream is = getContext().getAssets().open(assetPath)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inPreferredConfig = Bitmap.Config.RGB_565;
            return BitmapFactory.decodeStream(is, null, opts);
        } catch (Exception e) {
            return null;
        }
    }

    public void setMotionEnabled(boolean enabled) {
        this.isMotionEnabled = enabled;
        checkAnimationState();
    }

    public void setDecorPaused(boolean paused) {
        this.isDecorPaused = paused;
        checkAnimationState();
    }

    public void pause() {
        activityPaused = true;
        removeCallbacks(animationRunnable);
        removeCallbacks(crossfadeRunnable);
        finishCrossfade();
    }

    public void resume() {
        activityPaused = false;
        checkAnimationState();
    }

    private boolean canRenderFrames() {
        return !disposed && !activityPaused && isAttachedToWindow()
                && getWindowVisibility() == VISIBLE && isShown();
    }

    private void finishCrossfade() {
        if (nextBitmap != null) {
            if (currentBitmap != null && currentBitmap != nextBitmap) currentBitmap.recycle();
            currentBitmap = nextBitmap;
            nextBitmap = null;
        }
        isCrossfading = false;
    }

    private void checkAnimationState() {
        removeCallbacks(animationRunnable);
        if (canRenderFrames() && isMotionEnabled && !isDecorPaused) {
            lastFrameTime = android.os.SystemClock.uptimeMillis();
            postOnAnimation(animationRunnable);
        } else {
            invalidate();
        }
        removeCallbacks(crossfadeRunnable);
        if (isCrossfading && canRenderFrames()) postOnAnimation(crossfadeRunnable);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!disposed && currentBitmap == null && currentScene != null) setScene(currentScene, false);
        checkAnimationState();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(animationRunnable);
        removeCallbacks(crossfadeRunnable);
        bgGeneration++;
        bgExecutor.getQueue().clear();
        isCrossfading = false;
        if (currentBitmap != null) {
            currentBitmap.recycle();
            currentBitmap = null;
        }
        if (nextBitmap != null) {
            nextBitmap.recycle();
            nextBitmap = null;
        }
    }

    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        checkAnimationState();
    }

    @Override protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        checkAnimationState();
    }

    public void release() {
        disposed = true;
        bgGeneration++;
        pause();
        bgExecutor.shutdownNow();
        if (currentBitmap != null) currentBitmap.recycle();
        currentBitmap = null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        long now = android.os.SystemClock.uptimeMillis();
        if (decorFrameTime == 0 || (isMotionEnabled && !isDecorPaused)) decorFrameTime = now;
        float dt = lastFrameTime > 0 ? (now - lastFrameTime) / 1000f : 0.016f;
        if (dt > 0.05f) dt = 0.05f;
        lastFrameTime = now;

        // 1. Background book illustration with subtle parallax
        if (isCrossfading && nextBitmap != null) {
            float progress = (now - crossfadeStartTime) / 1600f;
            if (progress >= 1.0f) {
                if (currentBitmap != null && currentBitmap != nextBitmap) {
                    currentBitmap.recycle();
                }
                currentBitmap = nextBitmap;
                nextBitmap = null;
                isCrossfading = false;
                removeCallbacks(crossfadeRunnable);
                drawScaledBitmap(canvas, currentBitmap, w, h, 255, decorFrameTime);
            } else {
                drawScaledBitmap(canvas, currentBitmap, w, h, 255, decorFrameTime);
                drawScaledBitmap(canvas, nextBitmap, w, h, (int) (progress * 255), decorFrameTime);
            }
        } else if (currentBitmap != null) {
            drawScaledBitmap(canvas, currentBitmap, w, h, 255, decorFrameTime);
        } else {
            canvas.drawColor(COLOR_DEFAULT_BG);
        }

        // 2. Cinema teal-obsidian reading scrims (preserve moonlit castle detail on right!)
        if (w != lastW || h != lastH || leftScrim == null) {
            lastW = w;
            lastH = h;
            leftScrim = new LinearGradient(
                    0, 0, w, 0,
                    new int[]{Color.parseColor("#be071018"), Color.parseColor("#62071018"), Color.TRANSPARENT},
                    new float[]{0.0f, 0.30f, 0.58f}, Shader.TileMode.CLAMP
            );
            bottomScrim = new LinearGradient(
                    0, h, 0, h * 0.42f,
                    new int[]{Color.parseColor("#e8071018"), Color.parseColor("#92071018"), Color.TRANSPARENT},
                    new float[]{0.0f, 0.36f, 1.0f},
                    Shader.TileMode.CLAMP
            );
        }
        paint.reset();
        paint.setShader(leftScrim);
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(bottomScrim);
        canvas.drawRect(0, h * 0.42f, w, h, paint);
        paint.setShader(null);

        // 3. Atmospheric magical particles
        if (isMotionEnabled && currentScene != null) {
            String pMode = currentScene.getParticles();
            int[] palette = currentScene.getPalette();
            int color1 = palette != null && palette.length > 0 ? palette[0] : Color.parseColor("#f3d895");
            int color2 = palette != null && palette.length > 1 ? palette[1] : color1;

            paint.setStyle(Paint.Style.FILL);
            double t = decorFrameTime / 1000.0;

            for (int i = 0; i < particles.size(); i++) {
                Particle p = particles.get(i);
                if (!isDecorPaused) {
                    if ("candle".equals(pMode)) {
                        p.y -= dt * (8f + p.speed * 0.65f);
                        p.x += (float) Math.sin(t * 0.7 + p.phase) * dt * 10f;
                    } else if ("snow".equals(pMode)) {
                        p.x -= p.speed * dt * 1.1f;
                        p.y += dt * (22f + p.speed * 0.6f);
                    } else if ("owl_feather".equals(pMode)) {
                        p.x -= p.speed * dt * 1.5f;
                        p.y += (float) (Math.sin(t * 1.1 + p.phase) * dt * 14f + dt * 8f);
                    } else {
                        p.x -= p.speed * dt * 0.9f;
                        p.y += (float) Math.sin(t * 0.8 + p.phase) * dt * 10f - dt * 3f;
                    }

                    if (p.x < -20) {
                        p.x = w + 20;
                        p.y = (float) ((p.phase * 0.111 % 1.0) * h);
                    } else if (p.x > w + 20) {
                        p.x = -20;
                    }
                    if (p.y > h + 20) p.y = -20;
                    if (p.y < -20) {
                        p.y = h + 20;
                        p.x = (float) (((p.phase * 0.173) % 1.0) * w);
                    }
                }

                paint.setColor((i % 2 == 0) ? color1 : color2);
                double pulse = 0.28 + Math.sin(t * 1.6 + p.phase) * 0.14;
                paint.setAlpha((int) (Math.max(0.08, Math.min(0.65, pulse)) * 255));

                canvas.save();
                canvas.translate(p.x, p.y);

                if ("owl_feather".equals(pMode)) {
                    float deg = (float) ((Math.sin(t * 1.2 + p.phase) * 38.0) % 360.0);
                    canvas.rotate(deg);
                    featherPath.reset();
                    featherPath.moveTo(-p.size * 1.5f, 0);
                    featherPath.quadTo(0, -p.size * 0.65f, p.size * 1.6f, 0);
                    featherPath.quadTo(0, p.size * 0.65f, -p.size * 1.5f, 0);
                    canvas.drawPath(featherPath, paint);
                } else if ("candle".equals(pMode)) {
                    // Soft double-halo candlelight spark
                    int baseAlpha = paint.getAlpha();
                    paint.setAlpha(baseAlpha / 3);
                    canvas.drawCircle(0, 0, p.size * 1.45f, paint);
                    paint.setAlpha(baseAlpha);
                    canvas.drawCircle(0, 0, p.size * 0.55f, paint);
                } else {
                    canvas.drawCircle(0, 0, "snow".equals(pMode) ? p.size * 0.85f : p.size * 0.55f, paint);
                }
                canvas.restore();
            }
        }
    }

    private void drawScaledBitmap(Canvas canvas, Bitmap bmp, int w, int h, int alpha, long now) {
        if (bmp == null || bmp.isRecycled()) return;
        paint.reset();
        paint.setAlpha(alpha);
        paint.setFilterBitmap(true);

        float scale = Math.max((float) w / bmp.getWidth(), (float) h / bmp.getHeight()) * 1.035f;
        float scaledW = bmp.getWidth() * scale;
        float scaledH = bmp.getHeight() * scale;

        float extra = (scaledW - w) / 2f;
        float parallaxX = isMotionEnabled ? (float) (Math.sin(now / 8000.0) * extra * 0.5f) : 0f;
        float left = (w - scaledW) / 2f + parallaxX;
        float top = (h - scaledH) / 2f;

        dstRect.set(left, top, left + scaledW, top + scaledH);
        canvas.drawBitmap(bmp, null, dstRect, paint);
    }
}
