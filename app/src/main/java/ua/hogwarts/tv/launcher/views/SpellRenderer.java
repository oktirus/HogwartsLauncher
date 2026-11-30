package ua.hogwarts.tv.launcher.views;

import android.content.Context;
import android.graphics.*;
import ua.hogwarts.tv.launcher.theme.HogwartsTheme;

import java.io.InputStream;
import java.util.*;

/**
 * Hardware-accelerated Harry Potter Cinema Focus Spell Renderer.
 * Supports 6 cohesive Hogwarts focus spells:
 *  - golden_snitch: Darting Golden Snitch companion (chroma-keyed idle + flight sprites with shared scale,
 *    natural arc tilt, squash-and-stretch, grounded shadow, and stardust trail)
 *  - patronus: Expecto Patronum silvery-blue protective mist rings & starlight shield
 *  - lumos: Lumos Maxima Prisoner-of-Azkaban blue-white anamorphic wand lens flare & sparks
 *  - phoenix_flame: Fawkes crimson-gold flame wreath & ruby embers
 *  - time_turner: Rotating engraved gold astrolabe rings & sand-glass pulse
 *  - owl_post: Orbiting snowy-owl feathers & golden seal glints
 *
 * Strictly uses relative monotonic double time, modulo angle wrap before float,
 * reusable hot-path Paint/Path objects, Paint alpha reset after shadows,
 * bounded lazy bitmap cache, reusable clearCache() vs terminal release(), and static gallery previews.
 */
public class SpellRenderer {
    private static final double TAU = Math.PI * 2.0;

    public interface OnBitmapLoadedListener {
        void onBitmapLoaded(String name);
    }

    public static class SnitchState {
        public PointF currentPos = new PointF(0, 0);
        public PointF fromPos = new PointF(0, 0);
        public PointF toPos = new PointF(0, 0);
        public long startTime = 0;
        public long duration = 420;
        public int direction = 1;
        public boolean isJumping = false;
        public long landTime = 0;
    }

    private final Context context;
    private final Map<String, Bitmap> bitmaps = new HashMap<>();
    private final Map<String, Long> requestTokens = new HashMap<>();
    private long cacheGeneration = 0;
    private long nextRequestToken = 0;
    private boolean isDisposed = false;

    private final java.util.concurrent.ThreadPoolExecutor decodeExecutor = new java.util.concurrent.ThreadPoolExecutor(
            1, 1, 0L, java.util.concurrent.TimeUnit.MILLISECONDS, new java.util.concurrent.LinkedBlockingQueue<>());
    private final android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final List<OnBitmapLoadedListener> loadListeners = new java.util.concurrent.CopyOnWriteArrayList<>();

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path tempPath = new Path();
    private final RectF dstRect = new RectF();
    private final RectF tempOval = new RectF();
    private final float density;
    private final SnitchState defaultSnitchState = new SnitchState();
    private Bitmap samplePreviewIcon;

    public SpellRenderer(Context context) {
        this.context = context.getApplicationContext();
        float d = context.getResources().getDisplayMetrics().density;
        this.density = d > 0 ? d : 1.0f;
    }

    private float dp(float px) {
        return Math.max(1.0f, px * (density / 1.5f));
    }

    public void addOnBitmapLoadedListener(OnBitmapLoadedListener listener) {
        if (listener != null) loadListeners.add(listener);
    }

    public void removeOnBitmapLoadedListener(OnBitmapLoadedListener listener) {
        loadListeners.remove(listener);
    }

    public static Set<String> platesFor(String spellId) {
        if ("golden_snitch".equals(spellId)) {
            return new HashSet<>(Arrays.asList("golden_snitch-idle", "golden_snitch-jump"));
        }
        return Collections.emptySet();
    }

    public synchronized Bitmap ensureBitmap(String name) {
        Bitmap bmp = bitmaps.get(name);
        if (bmp != null && !bmp.isRecycled()) return bmp;
        if (isDisposed) return null;

        if (!requestTokens.containsKey(name)) {
            final long token = ++nextRequestToken;
            requestTokens.put(name, token);
            final long gen = cacheGeneration;

            decodeExecutor.execute(() -> {
                synchronized (SpellRenderer.this) {
                    Long activeToken = requestTokens.get(name);
                    if (isDisposed || gen != cacheGeneration || activeToken == null || activeToken != token) {
                        return;
                    }
                }
                Bitmap loaded = decodePlateFromAssets(name);
                mainHandler.post(() -> commitDecodedBitmap(name, token, gen, loaded));
            });
        }
        return null;
    }

