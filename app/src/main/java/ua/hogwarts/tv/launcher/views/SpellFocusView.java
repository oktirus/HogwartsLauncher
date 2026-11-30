package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import ua.hogwarts.tv.launcher.model.CatalogData;
import java.util.ArrayList;
import java.util.List;

/**
 * Hardware-accelerated Spell Focus overlay centered on the focused app icon.
 * Includes layout-safe Snitch hop tracking so provisional initial layout bounds never trigger spurious jumps.
 */
public class SpellFocusView extends View {
    private final SpellRenderer renderer;
    private final SpellRenderer.SnitchState snitchState = new SpellRenderer.SnitchState();

    private String currentTechnique = CatalogData.DEFAULT_TECHNIQUE_ID;
    private View targetView = null;
    private View lastDrawnSnitchTarget = null;
    private float lastSnitchTargetX = -1f;
    private float lastSnitchTargetY = -1f;
    private final int[] targetLocation = new int[2];
    private final int[] overlayLocation = new int[2];

    private boolean isMotionEnabled = true;
    private boolean isActivityPaused = false;
    private boolean isDisposed = false;
    private boolean isListenerRegistered = false;
    private float burstLife = 0f;
    private long lastFrameTime = 0;
    private long animationStartTime = 0;

    private float currentCx = -1f;
    private float currentCy = -1f;
    private float currentR = 0f;
    private float targetCx = -1f;
    private float targetCy = -1f;
    private float targetR = 0f;
    private float currentAlpha = 0f;

    private static class Trail {
        float ax, ay, bx, by;
        float life;
        String technique;
    }
    private final List<Trail> activeTrails = new ArrayList<>();

    private final SpellRenderer.OnBitmapLoadedListener loadListener = name -> {
        if (name == null) return;
        boolean matches = name.equals(currentTechnique)
                || ("golden_snitch".equals(currentTechnique) && name.startsWith("golden_snitch"));
        if (matches) postInvalidate();
    };

    private final Runnable animationRunnable = new Runnable() {
        @Override
        public void run() {
            if (!canRenderFrames() || !needsAnimation()) return;
            invalidate();
            postOnAnimation(this);
        }
    };

    public SpellFocusView(Context context, SpellRenderer renderer) {
        super(context);
        this.renderer = renderer;
    }

    private synchronized void registerBitmapListener() {
        if (!isListenerRegistered && renderer != null) {
            renderer.addOnBitmapLoadedListener(loadListener);
            isListenerRegistered = true;
        }
    }

    private synchronized void unregisterBitmapListener() {
        if (isListenerRegistered && renderer != null) {
            renderer.removeOnBitmapLoadedListener(loadListener);
            isListenerRegistered = false;
        }
    }

    public void pause() {
        isActivityPaused = true;
        removeCallbacks(animationRunnable);
    }

    public void resume() {
        isActivityPaused = false;
        startAnimationLoop();
    }

    public boolean isPaused() {
        return isActivityPaused;
    }

    private void startAnimationLoop() {
        removeCallbacks(animationRunnable);
        if (canRenderFrames() && needsAnimation()) postOnAnimation(animationRunnable);
    }

    private boolean canRenderFrames() {
        return !isDisposed && !isActivityPaused && isAttachedToWindow()
                && getWindowVisibility() == VISIBLE && isShown();
    }

    private boolean hasVisibleTarget() {
        return targetView != null && targetView.isAttachedToWindow() && targetView.isShown();
    }

    private boolean needsAnimation() {
        return isMotionEnabled && (hasVisibleTarget() || currentAlpha > 0.02f || !activeTrails.isEmpty());
    }

    public void setTechnique(String technique) {
        String next = technique != null ? technique : CatalogData.DEFAULT_TECHNIQUE_ID;
        if (!next.equals(currentTechnique)) resetSnitchTracking();
        this.currentTechnique = next;
        setElevation("golden_snitch".equals(this.currentTechnique) ? 20f : 5f);
        if (renderer != null) {
            for (String plate : SpellRenderer.platesFor(this.currentTechnique)) {
                renderer.ensureBitmap(plate);
            }
        }
        startAnimationLoop();
        invalidate();
    }

    public void setMotionEnabled(boolean enabled) {
        this.isMotionEnabled = enabled;
        if (!enabled) {
            activeTrails.clear();
            burstLife = 0f;
            resetSnitchTracking();
        }
        startAnimationLoop();
        invalidate();
    }

    public void triggerBurst() {
        this.burstLife = isMotionEnabled ? 1.0f : 0f;
        startAnimationLoop();
        invalidate();
    }

    public void setTargetView(View view) {
        if (this.targetView == view) return;
        this.targetView = view;
        this.burstLife = isMotionEnabled && view != null ? 1.0f : 0f;

        if (view != null) {
            View emblem = findEmblemView(view);
            if (emblem.getWidth() == 0 || emblem.getHeight() == 0) {
                startAnimationLoop();
                invalidate();
                return;
            }
            emblem.getLocationInWindow(targetLocation);
            getLocationInWindow(overlayLocation);
            float left = targetLocation[0] - overlayLocation[0];
            float top = targetLocation[1] - overlayLocation[1];
            float newTargetX = left + emblem.getWidth() / 2f;
            float newTargetY = top + emblem.getHeight() / 2f;
            float baseR = Math.min(emblem.getWidth(), emblem.getHeight()) * 0.45f;
            float newTargetR = baseR * getTechniqueScale(currentTechnique);

            if (currentCx > 0 && currentCy > 0 && isMotionEnabled) {
                float dist = (float) Math.hypot(newTargetX - currentCx, newTargetY - currentCy);
                if (dist > 10f) {
                    Trail t = new Trail();
                    t.ax = currentCx;
                    t.ay = currentCy;
                    t.bx = newTargetX;
                    t.by = newTargetY;
                    t.life = 0.45f;
                    t.technique = currentTechnique;
                    activeTrails.add(t);
                    if (activeTrails.size() > 6) activeTrails.remove(0);
                }
            } else {
                currentCx = newTargetX;
                currentCy = newTargetY;
                currentR = newTargetR;
            }

            targetCx = newTargetX;
            targetCy = newTargetY;
            targetR = newTargetR;
        }

        startAnimationLoop();
        invalidate();
    }

