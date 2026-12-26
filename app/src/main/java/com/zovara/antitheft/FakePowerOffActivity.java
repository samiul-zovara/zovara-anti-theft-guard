package com.zovara.antitheft;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Fake Power Off (Phase 4): a decoy "shutting down" screen that fades
 * to black and looks like the phone is off, while Zovara quietly saves
 * the current location and logs the event. The owner exits with a
 * double-tap (or long-press) followed by the Zovara PIN.
 *
 * Honest Android limit: a normal app cannot intercept the real
 * hardware power menu or block a real shutdown. That would need an
 * Accessibility Service (high Google Play policy risk — Zovara
 * deliberately does NOT use one) or Device Owner mode. This decoy is
 * triggered by the owner from the Protection tab or the home-screen
 * app shortcut ("Fake Power Off").
 */
public class FakePowerOffActivity extends Activity {

    private final Handler handler = new Handler(Looper.getMainLooper());
    private long lastTapAt = 0;
    private boolean black = false;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Full-screen, keep screen on, hide system bars like a shutdown.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);

        saveLocationSilently();
        Store.logEvent(this, "FAKE POWER OFF", "Fake Power Off screen shown");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.BLACK);

        TextView label = new TextView(this);
        label.setText("Shutting down…");
        label.setTextColor(0xFFCCCCCC);
        label.setTextSize(18);
        label.setGravity(Gravity.CENTER);
        root.addView(label);

        ProgressBar spinner = new ProgressBar(this);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        sp.setMargins(0, 48, 0, 0);
        spinner.setLayoutParams(sp);
        root.addView(spinner);

        root.setOnClickListener(v -> {
            long now = System.currentTimeMillis();
            if (black && now - lastTapAt < 450) {
                promptPin();
            }
            lastTapAt = now;
        });
        root.setOnLongClickListener(v -> {
            if (black) promptPin();
            return true;
        });
        setContentView(root);

        // After ~2.5s the "shutdown" finishes: pure black, looks off.
        handler.postDelayed(() -> {
            label.setVisibility(View.GONE);
            spinner.setVisibility(View.GONE);
            black = true;
            try {
                WindowManager.LayoutParams lp = getWindow().getAttributes();
                lp.screenBrightness = 0.01f;
                getWindow().setAttributes(lp);
            } catch (Exception ignored) {}
        }, 2500);
    }

    @Override public void onBackPressed() {
        // Swallow Back while the decoy is up; owner exits via PIN.
        if (black) promptPin();
    }

    private void promptPin() {
        if (!Store.prefs(this).contains("pin_hash")) {
            Store.logEvent(this, "FAKE POWER OFF", "Exited (no PIN set)");
            finish();
            return;
        }
        EditText pin = new EditText(this);
        pin.setHint("Owner PIN");
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setGravity(Gravity.CENTER);
        new AlertDialog.Builder(this)
                .setTitle("Zovara")
                .setView(pin)
                .setPositiveButton("Unlock", (d, w) -> {
                    String entered = pin.getText().toString().trim();
                    String salt = Store.prefs(this).getString("pin_salt", "");
                    String hash = Store.prefs(this).getString("pin_hash", "");
                    if (!hash.isEmpty() && hash.equals(Store.hashPin(entered, salt))) {
                        Store.logEvent(this, "FAKE POWER OFF",
                                "Exited by owner PIN");
                        finish();
                    } else {
                        Store.logEvent(this, "WRONG PIN",
                                "Wrong PIN on Fake Power Off screen");
                        Toast.makeText(this, "Wrong PIN!", Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveLocationSilently() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED
                && checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        try {
            LocationManager lm = (LocationManager)
                    getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return;
            Location best = null;
            for (String provider : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
            if (best != null) {
                String when = new SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH)
                        .format(new Date(best.getTime()));
                String text = String.format(Locale.US, "%.6f, %.6f (%s)",
                        best.getLatitude(), best.getLongitude(), when);
                Store.prefs(this).edit()
                        .putString("last_location", text)
                        .putString("last_lat", String.valueOf(best.getLatitude()))
                        .putString("last_lng", String.valueOf(best.getLongitude()))
                        .putLong("last_loc_time", best.getTime())
                        .apply();
                Store.logEvent(this, "FAKE POWER OFF",
                        "Location saved silently: " + text);
            }
        } catch (Exception ignored) {}
    }

    @Override protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
