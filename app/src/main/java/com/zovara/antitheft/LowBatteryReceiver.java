package com.zovara.antitheft;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.BatteryManager;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Low Battery Guard (Phase 4): when the battery falls to 10% or below
 * while not charging, Zovara saves the last known location, logs a
 * typed security event, posts a notification, and shows an alert card
 * on the Track tab — once per discharge cycle.
 *
 * Triggers: ACTION_BATTERY_LOW / BATTERY_OKAY / POWER_CONNECTED via the
 * manifest, ACTION_BATTERY_CHANGED registered dynamically while the app
 * is open (Android does not allow BATTERY_CHANGED in the manifest), and
 * a check on app start / during live tracking. No new permissions.
 */
public class LowBatteryReceiver extends BroadcastReceiver {

    public static final int THRESHOLD_PCT = 10;
    private static final String CHANNEL_ID = "zovara_low_battery";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();
        if (Intent.ACTION_BATTERY_OKAY.equals(action)
                || Intent.ACTION_POWER_CONNECTED.equals(action)) {
            resetCycle(context);
            return;
        }
        // BATTERY_LOW or BATTERY_CHANGED: evaluate current level.
        checkNow(context);
    }

    /** Evaluate the sticky battery intent and fire the guard if needed. */
    public static void checkNow(Context ctx) {
        Intent battery = ctx.registerReceiver(null,
                new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (battery == null) return;
        int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int plugged = battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        if (level < 0 || scale <= 0) return;
        int pct = Math.round(level * 100f / scale);
        boolean charging = plugged != 0;
        if (charging || pct > THRESHOLD_PCT + 5) {
            resetCycle(ctx);
            return;
        }
        if (pct <= THRESHOLD_PCT) fire(ctx, pct);
    }

    private static void resetCycle(Context ctx) {
        Store.prefs(ctx).edit().putBoolean("low_battery_alerted", false).apply();
    }

    private static void fire(Context ctx, int pct) {
        SharedPreferences p = Store.prefs(ctx);
        if (!p.getBoolean("feat_low_battery", true)) return;
        if (p.getBoolean("low_battery_alerted", false)) return; // once per cycle
        p.edit().putBoolean("low_battery_alerted", true).apply();

        // Save last known location (only if permission already granted).
        String gpsText = "no GPS saved (location permission not granted)";
        Location loc = lastKnown(ctx);
        SharedPreferences.Editor e = p.edit()
                .putLong("low_battery_alert_time", System.currentTimeMillis())
                .putInt("low_battery_alert_pct", pct)
                .putBoolean("low_battery_alert_dismissed", false);
        if (loc != null) {
            String when = new SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH)
                    .format(new Date(loc.getTime()));
            String text = String.format(Locale.US, "%.6f, %.6f (%s)",
                    loc.getLatitude(), loc.getLongitude(), when);
            e.putString("last_location", text)
             .putString("last_lat", String.valueOf(loc.getLatitude()))
             .putString("last_lng", String.valueOf(loc.getLongitude()))
             .putLong("last_loc_time", loc.getTime())
             .putString("low_battery_lat", String.valueOf(loc.getLatitude()))
             .putString("low_battery_lng", String.valueOf(loc.getLongitude()));
            gpsText = text;
        }
        e.apply();
        Store.logEvent(ctx, "LOW BATTERY",
                "Battery " + pct + "% — last location saved: " + gpsText);
        notify(ctx, pct, gpsText);
    }

    private static Location lastKnown(Context ctx) {
        if (ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return null;
        }
        try {
            LocationManager lm = (LocationManager)
                    ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return null;
            Location best = null;
            for (String provider : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            return best;
        } catch (Exception ex) {
            return null;
        }
    }

    private static void notify(Context ctx, int pct, String gpsText) {
        NotificationManager nm = (NotificationManager)
                ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Zovara Low Battery Guard",
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Warns at 10% battery and saves last location");
            nm.createNotificationChannel(channel);
        }
        Intent open = new Intent(ctx, MainActivity.class);
        open.putExtra("open_tab", "Track");
        PendingIntent pi = PendingIntent.getActivity(ctx, 7, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(ctx, CHANNEL_ID)
                .setContentTitle("Zovara: battery " + pct + "%")
                .setContentText("Last location saved: " + gpsText)
                .setStyle(new Notification.BigTextStyle()
                        .bigText("Battery is almost empty. Zovara saved the last "
                                + "known location: " + gpsText
                                + ". Charge the phone soon."))
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentIntent(pi)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(43, n);
        } catch (Exception ignored) {
            // Notification permission not granted on Android 13+; the
            // alert card + history entry still record the event.
        }
    }
}
