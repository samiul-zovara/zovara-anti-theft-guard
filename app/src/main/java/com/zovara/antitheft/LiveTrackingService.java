package com.zovara.antitheft;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;

/**
 * Opt-in live tracking foreground service (Phase 2).
 *
 * Started only after the owner reads the in-app disclosure and turns
 * Live Tracking ON in the Remote tab. Shows a permanent notification
 * while running (Android requires this) so tracking is never secret.
 * Location points go through {@link ZovaraBackend#publishLocation}:
 * local storage today, Firebase once cloud setup is complete.
 *
 * Battery note: updates every ~30 seconds / 25 metres while ON.
 * Turn it off when not needed to save battery.
 */
public class LiveTrackingService extends Service implements LocationListener {

    private static final String CHANNEL_ID = "zovara_live_tracking";
    private LocationManager locationManager;
    private final ZovaraBackend backend = new FirebaseBackend();

    public static void start(Context ctx) {
        Intent i = new Intent(ctx, LiveTrackingService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ctx.startForegroundService(i);
        } else {
            ctx.startService(i);
        }
    }

    public static void stop(Context ctx) {
        ctx.stopService(new Intent(ctx, LiveTrackingService.class));
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        createChannel();
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_IMMUTABLE);
        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Zovara Live Tracking is ON")
                .setContentText("Your location is being shared with your paired phone. "
                        + "Tap to open Zovara and turn it off.")
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true)
                .build();
        startForeground(42, notification);

        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            Store.logEvent(this, "Live tracking stopped: location permission missing");
            stopSelf();
            return START_NOT_STICKY;
        }
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (locationManager != null) {
            try {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER, 30_000L, 25f, this);
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER, 30_000L, 25f, this);
                Location last = locationManager.getLastKnownLocation(
                        LocationManager.GPS_PROVIDER);
                if (last != null) onLocationChanged(last);
            } catch (Exception e) {
                Store.logEvent(this, "Live tracking error: " + e.getMessage());
            }
        }
        Store.logEvent(this, "Live tracking started");
        return START_STICKY;
    }

    @Override public void onLocationChanged(Location location) {
        backend.publishLocation(this, location);
        // Phase 4: Low Battery Guard also checks during live tracking,
        // so the 10% last-location save happens even with the app closed.
        LowBatteryReceiver.checkNow(this);
    }

    @Override public void onProviderEnabled(String provider) {}
    @Override public void onProviderDisabled(String provider) {}
    @Override public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override public void onDestroy() {
        if (locationManager != null) locationManager.removeUpdates(this);
        Store.logEvent(this, "Live tracking stopped");
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }

    private void createChannel() {
        NotificationManager nm = (NotificationManager)
                getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL_ID) == null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "Zovara Live Tracking",
                    NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Shows while Zovara live tracking is on");
            nm.createNotificationChannel(channel);
        }
    }
}
