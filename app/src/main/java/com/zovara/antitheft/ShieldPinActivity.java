package com.zovara.antitheft;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;

/**
 * Full-screen Zovara PIN gate shown by the Accessibility Shield when it
 * detects the power menu, a Zovara uninstall / app-info / Device Admin
 * screen, or (optionally) the Settings app.
 *
 * Owner safety: the correct PIN always exits and grants a 90-second
 * grace window so the owner can finish what they were doing (shut down,
 * uninstall, change settings) without being re-challenged. "Cancel"
 * goes to the Home screen, which dismisses the blocked screen. There
 * is no attempt limit, so the owner can never be locked out by this
 * screen itself — but every wrong PIN is logged, alarms, and can take
 * an intruder selfie.
 */
public class ShieldPinActivity extends Activity {

    /** True while the gate is on screen, so the service does not stack gates. */
    public static volatile boolean showing = false;

    public static final String EXTRA_REASON = "shield_reason";
    public static final long GRACE_MS = 90_000L;

    private Ringtone alarmRingtone;
    private String reason = "shield";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getIntent() != null && getIntent().getStringExtra(EXTRA_REASON) != null) {
            reason = getIntent().getStringExtra(EXTRA_REASON);
        }
        buildUi();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getStringExtra(EXTRA_REASON) != null) {
            reason = intent.getStringExtra(EXTRA_REASON);
        }
        buildUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        showing = true;
    }

    @Override
    protected void onPause() {
        showing = false;
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopAlarm();
        super.onDestroy();
    }

    /** Back does not dismiss the gate; Cancel (Home) or the PIN does. */
    @Override
    public void onBackPressed() {
        Toast.makeText(this, "Enter your Zovara PIN, or tap Cancel to go Home.",
                Toast.LENGTH_SHORT).show();
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density + 0.5f);
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    private TextView text(String s, int sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(4), 0, dp(4));
        return t;
    }

    private String titleForReason() {
        switch (reason) {
            case "shutdown": return "Shutdown Guard";
            case "uninstall": return "Uninstall Guard";
            case "admin": return "Device Admin Guard";
            case "settings": return "Settings Lock";
            default: return "Zovara Shield";
        }
    }

    private String messageForReason() {
        switch (reason) {
            case "shutdown":
                return "Someone opened the power menu.\n"
                        + "Enter your Zovara PIN to allow shutdown/restart.";
            case "uninstall":
                return "Someone tried to uninstall or change Zovara.\n"
                        + "Enter your Zovara PIN to allow it.";
            case "admin":
                return "Someone tried to turn off Zovara Device Admin.\n"
                        + "Enter your Zovara PIN to allow it.";
            case "settings":
                return "Settings is locked by Zovara.\n"
                        + "Enter your Zovara PIN to open Settings.";
            default:
                return "Enter your Zovara PIN to continue.";
        }
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(MainActivity.NAVY);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        root.addView(logo, new LinearLayout.LayoutParams(dp(100), dp(100)));
        root.addView(text(titleForReason(), 28, MainActivity.WHITE, true));
        root.addView(text(messageForReason(), 16, MainActivity.MUTED, false));

        boolean hasPin = Store.prefs(this).contains("pin_hash");
        if (!hasPin) {
            // Safety: with no PIN the shield must never trap the owner.
            root.addView(text("No Zovara PIN is set yet, so the shield cannot "
                    + "check you. Set a PIN in the Protection tab.",
                    15, MainActivity.AMBER, true));
            Button open = button("Open Zovara — set PIN", MainActivity.GREEN_DARK);
            open.setOnClickListener(v -> {
                Intent i = new Intent(this, MainActivity.class);
                i.putExtra("open_tab", "Protection");
                startActivity(i);
                finish();
            });
            root.addView(open);
            Button home = button("Cancel — go Home", MainActivity.CARD);
            home.setOnClickListener(v -> goHome());
            root.addView(home);
            setContentView(root);
            return;
        }

        EditText pin = new EditText(this);
        pin.setHint("Zovara PIN");
        pin.setHintTextColor(MainActivity.MUTED);
        pin.setTextColor(MainActivity.WHITE);
        pin.setTextSize(20);
        pin.setGravity(Gravity.CENTER);
        pin.setBackground(rounded(0xFF0D1D33, 12));
        pin.setPadding(dp(14), dp(14), dp(14), dp(14));
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pp.setMargins(0, dp(16), 0, dp(6));
        pin.setLayoutParams(pp);
        root.addView(pin);

        Button unlock = button("Unlock", MainActivity.GREEN_DARK);
        unlock.setOnClickListener(v -> {
            String entered = pin.getText().toString().trim();
            String salt = Store.prefs(this).getString("pin_salt", "");
            String hash = Store.prefs(this).getString("pin_hash", "");
            if (!hash.isEmpty() && hash.equals(Store.hashPin(entered, salt))) {
                stopAlarm();
                Store.prefs(this).edit()
                        .putLong("shield_grace_until",
                                System.currentTimeMillis() + GRACE_MS)
                        .putInt("shield_wrong_count", 0)
                        .apply();
                Store.logEvent(this, "SHIELD",
                        titleForReason() + " unlocked by owner PIN (90s grace)");
                Toast.makeText(this, "Correct PIN. You have 90 seconds.",
                        Toast.LENGTH_SHORT).show();
                finish();
            } else {
                int count = Store.prefs(this).getInt("shield_wrong_count", 0) + 1;
                Store.prefs(this).edit().putInt("shield_wrong_count", count).apply();
                Store.logEvent(this, "WRONG PIN",
                        "Wrong PIN on " + titleForReason() + " screen (#" + count + ")");
                Toast.makeText(this, "Wrong PIN!", Toast.LENGTH_LONG).show();
                pin.setText("");
                startAlarm();
                if (Store.prefs(this).getBoolean("feat_selfie", true)) {
                    captureIntruderSelfie(root);
                }
            }
        });
        root.addView(unlock);

        Button cancel = button("Cancel — go Home", MainActivity.CARD);
        cancel.setOnClickListener(v -> {
            Store.logEvent(this, "SHIELD",
                    titleForReason() + " cancelled — went Home, action blocked");
            goHome();
        });
        root.addView(cancel);

        root.addView(text("Forgot your PIN? Zovara has no PIN recovery by design. "
                + "See the README emergency steps (Safe Mode) — do not share "
                + "your PIN with anyone.", 12, MainActivity.MUTED, false));

        setContentView(root);
    }

    private Button button(String label, int color) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(MainActivity.WHITE);
        b.setBackground(rounded(color, 16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        p.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(p);
        return b;
    }

    private void goHome() {
        stopAlarm();
        Intent home = new Intent(Intent.ACTION_MAIN);
        home.addCategory(Intent.CATEGORY_HOME);
        home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(home);
        finish();
    }

    // ---------- alarm (same approach as MainActivity) ----------

    private void startAlarm() {
        try {
            AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
            if (am != null) {
                am.setStreamVolume(AudioManager.STREAM_ALARM,
                        am.getStreamMaxVolume(AudioManager.STREAM_ALARM), 0);
            }
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            stopAlarm();
            alarmRingtone = RingtoneManager.getRingtone(this, uri);
            if (alarmRingtone != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    alarmRingtone.setLooping(true);
                }
                alarmRingtone.play();
            }
            Store.logEvent(this, "Loud alarm started: wrong PIN on " + titleForReason());
        } catch (Exception ignored) {}
    }

    private void stopAlarm() {
        try {
            if (alarmRingtone != null && alarmRingtone.isPlaying()) alarmRingtone.stop();
        } catch (Exception ignored) {}
        alarmRingtone = null;
    }

    // ---------- intruder selfie (legacy Camera API, front camera) ----------

    private void captureIntruderSelfie(LinearLayout root) {
        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {
            return; // Never request permissions from the shield screen.
        }
        try {
            int frontId = -1;
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.CameraInfo info = new Camera.CameraInfo();
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
                    frontId = i;
                    break;
                }
            }
            if (frontId < 0) return;
            final Camera camera = Camera.open(frontId);
            SurfaceView preview = new SurfaceView(this);
            FrameLayout holder = new FrameLayout(this);
            holder.addView(preview, new FrameLayout.LayoutParams(1, 1));
            root.addView(holder);
            preview.getHolder().addCallback(new SurfaceHolder.Callback() {
                @Override public void surfaceCreated(SurfaceHolder h) {
                    try {
                        camera.setPreviewDisplay(h);
                        camera.startPreview();
                        camera.takePicture(null, null, (data, cam) -> {
                            try {
                                String name = "intruder_" + System.currentTimeMillis() + ".jpg";
                                File file = new File(getFilesDir(), name);
                                try (FileOutputStream fos = new FileOutputStream(file)) {
                                    fos.write(data);
                                }
                                Store.prefs(ShieldPinActivity.this).edit()
                                        .putString("last_selfie", file.getAbsolutePath())
                                        .apply();
                                Store.logEvent(ShieldPinActivity.this,
                                        "Intruder selfie captured after wrong PIN on "
                                                + titleForReason() + ": " + name);
                            } catch (Exception ignored) {
                            } finally {
                                try { cam.stopPreview(); cam.release(); }
                                catch (Exception ignored) {}
                                root.removeView(holder);
                            }
                        });
                    } catch (Exception e) {
                        try { camera.release(); } catch (Exception ignored) {}
                        root.removeView(holder);
                    }
                }
                @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {}
                @Override public void surfaceDestroyed(SurfaceHolder h) {}
            });
        } catch (Exception ignored) {}
    }
}
