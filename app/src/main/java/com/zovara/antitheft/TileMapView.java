package com.zovara.antitheft;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Minimal original slippy-map view (Phase 3). No WebView, no remote code:
 * only map tile images are downloaded.
 *  - Street: OpenStreetMap tiles (© OpenStreetMap contributors, ODbL)
 *  - Satellite: Esri World Imagery tiles (Esri, Maxar, Earthstar Geographics)
 * Attribution is drawn on the map and repeated in README/privacy policy.
 * Tile requests reveal the approximate map area (tile coordinates) to the
 * tile server — disclosed in the privacy policy. Tiles are cached in
 * memory only for this screen session.
 */
public class TileMapView extends View {

    private static final int TILE = 256;
    private double lat = 23.8103;   // Dhaka default until a fix is saved
    private double lng = 90.4125;
    private boolean hasFix = false;
    private int zoom = 16;
    private boolean satellite = false;

    private final Map<String, Bitmap> cache = new HashMap<>();
    private final Set<String> loading = new HashSet<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(4);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public TileMapView(Context ctx) {
        super(ctx);
        textPaint.setColor(Color.WHITE);
        textPaint.setTextSize(26f);
        setBackgroundColor(0xFF0D1D33);
    }

    public void setLocation(double lat, double lng) {
        this.lat = lat;
        this.lng = lng;
        this.hasFix = true;
        invalidate();
    }

    public boolean hasFix() { return hasFix; }
    public boolean isSatellite() { return satellite; }

    public void setSatellite(boolean satellite) {
        this.satellite = satellite;
        invalidate();
    }

    public void zoomIn() { if (zoom < 19) { zoom++; invalidate(); } }
    public void zoomOut() { if (zoom > 3) { zoom--; invalidate(); } }
    public int zoom() { return zoom; }

    private double worldX(double lng, int z) {
        return (lng + 180.0) / 360.0 * Math.pow(2, z) * TILE;
    }

    private double worldY(double lat, int z) {
        double rad = Math.toRadians(Math.max(-85.0511, Math.min(85.0511, lat)));
        return (1.0 - Math.log(Math.tan(rad) + 1.0 / Math.cos(rad)) / Math.PI)
                / 2.0 * Math.pow(2, z) * TILE;
    }

    private String tileUrl(int z, int x, int y) {
        if (satellite) {
            return "https://server.arcgisonline.com/ArcGIS/rest/services/"
                    + "World_Imagery/MapServer/tile/" + z + "/" + y + "/" + x;
        }
        return "https://tile.openstreetmap.org/" + z + "/" + x + "/" + y + ".png";
    }

    private void fetchTile(final String key, final int z, final int x, final int y) {
        synchronized (loading) {
            if (loading.contains(key) || cache.containsKey(key)) return;
            loading.add(key);
        }
        pool.execute(() -> {
            Bitmap bmp = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(tileUrl(z, x, y)).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent",
                        "ZovaraAntiTheft/1.2 (Android; contact: github.com/samiul-zovara)");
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
                    if (cache.size() > 120) cache.clear();
                    cache.put(key, bmp);
                }
            }
            postInvalidate();
        });
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w == 0 || h == 0) return;

        double cx = worldX(lng, zoom);
        double cy = worldY(lat, zoom);
        int maxTile = (1 << zoom) - 1;
        int x0 = (int) Math.floor((cx - w / 2.0) / TILE);
        int x1 = (int) Math.floor((cx + w / 2.0) / TILE);
        int y0 = (int) Math.floor((cy - h / 2.0) / TILE);
        int y1 = (int) Math.floor((cy + h / 2.0) / TILE);

        paint.setColor(0xFF132A47);
        for (int tx = x0; tx <= x1; tx++) {
            for (int ty = y0; ty <= y1; ty++) {
                float left = (float) (tx * TILE - (cx - w / 2.0));
                float top = (float) (ty * TILE - (cy - h / 2.0));
                int wrappedX = ((tx % (maxTile + 1)) + (maxTile + 1)) % (maxTile + 1);
                if (ty < 0 || ty > maxTile) {
                    canvas.drawRect(left, top, left + TILE, top + TILE, paint);
                    continue;
                }
                String key = (satellite ? "sat/" : "osm/") + zoom + "/" + wrappedX + "/" + ty;
                Bitmap bmp;
                synchronized (loading) { bmp = cache.get(key); }
                if (bmp != null) {
                    canvas.drawBitmap(bmp, left, top, null);
                } else {
                    canvas.drawRect(left, top, left + TILE, top + TILE, paint);
                    fetchTile(key, zoom, wrappedX, ty);
                }
            }
        }

        // Marker at centre (this phone).
        float mx = w / 2f;
        float my = h / 2f;
        paint.setColor(0x5534D399);
        canvas.drawCircle(mx, my, 34f, paint);
        paint.setColor(Color.WHITE);
        canvas.drawCircle(mx, my, 17f, paint);
        paint.setColor(0xFF16A34A);
        canvas.drawCircle(mx, my, 12f, paint);

        if (!hasFix) {
            String msg = "No location saved yet — tap Refresh location";
            float tw = textPaint.measureText(msg);
            paint.setColor(0xCC0A1628);
            canvas.drawRect(mx - tw / 2 - 16, my + 44, mx + tw / 2 + 16, my + 92, paint);
            canvas.drawText(msg, mx - tw / 2, my + 78, textPaint);
        }

        // Attribution (required by tile providers).
        String attr = satellite
                ? "Esri, Maxar, Earthstar Geographics"
                : "© OpenStreetMap contributors";
        float aw = textPaint.measureText(attr);
        paint.setColor(0x990A1628);
        canvas.drawRect(w - aw - 20, h - 40, w, h, paint);
        canvas.drawText(attr, w - aw - 10, h - 12, textPaint);
    }

    @Override
    protected void onDetachedFromWindow() {
        pool.shutdownNow();
        super.onDetachedFromWindow();
    }
}