    private void resetSnitchTracking() {
        lastDrawnSnitchTarget = null;
        snitchState.isJumping = false;
        snitchState.landTime = 0L;
    }

    private void trackSnitchTarget(long now) {
        View previous = lastDrawnSnitchTarget;
        if (previous != targetView) {
            float dx = Math.abs(targetCx - lastSnitchTargetX);
            float dy = Math.abs(targetCy - lastSnitchTargetY);
            boolean nearby = previous != null && previous.isAttachedToWindow()
                    && previous.getParent() == targetView.getParent()
                    && dx <= 1.5f * Math.max(previous.getWidth(), targetView.getWidth())
                    && dy <= 1.5f * Math.max(previous.getHeight(), targetView.getHeight());
            if (nearby && (dx > 10f || dy > 10f)) {
                renderer.hopSnitchTo(snitchState, targetCx, targetCy, targetR, now);
            } else {
                resetSnitchTracking();
            }
        }
        lastDrawnSnitchTarget = targetView;
        lastSnitchTargetX = targetCx;
        lastSnitchTargetY = targetCy;
    }

    private View findEmblemView(View root) {
        if (root instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) root;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View child = vg.getChildAt(i);
                if (child instanceof ImageView) return child;
            }
        }
        return root;
    }

    public View getTargetView() {
        return targetView;
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        isDisposed = false;
        registerBitmapListener();
        startAnimationLoop();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        removeCallbacks(animationRunnable);
        unregisterBitmapListener();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (visibility == VISIBLE) startAnimationLoop();
        else removeCallbacks(animationRunnable);
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        if (visibility == VISIBLE) startAnimationLoop();
        else removeCallbacks(animationRunnable);
    }

    private float getTechniqueScale(String id) {
        if ("golden_snitch".equals(id)) return 1.06f;
        if ("time_turner".equals(id)) return 1.38f;
        if ("patronus".equals(id)) return 1.36f;
        return 1.32f;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        long uptime = android.os.SystemClock.uptimeMillis();
        if (animationStartTime == 0) animationStartTime = uptime;
        long now = isMotionEnabled ? uptime - animationStartTime : 0;
        float dt = lastFrameTime > 0 ? (uptime - lastFrameTime) / 1000f : 0.016f;
        if (dt > 0.05f) dt = 0.05f;
        lastFrameTime = uptime;

        if (burstLife > 0f) {
            burstLife -= dt * 2f;
            if (burstLife < 0f) burstLife = 0f;
        }

        if (renderer != null && isMotionEnabled) {
            for (int i = activeTrails.size() - 1; i >= 0; i--) {
                Trail tr = activeTrails.get(i);
                tr.life -= dt;
                if (tr.life <= 0f) {
                    activeTrails.remove(i);
                } else {
                    renderer.drawTrail(canvas, tr.technique, tr.ax, tr.ay, tr.bx, tr.by, tr.life, now / 1000.0);
                }
            }
        }

        boolean visibleTarget = hasVisibleTarget();
        boolean snitchActive = "golden_snitch".equals(currentTechnique);
        boolean measuredTarget = false;
        if (visibleTarget) {
            View emblem = findEmblemView(targetView);
            if (emblem.getWidth() > 0 && emblem.getHeight() > 0) {
                emblem.getLocationInWindow(targetLocation);
                getLocationInWindow(overlayLocation);
                float left = targetLocation[0] - overlayLocation[0];
                float top = targetLocation[1] - overlayLocation[1];
                targetCx = left + emblem.getWidth() / 2f;
                targetCy = top + emblem.getHeight() / 2f;
                float baseR = Math.min(emblem.getWidth(), emblem.getHeight()) * 0.45f;
                targetR = baseR * getTechniqueScale(currentTechnique);
                measuredTarget = true;
            }
        }
        if (snitchActive && isMotionEnabled && renderer != null) {
            if (measuredTarget) trackSnitchTarget(now);
            else resetSnitchTracking();
        }

        if (targetCx > 0 && targetCy > 0) {
            if (currentCx < 0 || snitchActive || !isMotionEnabled) {
                currentCx = targetCx;
                currentCy = targetCy;
                currentR = targetR;
            } else {
                currentCx += (targetCx - currentCx) * 0.35f;
                currentCy += (targetCy - currentCy) * 0.35f;
                currentR += (targetR - currentR) * 0.35f;
            }

            float targetAlphaVal = visibleTarget ? 1.0f : 0.0f;
            if (isMotionEnabled) currentAlpha += (targetAlphaVal - currentAlpha) * 0.25f;
            else currentAlpha = targetAlphaVal;

            if (currentAlpha > 0.02f && renderer != null) {
                renderer.drawTechnique(canvas, currentTechnique, currentCx, currentCy, currentR,
                        now, burstLife, !isMotionEnabled, snitchState);
            }
        }
    }
}