    private Bitmap decodePlateFromAssets(String name) {
        try (InputStream is = context.getAssets().open("effects/effect-" + name + ".webp")) {
            return BitmapFactory.decodeStream(is);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void commitDecodedBitmap(String name, long token, long gen, Bitmap loaded) {
        boolean shouldRecycle = false;
        boolean notify = false;

        synchronized (this) {
            Long activeToken = requestTokens.get(name);
            if (!isDisposed && gen == cacheGeneration && activeToken != null && activeToken == token) {
                requestTokens.remove(name);
                if (loaded != null && !loaded.isRecycled()) {
                    Bitmap existing = bitmaps.get(name);
                    if (existing != null && !existing.isRecycled()) {
                        shouldRecycle = true;
                    } else {
                        bitmaps.put(name, loaded);
                        notify = true;
                    }
                }
            } else {
                shouldRecycle = true;
                if (activeToken != null && activeToken == token) requestTokens.remove(name);
            }
        }

        if (shouldRecycle && loaded != null && !loaded.isRecycled()) loaded.recycle();
        if (notify) {
            for (OnBitmapLoadedListener listener : loadListeners) {
                try { listener.onBitmapLoaded(name); } catch (Exception ignored) {}
            }
        }
    }

    public synchronized Bitmap getBitmap(String name) {
        Bitmap bmp = bitmaps.get(name);
        return (bmp != null && !bmp.isRecycled()) ? bmp : null;
    }

    public synchronized void trimMemory(Set<String> keep) {
        cacheGeneration++;
        requestTokens.clear();
        decodeExecutor.getQueue().clear();
        Iterator<Map.Entry<String, Bitmap>> it = bitmaps.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bitmap> entry = it.next();
            if (!keep.contains(entry.getKey())) {
                Bitmap bmp = entry.getValue();
                if (bmp != null && !bmp.isRecycled()) bmp.recycle();
                it.remove();
            }
        }
    }

    public synchronized void clearCache() {
        cacheGeneration++;
        requestTokens.clear();
        decodeExecutor.getQueue().clear();
        for (Bitmap bmp : bitmaps.values()) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
        bitmaps.clear();
        if (samplePreviewIcon != null && !samplePreviewIcon.isRecycled()) {
            samplePreviewIcon.recycle();
            samplePreviewIcon = null;
        }
    }

    public synchronized void release() {
        isDisposed = true;
        cacheGeneration++;
        requestTokens.clear();
        loadListeners.clear();
        for (Bitmap bmp : bitmaps.values()) {
            if (bmp != null && !bmp.isRecycled()) bmp.recycle();
        }
        bitmaps.clear();
        if (samplePreviewIcon != null && !samplePreviewIcon.isRecycled()) {
            samplePreviewIcon.recycle();
            samplePreviewIcon = null;
        }
        decodeExecutor.shutdownNow();
    }

    public void hopSnitchTo(SnitchState state, float cx, float cy, float r, long now) {
        float toX = cx + r * 0.72f;
        float toY = cy - r * 0.58f;
        state.fromPos.set(state.currentPos.x, state.currentPos.y);
        state.toPos.set(toX, toY);
        state.startTime = now;
        state.landTime = 0L;
        double dist = Math.hypot(toX - state.currentPos.x, toY - state.currentPos.y);
        state.duration = (long) Math.min(540, Math.max(280, dist * 1.1));
        if (Math.abs(toX - state.currentPos.x) > 4f) {
            state.direction = toX >= state.currentPos.x ? 1 : -1;
        }
        state.isJumping = true;
    }

    public void drawTechnique(Canvas canvas, String id, float cx, float cy, float r,
                              long timeMs, float burstLife, boolean isPreview) {
        drawTechnique(canvas, id, cx, cy, r, timeMs, burstLife, isPreview, defaultSnitchState);
    }

    public void drawTechnique(Canvas canvas, String id, float cx, float cy, float r,
                              long timeMs, float burstLife, boolean isPreview, SnitchState snitchState) {
        double t = timeMs / 1000.0;
        paint.reset();
        paint.setAntiAlias(true);
        paint.setFilterBitmap(true);
        paint.setAlpha(255);

        if ("golden_snitch".equals(id)) {
            drawGoldenSnitch(canvas, cx, cy, r, timeMs, isPreview, snitchState);
        } else if ("patronus".equals(id)) {
            drawPatronus(canvas, cx, cy, r, t, burstLife, isPreview);
        } else if ("lumos".equals(id)) {
            drawLumos(canvas, cx, cy, r, t, burstLife, isPreview);
        } else if ("phoenix_flame".equals(id)) {
            drawPhoenixFlame(canvas, cx, cy, r, t, burstLife, isPreview);
        } else if ("time_turner".equals(id)) {
            drawTimeTurner(canvas, cx, cy, r, t, burstLife, isPreview);
        } else if ("owl_post".equals(id)) {
            drawOwlPost(canvas, cx, cy, r, t, burstLife, isPreview);
        } else {
            drawLumos(canvas, cx, cy, r, t, burstLife, isPreview);
        }
    }

    private void drawGoldenSnitch(Canvas canvas, float cx, float cy, float r,
                                  long timeMs, boolean isPreview, SnitchState state) {
        // Subtle golden selection ring beneath the icon so selection is readable even mid-flight
        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.parseColor("#88e6b84c"));
        strokePaint.setStrokeWidth(dp(2.0f));
        canvas.drawCircle(cx, cy, r * 0.96f, strokePaint);

        double t = timeMs / 1000.0;
        float perchX = cx + r * (isPreview ? 0.58f : 0.72f);
        float perchY = cy - r * (isPreview ? 0.48f : 0.58f);
        float drawX = perchX;
        float drawY = perchY;
        float arc = 0f;
        float tiltDeg = 0f;
        float scaleX = 1f;
        float scaleY = 1f;
        int dir = state.direction != 0 ? state.direction : 1;
        boolean flying = false;

        if (!isPreview) {
            if (state.isJumping) {
                float p = state.duration > 0 ? Math.min(1f, Math.max(0f, (float) (timeMs - state.startTime) / state.duration)) : 1f;
                float dist = (float) Math.hypot(state.toPos.x - state.fromPos.x, state.toPos.y - state.fromPos.y);
                float arcHeight = Math.max(r * 0.55f, Math.min(r * 1.25f, dist * 0.25f));
                drawX = state.fromPos.x + (state.toPos.x - state.fromPos.x) * p;
                drawY = state.fromPos.y + (state.toPos.y - state.fromPos.y) * p;
                arc = (float) (Math.sin(p * Math.PI) * arcHeight);
                tiltDeg = (float) (-Math.cos(p * Math.PI) * 12.0);
                if (p < 0.22f) {
                    float lift = (float) Math.sin((p / 0.22f) * Math.PI);
                    scaleX = 1f - 0.08f * lift;
                    scaleY = 1f + 0.09f * lift;
                }
                flying = true;
                if (p >= 1f) {
                    state.isJumping = false;
                    state.landTime = timeMs;
                    state.currentPos.set(perchX, perchY);
                } else {
                    state.currentPos.set(drawX, drawY);
                }
            } else {
                state.currentPos.set(perchX, perchY);
                float bob = (float) (Math.sin(t * 4.2) * dp(4.5f));
                drawY = perchY + bob;
                if (state.landTime > 0 && timeMs - state.landTime < 220) {
                    float lp = (float) (timeMs - state.landTime) / 220f;
                    float settle = (float) (Math.sin(lp * Math.PI) * Math.exp(-lp * 1.4) * 0.12);
                    scaleX = 1f + settle;
                    scaleY = 1f - settle;
                }
            }
        } else {
            dir = 1;
        }

        // Grounded soft shadow on base trajectory (no arc offset)
        shadowPaint.reset();
        shadowPaint.setAntiAlias(true);
        shadowPaint.setStyle(Paint.Style.FILL);
        float shadowFactor = flying ? Math.max(0.4f, 1f - arc / (r * 2.2f)) : 1f;
        shadowPaint.setColor(Color.argb((int) (46 * shadowFactor), 10, 7, 16));
        float shadowW = r * 0.38f * shadowFactor;
        float shadowH = r * 0.11f * shadowFactor;
        tempOval.set(drawX - shadowW, drawY + r * 0.34f - shadowH, drawX + shadowW, drawY + r * 0.34f + shadowH);
        canvas.drawOval(tempOval, shadowPaint);

        // Orbiting golden stardust motes around Snitch
        fillPaint.reset();
        fillPaint.setAntiAlias(true);
        fillPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 6; i++) {
            double ang = (isPreview ? i * 1.05 : t * 2.4 + i * (TAU / 6.0));
            float sx = drawX + (float) Math.cos(ang) * (r * 0.44f);
            float sy = (drawY - arc) + (float) Math.sin(ang * 1.3) * (r * 0.28f);
            fillPaint.setColor(i % 2 == 0 ? Color.parseColor("#ffe699") : Color.parseColor("#f2c85b"));
            fillPaint.setAlpha(185);
            canvas.drawCircle(sx, sy, dp(2.0f + (i % 2)), fillPaint);
        }

