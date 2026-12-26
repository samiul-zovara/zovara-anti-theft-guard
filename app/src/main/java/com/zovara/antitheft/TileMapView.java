package com.zovara.antitheft;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Original native slippy-map view with smooth animation (Phase 3, polished
 * in v1.4). No WebView, no remote code: only map tile images are downloaded.
 *  - Street: OpenStreetMap tiles (© OpenStreetMap contributors, ODbL)
 *  - Satellite: Esri World Imagery tiles (Esri, Maxar, Earthstar Geographics)
 *  - Dark: CARTO dark basemap (© OpenStreetMap contributors © CARTO)
 * Also draws the location trail polyline, GPS accuracy circle, heading
 * arrow, and home point + geofence radius when provided.
 *
 * Animation model: the camera is a fractional zoom + centre lat/lng, so
 * pinch/button zoom scales tiles continuously instead of jumping between
 * integer levels. While exact tiles load, cached parent/child tiles are
 * drawn scaled underneath and the new tile fades in on top, so the map
 * never flashes a blank grid. The marker glides between fixes and pulses.
 * Attribution is drawn on the map and repeated in README/privacy policy.
 * Tile requests reveal the approximate map area to the tile server —
 * disclosed in the privacy policy. Tiles are cached in memory only.
 */
public class TileMapView extends View {

    private static final int TILE = 256;
    private static final double MIN_ZOOM = 3.0;
    private static final double MAX_ZOOM = 19.0;
    private static final long TILE_FADE_MS = 300;
    private static final int MAX_CACHED_TILES = 180;

    // Camera.
    private double centerLat = 23.8103;   // Dhaka until a fix is saved
    private double centerLng = 90.4125;
    private double zoom = 16.0;
    private boolean followMarker = true;

    // Marker: target fix + displayed (interpolated) position.
    private double markerLat = centerLat;
    private double markerLng = centerLng;
    private double displayLat = centerLat;
    private double displayLng = centerLng;
    private boolean hasFix = false;
    public static final int STYLE_STREET = 0;
    public static final int STYLE_SATELLITE = 1;
    public static final int STYLE_DARK = 2;
    private int style = STYLE_STREET;

    // Map overlays (set from MainActivity).
    private java.util.List<double[]> trail = new java.util.ArrayList<>();
    private boolean showTrail = true;
    private float accuracyM = -1f;
    private float headingDeg = -1f;
    private double homeLat;
    private double homeLng;
    private int homeRadiusM = 0;
    private boolean hasHome = false;

    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tilePaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();
    private final RectF childRect = new RectF();

    // LRU tile cache (access-ordered) + fade-in start times.
    private final LinkedHashMap<String, Bitmap> cache =
            new LinkedHashMap<>(64, 0.75f, true);
    private final Map<String, Long> tileLoadedAt = new HashMap<>();
    private final Set<String> loading = new HashSet<>();
    private ExecutorService pool = Executors.newFixedThreadPool(4);

    private ValueAnimator cameraAnimator;
    private ValueAnimator markerAnimator;
    private double zoomTarget = zoom;

    // Fling inertia state (screen px/sec of camera movement).
    private double flingVx;
    private double flingVy;
    private long flingLastMs;
    private boolean flinging = false;

    private final GestureDetector gestures;
    private final ScaleGestureDetector scaler;
    private boolean scaling = false;

    // Two-finger tap tracking.
    private long twoFingerDownMs = 0;
    private float twoFingerX;
    private float twoFingerY;
    private float twoFingerSpan = 0;

