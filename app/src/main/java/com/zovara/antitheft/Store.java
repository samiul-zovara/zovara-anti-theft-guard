package com.zovara.antitheft;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Small local storage helper (SharedPreferences). */
public final class Store {

    private Store() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("zovara", Context.MODE_PRIVATE);
    }

    public static String hashPin(String pin, String salt) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] out = md.digest((salt + ":" + pin).getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : out) sb.append(String.format(Locale.US, "%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** Typed security event for the Phase 4 trigger history. */
    public static void logEvent(Context ctx, String type, String message) {
        logEvent(ctx, "[" + type + "] " + message);
    }

    public static void logEvent(Context ctx, String message) {
        SharedPreferences p = prefs(ctx);
        String time = new SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH).format(new Date());
        String old = p.getString("events", "");
        String updated = time + " — " + message + (old.isEmpty() ? "" : "\n" + old);
        // Keep the log bounded.
        if (updated.length() > 12000) updated = updated.substring(0, 12000);
        p.edit().putString("events", updated).apply();
    }

    // ---------- location fix, trail, home geofence (map upgrade) ----------

    private static final int MAX_TRAIL_POINTS = 500;
    private static final float MIN_TRAIL_MOVE_M = 10f;

    /**
     * Central save for every location fix (manual refresh, live
     * tracking, Fake Power Off, low battery). Stores last position +
     * accuracy/speed/bearing, appends to the on-device trail, and
     * checks the home geofence. Returns the display text.
     */
    public static String saveLocation(Context ctx, Location loc) {
        String when = new SimpleDateFormat("dd MMM, HH:mm:ss", Locale.ENGLISH)
                .format(new Date(loc.getTime()));
        String text = String.format(Locale.US, "%.6f, %.6f (%s)",
                loc.getLatitude(), loc.getLongitude(), when);
        SharedPreferences.Editor e = prefs(ctx).edit()
                .putString("last_location", text)
                .putString("last_lat", String.valueOf(loc.getLatitude()))
                .putString("last_lng", String.valueOf(loc.getLongitude()))
                .putLong("last_loc_time", loc.getTime())
                .putFloat("last_accuracy_m",
                        loc.hasAccuracy() ? loc.getAccuracy() : -1f)
                .putFloat("last_speed_ms",
                        loc.hasSpeed() ? loc.getSpeed() : -1f)
                .putFloat("last_bearing_deg",
                        loc.hasBearing() ? loc.getBearing() : -1f);
        e.apply();
        addTrailPoint(ctx, loc.getLatitude(), loc.getLongitude(), loc.getTime());
        checkGeofence(ctx, loc.getLatitude(), loc.getLongitude());
        return text;
    }

    /** Trail stored as "lat,lng,time;lat,lng,time;..." (oldest first). */
    public static void addTrailPoint(Context ctx, double lat, double lng, long timeMs) {
        SharedPreferences p = prefs(ctx);
        List<double[]> points = trailPoints(ctx);
        if (!points.isEmpty()) {
            double[] last = points.get(points.size() - 1);
            float[] dist = new float[1];
            Location.distanceBetween(last[0], last[1], lat, lng, dist);
            // Skip jitter: tiny move AND very recent point.
            if (dist[0] < MIN_TRAIL_MOVE_M && timeMs - (long) last[2] < 60_000L) {
                return;
            }
        }
        points.add(new double[]{lat, lng, timeMs});
        while (points.size() > MAX_TRAIL_POINTS) points.remove(0);
        StringBuilder sb = new StringBuilder();
        for (double[] pt : points) {
            if (sb.length() > 0) sb.append(';');
            sb.append(String.format(Locale.US, "%.6f,%.6f,%d",
                    pt[0], pt[1], (long) pt[2]));
        }
        p.edit().putString("location_trail", sb.toString()).apply();
    }

    public static List<double[]> trailPoints(Context ctx) {
        List<double[]> out = new ArrayList<>();
        String raw = prefs(ctx).getString("location_trail", "");
        if (raw.isEmpty()) return out;
        for (String part : raw.split(";")) {
            String[] f = part.split(",");
            if (f.length != 3) continue;
            try {
                out.add(new double[]{
                        Double.parseDouble(f[0]),
                        Double.parseDouble(f[1]),
                        Long.parseLong(f[2])});
            } catch (Exception ignored) {}
        }
        return out;
    }

    public static void clearTrail(Context ctx) {
        prefs(ctx).edit().remove("location_trail").apply();
    }

    /** Home point {lat, lng} or null if not set. */
    public static double[] homePoint(Context ctx) {
        SharedPreferences p = prefs(ctx);
        String la = p.getString("home_lat", "");
        String lo = p.getString("home_lng", "");
        if (la.isEmpty() || lo.isEmpty()) return null;
        try {
            return new double[]{Double.parseDouble(la), Double.parseDouble(lo)};
        } catch (Exception e) {
            return null;
        }
    }

    public static float distanceFromHomeM(Context ctx, double lat, double lng) {
        double[] home = homePoint(ctx);
        if (home == null) return -1f;
        float[] dist = new float[1];
        Location.distanceBetween(home[0], home[1], lat, lng, dist);
        return dist[0];
    }

    /**
     * Simple home geofence: when enabled and a fix lands outside the
     * chosen radius after being inside, log a [GEOFENCE] alert and
     * post a notification. Returning inside logs that too. State is
     * kept in prefs so it fires once per crossing, not per fix.
     */
    public static void checkGeofence(Context ctx, double lat, double lng) {
        SharedPreferences p = prefs(ctx);
        if (!p.getBoolean("feat_geofence", false)) return;
        float dist = distanceFromHomeM(ctx, lat, lng);
        if (dist < 0) return;
        int radius = p.getInt("geofence_radius_m", 500);
        boolean outside = dist > radius;
        boolean wasOutside = p.getBoolean("geofence_outside", false);
        boolean known = p.contains("geofence_outside");
        if (outside && (!known || !wasOutside)) {
            String msg = String.format(Locale.US,
                    "Phone left home area: %.0f m from home (radius %d m)",
                    dist, radius);
            logEvent(ctx, "GEOFENCE", msg);
            notifyAlert(ctx, "Zovara: phone left home area", msg);
        } else if (!outside && known && wasOutside) {
            logEvent(ctx, "GEOFENCE",
                    String.format(Locale.US, "Phone back inside home area (%.0f m)", dist));
        }
        p.edit().putBoolean("geofence_outside", outside).apply();
    }

    private static void notifyAlert(Context ctx, String title, String body) {
        try {
            NotificationManager nm = (NotificationManager)
                    ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channelId = "zovara_alerts";
            if (nm.getNotificationChannel(channelId) == null) {
                NotificationChannel channel = new NotificationChannel(
                        channelId, "Zovara Alerts",
                        NotificationManager.IMPORTANCE_HIGH);
                channel.setDescription("Anti-theft alerts such as leaving the home area");
                nm.createNotificationChannel(channel);
            }
            Intent open = new Intent(ctx, MainActivity.class);
            open.putExtra("open_tab", "Track");
            PendingIntent pi = PendingIntent.getActivity(ctx, 7, open,
                    PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
            Notification n = new Notification.Builder(ctx, channelId)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setSmallIcon(R.drawable.ic_launcher)
                    .setContentIntent(pi)
                    .setAutoCancel(true)
                    .build();
            nm.notify(77, n);
        } catch (Exception ignored) {}
    }
}