        // Raster sprite (exclusive if/else per canvas-technique-porting!)
        String spriteKey = flying ? "golden_snitch-jump" : "golden_snitch-idle";
        Bitmap bmp = ensureBitmap(spriteKey);
        if (bmp == null) bmp = getBitmap("golden_snitch-idle");

        float spriteSize = r * (isPreview ? 1.18f : 1.24f);
        canvas.save();
        canvas.translate(drawX, drawY - arc);
        canvas.scale(dir * scaleX, scaleY);
        canvas.rotate(tiltDeg);
        if (bmp != null && !bmp.isRecycled()) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setFilterBitmap(true);
            paint.setAlpha(255);
            dstRect.set(-spriteSize * 0.5f, -spriteSize * 0.5f, spriteSize * 0.5f, spriteSize * 0.5f);
            canvas.drawBitmap(bmp, null, dstRect, paint);
        } else {
            drawSnitchFallback(canvas, spriteSize * 0.32f);
        }
        canvas.restore();
    }

    private void drawSnitchFallback(Canvas canvas, float rad) {
        fillPaint.reset();
        fillPaint.setAntiAlias(true);
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(Color.parseColor("#f2c85b"));
        canvas.drawCircle(0, 0, rad * 0.58f, fillPaint);

        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(dp(1.6f));
        strokePaint.setColor(Color.parseColor("#231811"));
        canvas.drawCircle(0, 0, rad * 0.58f, strokePaint);

        // Delicate ivory wings
        fillPaint.setColor(Color.parseColor("#f6ecd4"));
        tempPath.reset();
        tempPath.moveTo(-rad * 0.35f, -rad * 0.1f);
        tempPath.quadTo(-rad * 1.45f, -rad * 1.1f, -rad * 1.55f, -rad * 0.35f);
        tempPath.quadTo(-rad * 1.0f, 0f, -rad * 0.35f, rad * 0.15f);
        tempPath.close();
        canvas.drawPath(tempPath, fillPaint);
        canvas.drawPath(tempPath, strokePaint);
    }

    private void drawPatronus(Canvas canvas, float cx, float cy, float r, double t, float burstLife, boolean isPreview) {
        double phase = isPreview ? 1.1 : t;
        float pulse = 1.0f + (float) Math.sin(phase * 2.4) * 0.04f + burstLife * 0.14f;
        float rr = r * 1.02f * pulse;

        // Soft layered silver-blue mist rings (multi-pass strokes, hardware-safe)
        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.parseColor("#268cd8ff"));
        strokePaint.setStrokeWidth(dp(14f));
        canvas.drawCircle(cx, cy, rr * 0.88f, strokePaint);

        strokePaint.setColor(Color.parseColor("#55bce8ff"));
        strokePaint.setStrokeWidth(dp(5f));
        canvas.drawCircle(cx, cy, rr * 0.92f, strokePaint);

        strokePaint.setColor(Color.parseColor("#d8f4ffff"));
        strokePaint.setStrokeWidth(dp(2f));
        canvas.drawCircle(cx, cy, rr * 0.94f, strokePaint);

        // Swirling protective arcs
        for (int i = 0; i < 3; i++) {
            float startDeg = (float) (((phase * (52.0 + i * 18.0) * (i % 2 == 0 ? 1 : -1)) + i * 120.0) % 360.0);
            float arcR = rr * (0.78f + i * 0.12f);
            tempOval.set(cx - arcR, cy - arcR, cx + arcR, cy + arcR);
            strokePaint.setColor(i == 0 ? Color.parseColor("#ccf0fbff") : Color.parseColor("#8896d6ff"));
            strokePaint.setStrokeWidth(dp(2.6f - i * 0.4f));
            canvas.drawArc(tempOval, startDeg, 95f, false, strokePaint);
        }

        // Orbiting silver Patronus motes
        fillPaint.reset();
        fillPaint.setAntiAlias(true);
        fillPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 10; i++) {
            double ang = (phase * 1.45 + i * (TAU / 10.0)) % TAU;
            float dist = rr * (0.86f + 0.16f * (float) Math.sin(phase * 2.0 + i));
            float px = cx + (float) Math.cos(ang) * dist;
            float py = cy + (float) Math.sin(ang) * dist;
            fillPaint.setColor(i % 2 == 0 ? Color.WHITE : Color.parseColor("#9cd8ff"));
            fillPaint.setAlpha(210);
            canvas.drawCircle(px, py, dp(2.0f + (i % 3) * 0.8f), fillPaint);
        }
    }

    private void drawLumos(Canvas canvas, float cx, float cy, float r, double t, float burstLife, boolean isPreview) {
        double phase = isPreview ? 0.8 : t;
        float pulse = 1.0f + (float) Math.sin(phase * 3.0) * 0.045f + burstLife * 0.15f;
        float rr = r * 1.02f * pulse;

        // Cinematic blue-white Lumos Maxima lens flare aura (Prisoner of Azkaban style)
        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.parseColor("#2e7fd4ff"));
        strokePaint.setStrokeWidth(dp(18f));
        canvas.drawCircle(cx, cy, rr * 0.84f, strokePaint);

        strokePaint.setColor(Color.parseColor("#77c4ecff"));
        strokePaint.setStrokeWidth(dp(6f));
        canvas.drawCircle(cx, cy, rr * 0.90f, strokePaint);

        strokePaint.setColor(Color.parseColor("#f0f5fbff"));
        strokePaint.setStrokeWidth(dp(2.2f));
        canvas.drawCircle(cx, cy, rr * 0.92f, strokePaint);

        // Anamorphic starburst rays
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 8; i++) {
            double ang = ((phase * 0.35) + i * (TAU / 8.0)) % TAU;
            float inner = rr * 0.94f;
            float outer = rr * (i % 2 == 0 ? 1.20f : 1.08f);
            strokePaint.setColor(i % 2 == 0 ? Color.parseColor("#ddf2fbff") : Color.parseColor("#886bc5ff"));
            strokePaint.setStrokeWidth(dp(i % 2 == 0 ? 2.2f : 1.4f));
            canvas.drawLine(
                    cx + (float) Math.cos(ang) * inner, cy + (float) Math.sin(ang) * inner,
                    cx + (float) Math.cos(ang) * outer, cy + (float) Math.sin(ang) * outer,
                    strokePaint);
        }

        // Rising warm sparks
        fillPaint.reset();
        fillPaint.setAntiAlias(true);
        fillPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 8; i++) {
            double drift = (phase * 0.55 + i * 0.19) % 1.0;
            double ang = i * (TAU / 8.0) + Math.sin(phase + i) * 0.25;
            float px = cx + (float) Math.cos(ang) * (rr * 0.95f);
            float py = cy + (float) Math.sin(ang) * (rr * 0.95f) - (float) (drift * dp(18f));
            fillPaint.setColor(Color.parseColor("#fff4cc"));
            fillPaint.setAlpha((int) ((1.0 - drift) * 220));
            canvas.drawCircle(px, py, dp(2.2f), fillPaint);
        }
    }

    private void drawPhoenixFlame(Canvas canvas, float cx, float cy, float r, double t, float burstLife, boolean isPreview) {
        double phase = isPreview ? 1.4 : t;
        float rr = r * (1.02f + burstLife * 0.14f);

        // Ruby-amber glowing outer ring
        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.parseColor("#33d94e34"));
        strokePaint.setStrokeWidth(dp(15f));
        canvas.drawCircle(cx, cy, rr * 0.88f, strokePaint);

        strokePaint.setColor(Color.parseColor("#99f07842"));
        strokePaint.setStrokeWidth(dp(4f));
        canvas.drawCircle(cx, cy, rr * 0.92f, strokePaint);

        // Stylized hand-drawn flame tongues around perimeter
        fillPaint.reset();
        fillPaint.setAntiAlias(true);
        fillPaint.setStyle(Paint.Style.FILL);
        for (int i = 0; i < 12; i++) {
            double ang = ((phase * 0.8) + i * (TAU / 12.0)) % TAU;
            float sway = (float) Math.sin(phase * 4.5 + i * 1.7) * 0.14f;
            float baseR = rr * 0.88f;
            float tipR = rr * (1.14f + 0.10f * (float) Math.sin(phase * 3.8 + i * 2.1));
            float bx1 = cx + (float) Math.cos(ang - 0.16) * baseR;
            float by1 = cy + (float) Math.sin(ang - 0.16) * baseR;
            float bx2 = cx + (float) Math.cos(ang + 0.16) * baseR;
            float by2 = cy + (float) Math.sin(ang + 0.16) * baseR;
            float tx = cx + (float) Math.cos(ang + sway) * tipR;
            float ty = cy + (float) Math.sin(ang + sway) * tipR;
            tempPath.reset();
            tempPath.moveTo(bx1, by1);
            tempPath.quadTo(tx, ty, bx2, by2);
            tempPath.close();
            fillPaint.setColor(i % 2 == 0 ? Color.parseColor("#ccde4f34") : Color.parseColor("#ddf2b64c"));
            canvas.drawPath(tempPath, fillPaint);
        }
    }

    private void drawTimeTurner(Canvas canvas, float cx, float cy, float r, double t, float burstLife, boolean isPreview) {
        double phase = isPreview ? 0.6 : t;
        float rr = r * (1.04f + burstLife * 0.12f);

        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);

        // Outer antique engraved gold ring
        strokePaint.setColor(Color.parseColor("#55e6b84c"));
        strokePaint.setStrokeWidth(dp(8f));
        canvas.drawCircle(cx, cy, rr * 0.96f, strokePaint);

        strokePaint.setColor(Color.parseColor("#f2cc6b"));
        strokePaint.setStrokeWidth(dp(2.2f));
        canvas.drawCircle(cx, cy, rr * 0.96f, strokePaint);

        // Rotating engraved tick marks on outer astrolabe ring
        canvas.save();
        canvas.translate(cx, cy);
        float outerRot = (float) ((phase * 24.0) % 360.0);
        canvas.rotate(outerRot);
        strokePaint.setColor(Color.parseColor("#f6ecd4"));
        strokePaint.setStrokeWidth(dp(1.4f));
        for (int i = 0; i < 24; i++) {
            double ang = i * (TAU / 24.0);
            float inR = rr * (i % 3 == 0 ? 0.87f : 0.91f);
            float outR = rr * 0.98f;
            canvas.drawLine((float) Math.cos(ang) * inR, (float) Math.sin(ang) * inR,
                    (float) Math.cos(ang) * outR, (float) Math.sin(ang) * outR, strokePaint);
        }
        canvas.restore();

        // Counter-rotating tilted elliptical inner gimbal ring
        canvas.save();
        canvas.translate(cx, cy);
        float innerRot = (float) ((-phase * 38.0) % 360.0);
        canvas.rotate(innerRot);
        strokePaint.setColor(Color.parseColor("#ccf3d895"));
        strokePaint.setStrokeWidth(dp(2.0f));
        tempOval.set(-rr * 0.92f, -rr * 0.72f, rr * 0.92f, rr * 0.72f);
        canvas.drawOval(tempOval, strokePaint);
        canvas.restore();
    }

    private void drawOwlPost(Canvas canvas, float cx, float cy, float r, double t, float burstLife, boolean isPreview) {
        double phase = isPreview ? 0.9 : t;
        float rr = r * (1.02f + burstLife * 0.12f);

        // Soft parchment-gold halo ring
        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setColor(Color.parseColor("#55f6ecd4"));
        strokePaint.setStrokeWidth(dp(3.0f));
        canvas.drawCircle(cx, cy, rr * 0.92f, strokePaint);

        // 5 orbiting snowy-owl feathers
        fillPaint.reset();
        fillPaint.setAntiAlias(true);
        fillPaint.setStyle(Paint.Style.FILL);
        strokePaint.setStrokeWidth(dp(1.3f));
        strokePaint.setColor(Color.parseColor("#3a281c"));

        for (int i = 0; i < 5; i++) {
            double ang = (phase * 1.15 + i * (TAU / 5.0)) % TAU;
            float fx = cx + (float) Math.cos(ang) * (rr * 0.96f);
            float fy = cy + (float) Math.sin(ang) * (rr * 0.96f);
            float rotDeg = (float) ((Math.toDegrees(ang) + 90.0 + Math.sin(phase * 2.5 + i) * 14.0) % 360.0);

            canvas.save();
            canvas.translate(fx, fy);
            canvas.rotate(rotDeg);
            float fw = dp(11f);
            float fh = dp(4.5f);
            tempPath.reset();
            tempPath.moveTo(-fw, 0);
            tempPath.quadTo(0, -fh, fw, 0);
            tempPath.quadTo(0, fh, -fw, 0);
            tempPath.close();
            fillPaint.setColor(i % 2 == 0 ? Color.parseColor("#fbf4e4") : Color.parseColor("#e8dbc2"));
            canvas.drawPath(tempPath, fillPaint);
            canvas.drawPath(tempPath, strokePaint);
            canvas.drawLine(-fw * 0.8f, 0, fw * 0.9f, 0, strokePaint);
            canvas.restore();
        }
    }

    public void drawTrail(Canvas canvas, String spellId, float ax, float ay, float bx, float by, float life, double t) {
        if (life <= 0f) return;
        float progress = 1f - (life / 0.45f);
        int color = "patronus".equals(spellId) ? Color.parseColor("#9cd8ff")
                : "lumos".equals(spellId) ? Color.parseColor("#6bc5ff")
                : "phoenix_flame".equals(spellId) ? Color.parseColor("#f07855")
                : "owl_post".equals(spellId) ? Color.parseColor("#f6ecd4")
                : HogwartsTheme.COLOR_ACCENT;

        strokePaint.reset();
        strokePaint.setAntiAlias(true);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setColor(color);
        strokePaint.setAlpha((int) (Math.min(1f, life * 2.0f) * 130));
        strokePaint.setStrokeWidth(dp(3.0f));
        float midX = (ax + bx) * 0.5f;
        float midY = Math.min(ay, by) - dp(24f) * (1f - progress * 0.5f);
        tempPath.reset();
        tempPath.moveTo(ax, ay);
        tempPath.quadTo(midX, midY, bx, by);
        canvas.drawPath(tempPath, strokePaint);
    }

    public void drawStaticPreview(Canvas canvas, String spellId, int width, int height) {
        canvas.drawColor(Color.TRANSPARENT);
        float cx = width * 0.5f;
        float cy = height * 0.52f;
        float r = Math.min(width, height) * 0.30f;

        if (!"golden_snitch".equals(spellId)) {
            drawTechnique(canvas, spellId, cx, cy, r * 1.28f, 1600L, 0f, true);
        }

        // Sample Hogwarts prop icon in center of preview
        Bitmap sample = getSamplePreviewIcon();
        float iconSize = r * 1.48f;
        if (sample != null && !sample.isRecycled()) {
            paint.reset();
            paint.setAntiAlias(true);
            paint.setFilterBitmap(true);
            paint.setAlpha(255);
            dstRect.set(cx - iconSize * 0.5f, cy - iconSize * 0.5f, cx + iconSize * 0.5f, cy + iconSize * 0.5f);
            canvas.drawBitmap(sample, null, dstRect, paint);
        } else {
            fillPaint.reset();
            fillPaint.setAntiAlias(true);
            fillPaint.setColor(Color.parseColor("#2a1f30"));
            tempOval.set(cx - r * 0.65f, cy - r * 0.65f, cx + r * 0.65f, cy + r * 0.65f);
            canvas.drawRoundRect(tempOval, dp(10f), dp(10f), fillPaint);
        }

        if ("golden_snitch".equals(spellId)) {
            drawTechnique(canvas, spellId, cx, cy, r * 1.15f, 1600L, 0f, true);
        }
    }

    private synchronized Bitmap getSamplePreviewIcon() {
        if (samplePreviewIcon != null && !samplePreviewIcon.isRecycled()) return samplePreviewIcon;
        if (isDisposed) return null;
        try (InputStream is = context.getAssets().open("icons/icon-lampa.webp")) {
            samplePreviewIcon = BitmapFactory.decodeStream(is);
        } catch (Exception ignored) {}
        return samplePreviewIcon;
    }
}