    // Continuous redraw loop for pulse / fades / fling (throttled ~30 fps).
    private boolean attached = false;
    private boolean windowVisible = true;
    private long lastFrameMs = 0;
    private final Runnable frameLoop = new Runnable() {
        @Override public void run() {
            if (!attached || !windowVisible || getVisibility() != VISIBLE) return;
            long now = SystemClock.uptimeMillis();
            if (now - lastFrameMs >= 33) {
                lastFrameMs = now;
                stepFling(now);
                if (followMarker && cameraAnimator == null && !scaling) {
                    // Ease the camera onto the marker (e.g. after a fly-to
                    // ends at a slightly older fix).
                    centerLat += (displayLat - centerLat) * 0.12;
                    centerLng = wrapLng(centerLng
                            + wrapLngDelta(displayLng - centerLng) * 0.12);
                }
                invalidate();
            }
            postOnAnimation(this);
        }
    };

    public TileMapView(Context ctx) {
        super(ctx);
        density = ctx.getResources().getDisplayMetrics().density;
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(12f * density);
        setBackgroundColor(0xFF0D1D33);
        setClickable(true);

        gestures = new GestureDetector(ctx, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent e) {
                cancelCameraAnimation();
                flinging = false;
                return true;
            }

            @Override public boolean onScroll(MotionEvent e1, MotionEvent e2,
                                              float distanceX, float distanceY) {
                if (scaling) return true;
                if (Math.abs(distanceX) + Math.abs(distanceY) > 0.5f) followMarker = false;
                panBy(distanceX, distanceY);
                return true;
            }

            @Override public boolean onFling(MotionEvent e1, MotionEvent e2,
                                             float velocityX, float velocityY) {
                if (scaling) return true;
                // Finger velocity -> camera moves the opposite way.
                flingVx = -velocityX;
                flingVy = -velocityY;
                if (Math.hypot(flingVx, flingVy) > 120) {
                    followMarker = false;
                    flinging = true;
                    flingLastMs = SystemClock.uptimeMillis();
                }
                return true;
            }

            @Override public boolean onDoubleTap(MotionEvent e) {
                followMarker = false;
                animateZoomTo(zoomTarget + 1.0, e.getX(), e.getY());
                return true;
            }
        });

        scaler = new ScaleGestureDetector(ctx,
                new ScaleGestureDetector.SimpleOnScaleGestureListener() {
                    @Override public boolean onScaleBegin(ScaleGestureDetector d) {
                        scaling = true;
                        cancelCameraAnimation();
                        flinging = false;
                        return true;
                    }

                    @Override public boolean onScale(ScaleGestureDetector d) {
                        double factor = d.getScaleFactor();
                        if (factor <= 0) return true;
                        double newZoom = clampZoom(zoom + Math.log(factor) / Math.log(2));
                        zoomAround(d.getFocusX(), d.getFocusY(), newZoom);
                        zoomTarget = zoom;
                        followMarker = false;
                        invalidate();
                        return true;
                    }

                    @Override public void onScaleEnd(ScaleGestureDetector d) {
                        scaling = false;
                    }
                });
    }

    // ---------- Public API (used by MainActivity) ----------

    /** New fix: marker glides to it; camera follows if follow mode is on. */
    public void setLocation(double lat, double lng) {
        if (hasFix && Math.abs(lat - markerLat) < 1e-9
                && Math.abs(lng - markerLng) < 1e-9) return;
        markerLat = lat;
        markerLng = lng;
        if (!hasFix) {
            hasFix = true;
            displayLat = lat;
            displayLng = lng;
            centerLat = lat;
            centerLng = lng;
            invalidate();
            return;
        }
        if (markerAnimator != null) markerAnimator.cancel();
        final double fromLat = displayLat;
        final double fromLng = displayLng;
        final double dLng = wrapLngDelta(lng - fromLng);
        markerAnimator = ValueAnimator.ofFloat(0f, 1f);
        markerAnimator.setDuration(900);
        markerAnimator.setInterpolator(new DecelerateInterpolator(1.6f));
        markerAnimator.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            displayLat = fromLat + (lat - fromLat) * t;
            displayLng = wrapLng(fromLng + dLng * t);
            if (followMarker && cameraAnimator == null) {
                centerLat = displayLat;
                centerLng = displayLng;
            }
            invalidate();
        });
        markerAnimator.start();
    }

    public boolean hasFix() { return hasFix; }
    public boolean isSatellite() { return style == STYLE_SATELLITE; }
    public int zoom() { return (int) Math.round(zoom); }
    public int getStyle() { return style; }

    public void setSatellite(boolean satellite) {
        setStyle(satellite ? STYLE_SATELLITE : STYLE_STREET);
    }

    public void setStyle(int newStyle) {
        if (style == newStyle) return;
        style = newStyle;
        invalidate();
    }

    /** Location trail points {lat, lng, timeMs}, oldest first. */
    public void setTrail(java.util.List<double[]> points, boolean show) {
        trail = points == null ? new java.util.ArrayList<>() : points;
        showTrail = show;
        invalidate();
    }

    public void setAccuracyMeters(float meters) {
        accuracyM = meters;
        invalidate();
    }

    /** Compass/GPS heading in degrees (0 = north), or -1 if unknown. */
    public void setHeading(float degrees) {
        headingDeg = degrees;
        invalidate();
    }

    public void setHome(double lat, double lng, int radiusM) {
        homeLat = lat;
        homeLng = lng;
        homeRadiusM = radiusM;
        hasHome = true;
        invalidate();
    }

    public void clearHome() {
        hasHome = false;
        invalidate();
    }

    public void zoomIn() { animateZoomTo(zoomTarget + 1.0, getWidth() / 2f, getHeight() / 2f); }
    public void zoomOut() { animateZoomTo(zoomTarget - 1.0, getWidth() / 2f, getHeight() / 2f); }

    /** Smooth fly-to back to the phone marker; re-enables follow mode. */
    public void recenter() {
        followMarker = true;
        flinging = false;
        double targetZoom = zoom < 15.0 ? 16.0 : zoom;
        animateCameraTo(markerLat, markerLng, targetZoom);
    }

    // ---------- Camera helpers ----------

    private static double clampZoom(double z) {
        return Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, z));
    }

    private static double clampLat(double lat) {
        return Math.max(-85.0511, Math.min(85.0511, lat));
    }

    private static double wrapLng(double lng) {
        double v = (lng + 180.0) % 360.0;
        if (v < 0) v += 360.0;
        return v - 180.0;
    }

    private static double wrapLngDelta(double d) {
        return wrapLng(d);
    }

    private double worldSize(double z) { return TILE * Math.pow(2, z); }

    private double worldX(double lng, double z) {
        return (lng + 180.0) / 360.0 * worldSize(z);
    }

    private double worldY(double lat, double z) {
        double rad = Math.toRadians(clampLat(lat));
        return (1.0 - Math.log(Math.tan(rad) + 1.0 / Math.cos(rad)) / Math.PI)
                / 2.0 * worldSize(z);
    }

    private double lngFromX(double x, double z) {
        return wrapLng(x / worldSize(z) * 360.0 - 180.0);
    }

    private double latFromY(double y, double z) {
        double n = Math.PI * (1.0 - 2.0 * y / worldSize(z));
        return clampLat(Math.toDegrees(Math.atan(Math.sinh(n))));
    }

    /** Pan camera by screen pixels (positive = camera moves east/south). */
    private void panBy(double dxPx, double dyPx) {
        double cx = worldX(centerLng, zoom) + dxPx;
        double cy = worldY(centerLat, zoom) + dyPx;
        double size = worldSize(zoom);
        cy = Math.max(0, Math.min(size, cy));
        centerLng = lngFromX(cx, zoom);
        centerLat = latFromY(cy, zoom);
        invalidate();
    }

    /** Change zoom keeping the geo point under (fx, fy) fixed on screen. */
    private void zoomAround(float fx, float fy, double newZoom) {
        newZoom = clampZoom(newZoom);
        if (Math.abs(newZoom - zoom) < 1e-6) { zoom = newZoom; return; }
        double offsetX = fx - getWidth() / 2.0;
        double offsetY = fy - getHeight() / 2.0;
        double focalLat = latFromY(worldY(centerLat, zoom) + offsetY, zoom);
        double focalLng = lngFromX(worldX(centerLng, zoom) + offsetX, zoom);
        zoom = newZoom;
        double cx = worldX(focalLng, zoom) - offsetX;
        double cy = worldY(focalLat, zoom) - offsetY;
        double size = worldSize(zoom);
        cy = Math.max(0, Math.min(size, cy));
        centerLng = lngFromX(cx, zoom);
        centerLat = latFromY(cy, zoom);
    }

    private void cancelCameraAnimation() {
        if (cameraAnimator != null) {
            cameraAnimator.cancel();
            cameraAnimator = null;
        }
        zoomTarget = zoom;
    }

    private void animateZoomTo(double target, float fx, float fy) {
        target = clampZoom(target);
        zoomTarget = target;
        flinging = false;
        if (cameraAnimator != null) cameraAnimator.cancel();
        final double startZoom = zoom;
        final float focusX = fx;
        final float focusY = fy;
        cameraAnimator = ValueAnimator.ofFloat(0f, 1f);
        cameraAnimator.setDuration(340);
        cameraAnimator.setInterpolator(new DecelerateInterpolator(1.8f));
        cameraAnimator.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            zoomAround(focusX, focusY, startZoom + (zoomTarget - startZoom) * t);
            invalidate();
        });
        cameraAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { cameraAnimator = null; }
            @Override public void onAnimationCancel(Animator a) { cameraAnimator = null; }
        });
        cameraAnimator.start();
    }

    private void animateCameraTo(double toLat, double toLng, double toZoom) {
        if (cameraAnimator != null) cameraAnimator.cancel();
        zoomTarget = clampZoom(toZoom);
        final double fromLat = centerLat;
        final double fromLng = centerLng;
        final double fromZoom = zoom;
        final double dLng = wrapLngDelta(toLng - fromLng);
        // Longer flights get a little more time, capped for snappiness.
        double dist = Math.hypot(toLat - fromLat, dLng);
        long duration = (long) Math.max(550, Math.min(1100, 550 + dist * 4000));
        cameraAnimator = ValueAnimator.ofFloat(0f, 1f);
        cameraAnimator.setDuration(duration);
        cameraAnimator.setInterpolator(t ->
                t < 0.5f ? 4f * t * t * t : 1f - (float) Math.pow(-2f * t + 2f, 3) / 2f);
        cameraAnimator.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            centerLat = fromLat + (toLat - fromLat) * t;
            centerLng = wrapLng(fromLng + dLng * t);
            zoom = fromZoom + (zoomTarget - fromZoom) * t;
            invalidate();
        });
        cameraAnimator.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator a) { cameraAnimator = null; }
            @Override public void onAnimationCancel(Animator a) { cameraAnimator = null; }
        });
        cameraAnimator.start();
    }

    private void stepFling(long now) {
        if (!flinging) return;
        double dt = Math.min(0.05, (now - flingLastMs) / 1000.0);
        flingLastMs = now;
        if (dt <= 0) return;
        panBy(flingVx * dt, flingVy * dt);
        double decay = Math.exp(-2.4 * dt);   // smooth friction
        flingVx *= decay;
        flingVy *= decay;
        if (Math.hypot(flingVx, flingVy) < 25) flinging = false;
    }

    // ---------- Touch ----------

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        // Keep the parent ScrollView from stealing map drags.
        if (getParent() != null) {
            getParent().requestDisallowInterceptTouchEvent(
                    event.getActionMasked() != MotionEvent.ACTION_UP
                            && event.getActionMasked() != MotionEvent.ACTION_CANCEL);
        }

        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_POINTER_DOWN && event.getPointerCount() == 2) {
            twoFingerDownMs = SystemClock.uptimeMillis();
            twoFingerX = (event.getX(0) + event.getX(1)) / 2f;
            twoFingerY = (event.getY(0) + event.getY(1)) / 2f;
            twoFingerSpan = span(event);
        } else if (action == MotionEvent.ACTION_POINTER_UP
                && twoFingerDownMs > 0 && event.getPointerCount() == 2) {
            long held = SystemClock.uptimeMillis() - twoFingerDownMs;
            float movedSpan = Math.abs(span(event) - twoFingerSpan);
            if (held < 260 && movedSpan < 24f * density) {
                // Two-finger tap: zoom out around the tap point.
                animateZoomTo(zoomTarget - 1.0, twoFingerX, twoFingerY);
            }
            twoFingerDownMs = 0;
        } else if (action == MotionEvent.ACTION_UP
                || action == MotionEvent.ACTION_CANCEL) {
            twoFingerDownMs = 0;
        }

        boolean handled = scaler.onTouchEvent(event);
        handled = gestures.onTouchEvent(event) || handled;
        return handled || super.onTouchEvent(event);
    }

    private float span(MotionEvent e) {
        if (e.getPointerCount() < 2) return 0;
        return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1));
    }

    // ---------- Tiles ----------

    private String tileKey(int z, int x, int y) {
        String prefix = style == STYLE_SATELLITE ? "sat/"
                : style == STYLE_DARK ? "dark/" : "osm/";
        return prefix + z + "/" + x + "/" + y;
    }

    private String tileUrl(int tileStyle, int z, int x, int y) {
        if (tileStyle == STYLE_SATELLITE) {
            return "https://server.arcgisonline.com/ArcGIS/rest/services/"
                    + "World_Imagery/MapServer/tile/" + z + "/" + y + "/" + x;
        }
        if (tileStyle == STYLE_DARK) {
            return "https://basemaps.cartocdn.com/dark_all/"
                    + z + "/" + x + "/" + y + ".png";
        }
        return "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png";
    }

    private Bitmap cachedTile(int z, int x, int y) {
        synchronized (loading) { return cache.get(tileKey(z, x, y)); }
    }

    private void fetchTile(final int z, final int x, final int y) {
        final String key = tileKey(z, x, y);
        synchronized (loading) {
            if (loading.contains(key) || cache.containsKey(key)) return;
            loading.add(key);
        }
        if (pool.isShutdown()) pool = Executors.newFixedThreadPool(4);
        final int tileStyle = style;
        pool.execute(() -> {
            Bitmap bmp = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(tileUrl(tileStyle, z, x, y)).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent",
                        "ZovaraAntiTheft/1.5 (Android; contact: github.com/samiul-zovara)");
                if (conn.getResponseCode() == 200) {
                    try (InputStream in = conn.getInputStream()) {
                        bmp = BitmapFactory.decodeStream(in);
                    }
                }
            } catch (Exception ignored) {
                bmp = null;
            } finally {
                if (conn != null) conn.disconnect();
            }
            synchronized (loading) {
                loading.remove(key);
                if (bmp != null) {
                    cache.put(key, bmp);
                    tileLoadedAt.put(key, SystemClock.uptimeMillis());
                    while (cache.size() > MAX_CACHED_TILES) {
                        Iterator<String> it = cache.keySet().iterator();
                        String eldest = it.next();
                        it.remove();
                        tileLoadedAt.remove(eldest);
                    }
                }
            }
            postInvalidate();
        });
    }

    /**
     * Draw a scaled stand-in for a missing tile: nearest cached ancestor
     * (up to 3 levels up), else cached children one level down. This keeps
     * the map filled during zoom/pan while exact tiles load.
     */
    private boolean drawFallback(Canvas canvas, int z, int x, int y, RectF dst) {
        for (int up = 1; up <= 3 && z - up >= 0; up++) {
            int pz = z - up;
            int px = x >> up;
            int py = y >> up;
            Bitmap parent = cachedTile(pz, px, py);
            if (parent != null) {
                int cells = 1 << up;
                int cell = TILE / cells;
                int sx = (x - (px << up)) * cell;
                int sy = (y - (py << up)) * cell;
                srcRect.set(sx, sy, sx + cell, sy + cell);
                tilePaint.setAlpha(255);
                canvas.drawBitmap(parent, srcRect, dst, tilePaint);
                return true;
            }
        }
        boolean drew = false;
        float halfW = dst.width() / 2f;
        float halfH = dst.height() / 2f;
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                Bitmap child = cachedTile(z + 1, x * 2 + i, y * 2 + j);
                if (child != null) {
                    childRect.set(dst.left + i * halfW, dst.top + j * halfH,
                            dst.left + (i + 1) * halfW, dst.top + (j + 1) * halfH);
                    tilePaint.setAlpha(255);
                    canvas.drawBitmap(child, null, childRect, tilePaint);
                    drew = true;
                }
            }
        }
        return drew;
    }

    // ---------- Drawing ----------

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        int tileZoom = (int) Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, Math.round(zoom)));
        double scale = Math.pow(2, zoom - tileZoom);
        double tileScreen = TILE * scale;
        double cx = worldX(centerLng, tileZoom) * scale;
        double cy = worldY(centerLat, tileZoom) * scale;
        int maxTile = (1 << tileZoom) - 1;
        int x0 = (int) Math.floor((cx - w / 2.0) / tileScreen);
        int x1 = (int) Math.floor((cx + w / 2.0) / tileScreen);
        int y0 = (int) Math.floor((cy - h / 2.0) / tileScreen);
        int y1 = (int) Math.floor((cy + h / 2.0) / tileScreen);
        long now = SystemClock.uptimeMillis();

        for (int tx = x0; tx <= x1; tx++) {
            for (int ty = y0; ty <= y1; ty++) {
                float left = (float) (tx * tileScreen - (cx - w / 2.0));
                float top = (float) (ty * tileScreen - (cy - h / 2.0));
                // +1px overlap hides hairline seams while scaling.
                dstRect.set(left, top, left + (float) tileScreen + 1f,
                        top + (float) tileScreen + 1f);
                if (ty < 0 || ty > maxTile) {
                    paint.setColor(0xFF132A47);
                    canvas.drawRect(dstRect, paint);
                    continue;
                }
                int wrappedX = ((tx % (maxTile + 1)) + (maxTile + 1)) % (maxTile + 1);
                Bitmap bmp = cachedTile(tileZoom, wrappedX, ty);
                if (bmp == null) {
                    if (!drawFallback(canvas, tileZoom, wrappedX, ty, dstRect)) {
                        paint.setColor(0xFF132A47);
                        canvas.drawRect(dstRect, paint);
                    }
                    fetchTile(tileZoom, wrappedX, ty);
                } else {
                    Long loadedAt;
                    synchronized (loading) { loadedAt = tileLoadedAt.get(tileKey(tileZoom, wrappedX, ty)); }
                    int alpha = 255;
                    if (loadedAt != null) {
                        long age = now - loadedAt;
                        if (age < TILE_FADE_MS) {
                            alpha = (int) (255 * age / TILE_FADE_MS);
                            // Keep the scaled stand-in visible under the fade.
                            drawFallback(canvas, tileZoom, wrappedX, ty, dstRect);
                        }
                    }
                    tilePaint.setAlpha(alpha);
                    canvas.drawBitmap(bmp, null, dstRect, tilePaint);
                }
            }
        }
        tilePaint.setAlpha(255);

        drawTrail(canvas, w, h);
        drawHome(canvas, w, h);
        drawMarker(canvas, w, h, now);
        drawAttribution(canvas, w, h);
    }

    /** Project lat/lng to screen px, shortest way around the antimeridian. */
    private float[] project(double lat, double lng, int w, int h) {
        double mx = w / 2.0 + (worldX(lng, zoom) - worldX(centerLng, zoom));
        double world = worldSize(zoom);
        if (mx - w / 2.0 > world / 2) mx -= world;
        if (mx - w / 2.0 < -world / 2) mx += world;
        double my = h / 2.0 + (worldY(lat, zoom) - worldY(centerLat, zoom));
        return new float[]{(float) mx, (float) my};
    }

    /** Screen pixels per metre at the given latitude/current zoom. */
    private double pxPerMeter(double lat) {
        double metersPerPixel = 156543.03392
                * Math.cos(Math.toRadians(clampLat(lat))) / Math.pow(2, zoom);
        return metersPerPixel > 0 ? 1.0 / metersPerPixel : 0;
    }

    private void drawTrail(Canvas canvas, int w, int h) {
        if (!showTrail || trail == null || trail.size() < 2) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(4f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(0xE622C55E);
        android.graphics.Path path = new android.graphics.Path();
        boolean started = false;
        double prevLng = 0;
        for (double[] pt : trail) {
            float[] xy = project(pt[0], pt[1], w, h);
            if (!started || Math.abs(pt[1] - prevLng) > 180) {
                path.moveTo(xy[0], xy[1]);
                started = true;
            } else {
                path.lineTo(xy[0], xy[1]);
            }
            prevLng = pt[1];
        }
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        // Start point dot.
        float[] first = project(trail.get(0)[0], trail.get(0)[1], w, h);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(first[0], first[1], 5f * density, paint);
        paint.setColor(0xFF15803D);
        canvas.drawCircle(first[0], first[1], 3.5f * density, paint);
    }

    private void drawHome(Canvas canvas, int w, int h) {
        if (!hasHome) return;
        float[] xy = project(homeLat, homeLng, w, h);
        if (homeRadiusM > 0) {
            float r = (float) (homeRadiusM * pxPerMeter(homeLat));
            if (r > 4) {
                paint.setColor(0x2238BDF8);
                canvas.drawCircle(xy[0], xy[1], r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(2f * density);
                paint.setColor(0xAA38BDF8);
                canvas.drawCircle(xy[0], xy[1], r, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
        // Home marker: white ring + blue core + "H".
        paint.setColor(Color.WHITE);
        canvas.drawCircle(xy[0], xy[1], 11f * density, paint);
        paint.setColor(0xFF0284C7);
        canvas.drawCircle(xy[0], xy[1], 8.5f * density, paint);
        float oldSize = textPaint.getTextSize();
        textPaint.setTextSize(11f * density);
        float tw = textPaint.measureText("H");
        canvas.drawText("H", xy[0] - tw / 2,
                xy[1] + 4f * density, textPaint);
        textPaint.setTextSize(oldSize);
    }

    private void drawMarker(Canvas canvas, int w, int h, long now) {
        double mx = w / 2.0 + (worldX(displayLng, zoom) - worldX(centerLng, zoom));
        // Shortest way around the antimeridian.
        double world = worldSize(zoom);
        if (mx - w / 2.0 > world / 2) mx -= world;
        if (mx - w / 2.0 < -world / 2) mx += world;
        double my = h / 2.0 + (worldY(displayLat, zoom) - worldY(centerLat, zoom));
        if (mx < -80 || mx > w + 80 || my < -80 || my > h + 80) return;
        float fx = (float) mx;
        float fy = (float) my;

        // GPS accuracy circle (true scale, capped so it stays readable).
        if (hasFix && accuracyM > 0) {
            float r = (float) Math.min(accuracyM * pxPerMeter(displayLat),
                    Math.max(w, h) * 0.75);
            if (r > 12f * density) {
                paint.setColor(0x1F22C55E);
                canvas.drawCircle(fx, fy, r, paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor(0x8822C55E);
                canvas.drawCircle(fx, fy, r, paint);
                paint.setStyle(Paint.Style.FILL);
            }
        }
        // Heading arrow (compass or GPS bearing), 0 = north/up.
        if (hasFix && headingDeg >= 0) {
            double rad = Math.toRadians(headingDeg);
            float len = 30f * density;
            float tipX = fx + (float) (Math.sin(rad) * len);
            float tipY = fy - (float) (Math.cos(rad) * len);
            float leftX = fx + (float) (Math.sin(rad + 2.5) * 13f * density);
            float leftY = fy - (float) (Math.cos(rad + 2.5) * 13f * density);
            float rightX = fx + (float) (Math.sin(rad - 2.5) * 13f * density);
            float rightY = fy - (float) (Math.cos(rad - 2.5) * 13f * density);
            android.graphics.Path arrow = new android.graphics.Path();
            arrow.moveTo(tipX, tipY);
            arrow.lineTo(leftX, leftY);
            arrow.lineTo(rightX, rightY);
            arrow.close();
            paint.setColor(0xFF16A34A);
            canvas.drawPath(arrow, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * density);
            paint.setColor(Color.WHITE);
            canvas.drawPath(arrow, paint);
            paint.setStyle(Paint.Style.FILL);
        }
        // Pulsing rings: two expanding halos, phase-offset.
        for (int i = 0; i < 2; i++) {
            float phase = ((now % 1800) / 1800f + i * 0.5f) % 1f;
            float radius = (14f + phase * 30f) * density;
            int alpha = (int) (110 * (1f - phase));
            paint.setColor(Color.argb(alpha, 52, 211, 153));
            canvas.drawCircle(fx, fy, radius, paint);
        }
        // Soft shadow, white ring, green core with a gentle breathing scale.
        float breathe = 1f + 0.06f * (float) Math.sin(now / 450.0);
        paint.setColor(0x33000000);
        canvas.drawCircle(fx, fy + 2f * density, 11f * density * breathe, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(fx, fy, 10f * density * breathe, paint);
        paint.setColor(0xFF16A34A);
        canvas.drawCircle(fx, fy, 7f * density * breathe, paint);

        if (!hasFix) {
            String msg = "No location saved yet — tap Refresh location";
            float tw = textPaint.measureText(msg);
            float bx = Math.max(8f, Math.min(fx - tw / 2 - 10f * density,
                    getWidth() - tw - 20f * density));
            paint.setColor(0xCC0A1628);
            canvas.drawRoundRect(bx, fy + 26f * density,
                    bx + tw + 20f * density, fy + 52f * density,
                    10f * density, 10f * density, paint);
            canvas.drawText(msg, bx + 10f * density, fy + 44f * density, textPaint);
        }
    }

    private void drawAttribution(Canvas canvas, int w, int h) {
        String attr = style == STYLE_SATELLITE
                ? "Esri, Maxar, Earthstar Geographics"
                : style == STYLE_DARK
                ? "© OpenStreetMap contributors © CARTO"
                : "© OpenStreetMap contributors";
        float aw = textPaint.measureText(attr);
        paint.setColor(0x990A1628);
        canvas.drawRect(w - aw - 16f * density, h - 22f * density, w, h, paint);
        canvas.drawText(attr, w - aw - 8f * density, h - 7f * density, textPaint);
    }

    // ---------- Lifecycle ----------

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        lastFrameMs = 0;
        postOnAnimation(frameLoop);
    }

    @Override
    protected void onDetachedFromWindow() {
        attached = false;
        removeCallbacks(frameLoop);
        cancelCameraAnimation();
        if (markerAnimator != null) markerAnimator.cancel();
        flinging = false;
        pool.shutdownNow();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        windowVisible = visibility == VISIBLE;
        if (windowVisible && attached) {
            lastFrameMs = 0;
            postOnAnimation(frameLoop);
        }
    }
}
