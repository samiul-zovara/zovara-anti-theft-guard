package com.zovara.antitheft;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.Camera;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.GnssStatus;
import android.location.LocationManager;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.provider.Settings;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.telephony.TelephonyManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.UUID;

/**
 * Zovara: Anti-Theft Guard — Phase 1 local protection + Phase 2
 * foundation (pairing, opt-in live tracking, remote command queue).
 * Cloud sync goes live only after Firebase setup; until then the Remote
 * tab honestly runs in local test mode. Phase 4 adds Low Battery
 * Guard, GPS satellite check, Fake Power Off decoy, PIN-gated
 * settings, and a typed trigger history. No SMS/call-log
 * permissions, and deliberately no Accessibility Service (Play risk).
 */
public class MainActivity extends Activity {

    static final int NAVY = 0xFF0A1628;
    static final int CARD = 0xFF12233F;
    static final int GREEN = 0xFF22C55E;
    static final int GREEN_DARK = 0xFF15803D;
    static final int WHITE = 0xFFFFFFFF;
    static final int MUTED = 0xFF9FB3C8;
    static final int RED = 0xFFEF4444;
    static final int AMBER = 0xFFF59E0B;

    private LinearLayout content;
    private String currentTab = "Home";
    private Ringtone alarmRingtone;
    private boolean alarmPlaying = false;
    private SensorManager sensorManager;
    private SensorEventListener motionListener;
    private boolean motionArmed = false;
    private float[] lastAccel = null;
    private BroadcastReceiver powerReceiver;
    private boolean chargerArmed = false;
    private int wrongPinCount = 0;
    private final ZovaraBackend backend = new FirebaseBackend();
    private BroadcastReceiver batteryReceiver;
    private boolean switchGateBusy = false;

    private SharedPreferences prefs() { return Store.prefs(this); }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildShell();
        String openTab = getIntent() == null ? null
                : getIntent().getStringExtra("open_tab");
        showTab(openTab == null ? "Home" : openTab);
        checkSimOnStart();
        LowBatteryReceiver.checkNow(this);
        registerBatteryReceiver();
        installFakePowerOffShortcut();
        if (getIntent() != null && getIntent().getBooleanExtra("usb_guard_prompt", false)) {
            showUsbGuardScreen();
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent != null && intent.getStringExtra("open_tab") != null) {
            buildShell();
            showTab(intent.getStringExtra("open_tab"));
        }
        if (intent != null && intent.getBooleanExtra("usb_guard_prompt", false)) {
            showUsbGuardScreen();
        }
    }

    @Override
    protected void onDestroy() {
        stopAlarm();
        disarmMotion();
        disarmCharger();
        stopSatelliteCheck();
        if (batteryReceiver != null) {
            try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
            batteryReceiver = null;
        }
        super.onDestroy();
    }

    // ---------- shell & UI helpers ----------

    private void buildShell() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(14), dp(16), dp(8));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(52), dp(52));
        logo.setLayoutParams(lp);
        header.addView(logo);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(text("Zovara", 26, WHITE, true));
        titles.addView(text("Anti-Theft Guard", 14, GREEN, true));
        titles.addView(text("Even if your phone is stolen, Zovara stands guard.", 12, MUTED, false));
        header.addView(titles);
        root.addView(header);

        HorizontalScrollView tabScroll = new HorizontalScrollView(this);
        tabScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout tabs = new LinearLayout(this);
        tabs.setOrientation(LinearLayout.HORIZONTAL);
        tabs.setPadding(dp(12), dp(6), dp(12), dp(6));
        String[] names = {"Home", "Track", "Protection", "Remote", "History", "Thief Test", "Contacts", "Play Store"};
        for (String name : names) {
            Button b = new Button(this);
            b.setText(name);
            b.setAllCaps(false);
            b.setTextSize(15);
            b.setTextColor(WHITE);
            b.setBackground(rounded(name.equals(currentTab) ? GREEN_DARK : CARD, 24));
            LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, dp(46));
            bp.setMargins(dp(4), 0, dp(4), 0);
            b.setLayoutParams(bp);
            b.setPadding(dp(18), 0, dp(18), 0);
            final String target = name;
            b.setOnClickListener(v -> { currentTab = target; buildShellRefresh(); });
            tabs.addView(b);
        }
        tabScroll.addView(tabs);
        root.addView(tabScroll);

        ScrollView scroll = new ScrollView(this);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(8), dp(16), dp(28));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);
    }

    private void buildShellRefresh() {
        buildShell();
        showTab(currentTab);
    }

    private void showTab(String tab) {
        if (!"Track".equals(tab)) stopSatelliteCheck();
        currentTab = tab;
        content.removeAllViews();
        switch (tab) {
            case "Track": trackTab(); break;
            case "Protection": protectionTab(); break;
            case "Remote": remoteTab(); break;
            case "History": historyTab(); break;
            case "Thief Test": thiefTestTab(); break;
            case "Contacts": contactsTab(); break;
            case "Play Store": playStoreTab(); break;
            default: homeTab(); break;
        }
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
        t.setPadding(0, dp(2), 0, dp(2));
        return t;
    }

    private LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackground(rounded(CARD, 18));
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(6), 0, dp(6));
        c.setLayoutParams(p);
        content.addView(c);
        return c;
    }

    private Button bigButton(LinearLayout parent, String label, int color, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(WHITE);
        b.setBackground(rounded(color, 16));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        p.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(p);
        b.setOnClickListener(click);
        parent.addView(b);
        return b;
    }

    private EditText input(LinearLayout parent, String hint, String value, boolean numeric) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(MUTED);
        e.setText(value == null ? "" : value);
        e.setTextColor(WHITE);
        e.setTextSize(16);
        e.setBackground(rounded(0xFF0D1D33, 12));
        e.setPadding(dp(14), dp(12), dp(14), dp(12));
        if (numeric) e.setInputType(InputType.TYPE_CLASS_NUMBER);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.setMargins(0, dp(5), 0, dp(5));
        e.setLayoutParams(p);
        parent.addView(e);
        return e;
    }

    private void switchRow(LinearLayout parent, String label, String sub, String key, boolean def) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, dp(8));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.addView(text(label, 16, WHITE, true));
        if (sub != null) texts.addView(text(sub, 13, MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Switch sw = new Switch(this);
        sw.setChecked(prefs().getBoolean(key, def));
        sw.setOnCheckedChangeListener((v, checked) -> {
            if (switchGateBusy) return;
            // Phase 4 self-protection: turning a guard OFF needs the PIN.
            if (!checked && key.startsWith("feat_") && prefs().contains("pin_hash")) {
                switchGateBusy = true;
                sw.setChecked(true);
                switchGateBusy = false;
                requirePin("turn off " + label, () -> {
                    prefs().edit().putBoolean(key, false).apply();
                    Store.logEvent(this, "SETTINGS", label + " turned OFF (PIN confirmed)");
                    buildShellRefresh();
                });
                return;
            }
            prefs().edit().putBoolean(key, checked).apply();
            Store.logEvent(this, label + (checked ? " turned ON" : " turned OFF"));
        });
        row.addView(sw);
        parent.addView(row);
    }

    private void checkRow(LinearLayout parent, String label, String key) {
        CheckBox cb = new CheckBox(this);
        cb.setText(label);
        cb.setTextColor(WHITE);
        cb.setTextSize(15);
        cb.setPadding(dp(4), dp(8), 0, dp(8));
        cb.setChecked(prefs().getBoolean(key, false));
        cb.setOnCheckedChangeListener((v, checked) ->
                prefs().edit().putBoolean(key, checked).apply());
        parent.addView(cb);
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }

    private void infoDialog(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    // ---------- protection score ----------

    private int protectionScore() {
        SharedPreferences p = prefs();
        int score = 0;
        if (p.contains("pin_hash")) score += 20;
        if (!p.getString("trusted_phone", "").isEmpty()) score += 15;
        if (!p.getString("imei", "").isEmpty()) score += 10;
        if (isAdminActive()) score += 20;
        if (hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) score += 15;
        if (!p.getString("sim_fingerprint", "").isEmpty()) score += 10;
        int frp = 0;
        String[] frpKeys = {"frp_google", "frp_lock", "frp_2step", "frp_findmy", "frp_theft", "frp_recovery"};
        for (String k : frpKeys) if (p.getBoolean(k, false)) frp++;
        score += (int) Math.round(frp * 10.0 / frpKeys.length);
        return Math.min(score, 100);
    }

    // ---------- Home tab ----------

    private void homeTab() {
        LinearLayout score = card();
        int s = protectionScore();
        score.addView(text("Protection score", 15, MUTED, true));
        score.addView(text(s + "%", 44, s >= 70 ? GREEN : AMBER, true));
        score.addView(text(s >= 70 ? "Your phone is well protected."
                : "Finish the setup below to protect your phone fully.", 15, WHITE, false));
        score.addView(text("Z means zero chance for thieves.", 13, MUTED, false));

        LinearLayout lost = card();
        lost.addView(text("Lost Mode", 18, WHITE, true));
        lost.addView(text("Shows a lock message with your trusted contact number. "
                + "In Phase 2 you will turn this on remotely from another phone.", 14, MUTED, false));
        bigButton(lost, "Turn on Lost Mode", RED, v -> showLostMode());

        LinearLayout quick = card();
        quick.addView(text("Quick actions", 18, WHITE, true));
        bigButton(quick, alarmPlaying ? "Stop loud alarm" : "Play loud alarm", GREEN_DARK,
                v -> { if (alarmPlaying) stopAlarm(); else startAlarm("Manual alarm test"); buildShellRefresh(); });
        bigButton(quick, "Show my location", CARD, v -> fetchLocation());
        bigButton(quick, "Lock phone now (Device Admin)", CARD, v -> lockNow());
        String lastLoc = prefs().getString("last_location", "");
        if (!lastLoc.isEmpty()) quick.addView(text("Last saved location: " + lastLoc, 13, MUTED, false));

        LinearLayout events = card();
        events.addView(text("Recent activity", 18, WHITE, true));
        String log = prefs().getString("events", "");
        events.addView(text(log.isEmpty() ? "No activity yet. Turn on protection features to see events here."
                : log, 13, MUTED, false));
        bigButton(events, "View trigger history", GREEN_DARK,
                v -> { buildShell(); showTab("History"); });
        bigButton(events, "Clear activity log", CARD, v -> clearHistory());
    }

    // ---------- Protection tab ----------

    private void protectionTab() {
        LinearLayout pin = card();
        pin.addView(text("Zovara PIN", 18, WHITE, true));
        pin.addView(text(prefs().contains("pin_hash")
                ? "PIN is set. It protects Lost Mode exit and app settings."
                : "Set a 4-6 digit PIN. It protects Lost Mode exit and app settings.", 14, MUTED, false));
        bigButton(pin, prefs().contains("pin_hash") ? "Change PIN" : "Set PIN", GREEN_DARK,
                v -> {
                    if (prefs().contains("pin_hash")) {
                        requirePin("change the Zovara PIN", this::setPinDialog);
                    } else {
                        setPinDialog();
                    }
                });

        LinearLayout guards = card();
        guards.addView(text("Guards", 18, WHITE, true));
        guards.addView(text("Motion and charger guards work while Zovara is open and armed. "
                + "Background guard service comes in Phase 2.", 13, MUTED, false));
        bigButton(guards, motionArmed ? "Motion alarm: ARMED (tap to disarm)" : "Arm motion alarm",
                motionArmed ? RED : GREEN_DARK,
                v -> { if (motionArmed) disarmMotion(); else armMotion(); buildShellRefresh(); });
        bigButton(guards, chargerArmed ? "Charger alarm: ARMED (tap to disarm)" : "Arm charger-unplug alarm",
                chargerArmed ? RED : GREEN_DARK,
                v -> { if (chargerArmed) disarmCharger(); else armCharger(); buildShellRefresh(); });
        switchRow(guards, "Wrong-PIN intruder selfie",
                "Take a front-camera photo after wrong PIN entries in Zovara", "feat_selfie", true);
        switchRow(guards, "SIM change alert",
                "Warn if the SIM fingerprint changes", "feat_sim", true);
        switchRow(guards, "USB Guard",
                "Ask for Zovara PIN when a USB cable/charger is connected. "
                        + "Set your PIN first. Note: a normal app cannot fully block "
                        + "file transfer (MTP) or USB debugging without Device Owner — "
                        + "USB Guard locks the screen, alarms on wrong PIN, and logs.",
                "feat_usb_guard", false);
        switchRow(guards, "Low Battery Guard",
                "At 10% battery (not charging) Zovara saves the last location, "
                        + "posts a notification, and shows an alert card on the Track tab. "
                        + "Once per discharge cycle.",
                "feat_low_battery", true);
        switchRow(guards, "Fake Power Off",
                "Decoy shutdown screen that fades to black and silently saves location. "
                        + "Exit: double-tap, then enter your PIN. Honest limit: Zovara cannot "
                        + "intercept the real hardware power menu without an Accessibility "
                        + "Service or Device Owner — Zovara deliberately uses neither "
                        + "(Play policy risk). Trigger it here or from the home-screen "
                        + "app shortcut (long-press the Zovara icon).",
                "feat_fake_poweroff", false);
        bigButton(guards, "Test Fake Power Off now", CARD, v -> {
            if (!prefs().getBoolean("feat_fake_poweroff", false)) {
                toast("Turn on Fake Power Off first, then test it.");
                return;
            }
            startActivity(new Intent(this, FakePowerOffActivity.class));
        });

        LinearLayout admin = card();
        admin.addView(text("Device Admin", 18, WHITE, true));
        admin.addView(text(isAdminActive()
                ? "Active. Zovara can lock the phone immediately and notice failed unlock attempts."
                : "Not active. Turn it on so Zovara can lock the phone immediately if it is stolen.",
                14, MUTED, false));
        if (!isAdminActive()) {
            bigButton(admin, "Activate Device Admin", GREEN_DARK, v -> requestAdmin());
        } else {
            bigButton(admin, "Lock phone now", RED, v -> lockNow());
        }
        int failed = prefs().getInt("failed_unlocks", 0);
        if (failed > 0) admin.addView(text("Failed unlock attempts: " + failed, 14, AMBER, true));

        LinearLayout sim = card();
        sim.addView(text("SIM protection", 18, WHITE, true));
        String fp = prefs().getString("sim_fingerprint", "");
        sim.addView(text(fp.isEmpty()
                ? "Save your current SIM fingerprint. If a thief changes the SIM, Zovara will warn on next open."
                : "Saved SIM: " + fp, 14, MUTED, false));
        bigButton(sim, fp.isEmpty() ? "Save current SIM" : "Check SIM now", GREEN_DARK,
                v -> checkSim(true));

        LinearLayout loc = card();
        loc.addView(text("Location", 18, WHITE, true));
        String lastLoc = prefs().getString("last_location", "");
        loc.addView(text(lastLoc.isEmpty() ? "No location saved yet." : "Last saved: " + lastLoc, 14, MUTED, false));
        bigButton(loc, "Get current location", GREEN_DARK, v -> fetchLocation());

        LinearLayout appLock = card();
        appLock.addView(text("App lock list", 18, WHITE, true));
        appLock.addView(text("Zovara's own sensitive settings are PIN-protected now: "
                + "turning guards off, changing the PIN, unpairing, stopping live "
                + "tracking, and clearing history all ask for your PIN.\n\n"
                + "Locking OTHER apps (including Settings) honestly needs Usage "
                + "Access or an Accessibility Service on Android. Zovara will not "
                + "use Accessibility (Google Play restricts it heavily). Your app "
                + "choices below are saved; Usage-Access enforcement is planned "
                + "with a clear disclosure and is OFF by default.", 13, MUTED, false));
        switchRow(appLock, "bKash", null, "lock_bkash", false);
        switchRow(appLock, "WhatsApp", null, "lock_whatsapp", false);
        switchRow(appLock, "Gallery", null, "lock_gallery", false);
        switchRow(appLock, "Banking apps", null, "lock_bank", false);
        switchRow(appLock, "Messenger", null, "lock_messenger", false);
        switchRow(appLock, "Settings app", null, "lock_settings", false);
        appLock.addView(text("Usage Access: " + (hasUsageAccess() ? "granted" : "not granted")
                + " (only needed for future other-app lock enforcement)", 13, MUTED, false));
        bigButton(appLock, "Open Usage Access settings", CARD, v -> {
            try {
                startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            } catch (Exception e) {
                toast("Usage Access settings not available on this phone");
            }
        });

        LinearLayout frp = card();
        frp.addView(text("Factory Reset Protection checklist", 18, WHITE, true));
        frp.addView(text("If a thief factory-resets the phone, Zovara is removed — but these steps "
                + "make the phone useless to them.", 13, MUTED, false));
        checkRow(frp, "Google account signed in on this phone", "frp_google");
        checkRow(frp, "Strong screen lock (PIN / pattern / fingerprint)", "frp_lock");
        checkRow(frp, "Google 2-Step Verification turned on", "frp_2step");
        checkRow(frp, "Find My Device turned on", "frp_findmy");
        checkRow(frp, "Android Theft Protection turned on (if available)", "frp_theft");
        checkRow(frp, "Recovery phone and email added to Google account", "frp_recovery");
        checkRow(frp, "IMEI saved in Zovara (Contacts tab)", "frp_imei");
        checkRow(frp, "Phone box / receipt kept safely", "frp_box");
    }

    // ---------- Thief Test tab ----------

    private void thiefTestTab() {
        LinearLayout intro = card();
        intro.addView(text("Thief Test", 20, WHITE, true));
        intro.addView(text("Pretend to be the thief and see how Zovara reacts. "
                + "Alarm, PIN pad and selfie are real; SIM/factory-reset scenarios are simulations.",
                14, MUTED, false));

        LinearLayout t = card();
        bigButton(t, "Test: wrong PIN (intruder selfie)", GREEN_DARK, v -> pinPadDialog(true));
        bigButton(t, "Test: loud alarm", GREEN_DARK,
                v -> { startAlarm("Thief test alarm"); toast("Alarm playing. Stop it from Home."); });
        bigButton(t, "Test: phone picked up (motion)", CARD,
                v -> simulate("Motion detected — phone was picked up", true));
        bigButton(t, "Test: SIM changed", CARD,
                v -> simulate("SIM change detected. Alert would go to your trusted contact in Phase 2.", false));
        bigButton(t, "Test: charger unplugged", CARD,
                v -> simulate("Charger unplugged while armed", true));
        bigButton(t, "Test: thief factory-resets the phone", CARD, v -> infoDialog(
                "Factory reset scenario",
                "Zovara would be removed by a factory reset. But with the FRP checklist done, "
                        + "the phone asks for YOUR Google account password after reset, and you can "
                        + "block the IMEI through a police GD and your operator. "
                        + "That is why early alerts (selfie, SIM, location) matter most."));
        String selfie = prefs().getString("last_selfie", "");
        if (!selfie.isEmpty()) {
            t.addView(text("Last intruder selfie saved: " + selfie, 13, MUTED, false));
        }
    }

    private void simulate(String message, boolean withAlarm) {
        Store.logEvent(this, message);
        if (withAlarm) startAlarm(message);
        infoDialog("Zovara alert", message + (withAlarm ? "\n\nLoud alarm started. Stop it from the Home tab." : ""));
    }

    // ---------- Contacts tab ----------

    private void contactsTab() {
        LinearLayout c = card();
        c.addView(text("Trusted contact", 18, WHITE, true));
        c.addView(text("This person is shown on the Lost Mode screen and will receive alerts in Phase 2.",
                14, MUTED, false));
        EditText name = input(c, "Trusted contact name", prefs().getString("trusted_name", ""), false);
        EditText phone = input(c, "Trusted contact phone number", prefs().getString("trusted_phone", ""), true);
        bigButton(c, "Save trusted contact", GREEN_DARK, v -> {
            prefs().edit()
                    .putString("trusted_name", name.getText().toString().trim())
                    .putString("trusted_phone", phone.getText().toString().trim())
                    .apply();
            Store.logEvent(this, "Trusted contact saved");
            toast("Trusted contact saved");
            buildShellRefresh();
        });
        String savedPhone = prefs().getString("trusted_phone", "");
        if (!savedPhone.isEmpty()) {
            bigButton(c, "Call trusted contact", CARD, v -> {
                Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + savedPhone));
                startActivity(i);
            });
        }

        LinearLayout imei = card();
        imei.addView(text("IMEI backup", 18, WHITE, true));
        imei.addView(text("Dial *#06# on your phone to see the IMEI. Save it here and also on paper. "
                + "You need it for a police GD and IMEI blocking if the phone is stolen.", 14, MUTED, false));
        EditText imeiInput = input(imei, "IMEI number", prefs().getString("imei", ""), true);
        bigButton(imei, "Save IMEI", GREEN_DARK, v -> {
            prefs().edit().putString("imei", imeiInput.getText().toString().trim())
                    .putBoolean("frp_imei", !imeiInput.getText().toString().trim().isEmpty())
                    .apply();
            toast("IMEI saved");
            buildShellRefresh();
        });

        LinearLayout stolen = card();
        stolen.addView(text("If your phone is stolen", 18, WHITE, true));
        stolen.addView(text(
                "1. Use Google Find My Device from another phone to locate, lock or erase.\n"
                        + "2. Call your trusted contact and family; warn them about fake calls.\n"
                        + "3. File a police GD with the IMEI number.\n"
                        + "4. Ask your mobile operator to block the SIM and IMEI.\n"
                        + "5. Change passwords for Google, bKash and banking apps.\n"
                        + "6. Do not pay anyone who claims they found the phone without proof.",
                14, WHITE, false));
    }

    // ---------- Play Store tab ----------

    private void playStoreTab() {
        LinearLayout p = card();
        p.addView(text("Play Store plan", 20, WHITE, true));
        p.addView(text("Listing title: Zovara: Anti-Theft Guard\n"
                + "Tagline: Even if your phone is stolen, Zovara stands guard.", 14, MUTED, false));

        LinearLayout check = card();
        check.addView(text("Release checklist", 18, WHITE, true));
        checkRow(check, "Phase 1: real Android app (this build)", "play_phase1");
        checkRow(check, "Phase 2: backend account + push remote lock/alarm", "play_backend");
        checkRow(check, "Privacy policy page published (URL)", "play_privacy");
        checkRow(check, "Data Safety form filled in Play Console", "play_datasafety");
        checkRow(check, "Store listing: icon, screenshots, descriptions", "play_listing");
        checkRow(check, "Content rating questionnaire", "play_rating");
        checkRow(check, "Sensitive permission declarations (location, camera)", "play_declarations");
        checkRow(check, "Signed Android App Bundle (AAB) built", "play_aab");
        checkRow(check, "Play Console account opened (one-time US$25)", "play_account");
        checkRow(check, "Identity and device verification done", "play_verify");
        checkRow(check, "Closed test: 12 testers for 14 days", "play_testers");
        checkRow(check, "Production release approved", "play_release");

        LinearLayout notes = card();
        notes.addView(text("Important Play Store decisions", 18, WHITE, true));
        notes.addView(text(
                "• No SMS or call-log permissions in v1 — Google restricts them mainly to default SMS/Phone apps. "
                        + "Remote commands will use push notifications instead.\n"
                        + "• Location and camera need clear in-app explanation and consent before the system prompt.\n"
                        + "• Only Samiul can pay the US$25 fee, verify identity, and recruit 12 testers. "
                        + "Everything else can be prepared for him.",
                14, WHITE, false));
    }

    // ---------- alarm ----------

    private void startAlarm(String reason) {
        try {
            AudioManager am = (AudioManager) getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM);
                am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0);
            }
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
            if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            stopAlarm();
            alarmRingtone = RingtoneManager.getRingtone(this, uri);
            if (alarmRingtone != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) alarmRingtone.setLooping(true);
                alarmRingtone.play();
                alarmPlaying = true;
            }
            Vibrator vib = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (vib != null) {
                long[] pattern = {0, 600, 300, 600, 300, 600};
                vib.vibrate(VibrationEffect.createWaveform(pattern, -1));
            }
            Store.logEvent(this, "Loud alarm started: " + reason);
        } catch (Exception e) {
            toast("Could not play alarm: " + e.getMessage());
        }
    }

    private void stopAlarm() {
        if (alarmRingtone != null && alarmRingtone.isPlaying()) alarmRingtone.stop();
        alarmPlaying = false;
    }

    // ---------- motion guard ----------

    private void armMotion() {
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        Sensor accel = sensorManager == null ? null
                : sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accel == null) { toast("No motion sensor on this phone"); return; }
        lastAccel = null;
        final long armedAt = System.currentTimeMillis();
        motionListener = new SensorEventListener() {
            @Override public void onSensorChanged(SensorEvent event) {
                if (System.currentTimeMillis() - armedAt < 3000) {
                    lastAccel = event.values.clone();
                    return; // grace period to put the phone down
                }
                if (lastAccel != null) {
                    double dx = event.values[0] - lastAccel[0];
                    double dy = event.values[1] - lastAccel[1];
                    double dz = event.values[2] - lastAccel[2];
                    double delta = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (delta > 6.0) {
                        disarmMotion();
                        startAlarm("Motion detected — phone was picked up");
                        infoDialog("Zovara alert", "Motion detected! The phone was picked up. Loud alarm started.");
                        buildShellRefresh();
                        return;
                    }
                }
                lastAccel = event.values.clone();
            }
            @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
        };
        sensorManager.registerListener(motionListener, accel, SensorManager.SENSOR_DELAY_NORMAL);
        motionArmed = true;
        Store.logEvent(this, "Motion alarm armed");
        toast("Motion alarm armed. Put the phone down; picking it up triggers the alarm.");
    }

    private void disarmMotion() {
        if (sensorManager != null && motionListener != null) {
            sensorManager.unregisterListener(motionListener);
        }
        motionArmed = false;
    }

    // ---------- charger guard ----------

    private void armCharger() {
        IntentFilter filter = new IntentFilter(Intent.ACTION_POWER_DISCONNECTED);
        powerReceiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                disarmCharger();
                startAlarm("Charger unplugged while armed");
                infoDialog("Zovara alert", "Charger was unplugged! Loud alarm started.");
                buildShellRefresh();
            }
        };
        registerReceiver(powerReceiver, filter);
        chargerArmed = true;
        Store.logEvent(this, "Charger-unplug alarm armed");
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        boolean plugged = battery != null
                && battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
        toast(plugged ? "Charger alarm armed. Unplugging will trigger the alarm."
                : "Charger alarm armed. Plug in the charger; unplugging will trigger the alarm.");
    }

    private void disarmCharger() {
        if (powerReceiver != null) {
            try { unregisterReceiver(powerReceiver); } catch (Exception ignored) {}
            powerReceiver = null;
        }
        chargerArmed = false;
    }

    // ---------- location ----------

    private boolean hasPermission(String perm) {
        return checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }

    private void fetchLocation() {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 101);
            toast("Allow location permission, then tap again.");
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) { toast("Location service not available"); return; }
        Location best = null;
        try {
            for (String provider : lm.getProviders(true)) {
                Location l = lm.getLastKnownLocation(provider);
                if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
            }
        } catch (SecurityException ignored) {}
        if (best != null) {
            saveAndShowLocation(best);
        } else {
            toast("Getting fresh location…");
        }
        try {
            lm.requestSingleUpdate(LocationManager.GPS_PROVIDER, new LocationListener() {
                @Override public void onLocationChanged(Location location) { saveAndShowLocation(location); }
                @Override public void onProviderEnabled(String provider) {}
                @Override public void onProviderDisabled(String provider) {}
                @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            }, null);
        } catch (Exception e) {
            if (best == null) toast("Could not get location. Turn on GPS and try again.");
        }
    }

    private void saveAndShowLocation(Location loc) {
        String when = new SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH).format(new Date(loc.getTime()));
        String text = String.format(Locale.US, "%.6f, %.6f (%s)", loc.getLatitude(), loc.getLongitude(), when);
        prefs().edit().putString("last_location", text)
                .putString("last_lat", String.valueOf(loc.getLatitude()))
                .putString("last_lng", String.valueOf(loc.getLongitude()))
                .putLong("last_loc_time", loc.getTime()).apply();
        Store.logEvent(this, "Location saved: " + text);
        new AlertDialog.Builder(this)
                .setTitle("Current location")
                .setMessage(text + "\n\nIn Phase 2 this location can be sent to your trusted contact automatically.")
                .setPositiveButton("Open in Maps", (d, w) -> {
                    Uri uri = Uri.parse("geo:" + loc.getLatitude() + "," + loc.getLongitude()
                            + "?q=" + loc.getLatitude() + "," + loc.getLongitude() + "(My phone)");
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                })
                .setNegativeButton("Close", null)
                .show();
    }

    // ---------- SIM detection ----------

    private String simFingerprint() {
        try {
            TelephonyManager tm = (TelephonyManager) getSystemService(Context.TELEPHONY_SERVICE);
            if (tm == null) return "";
            String operator = tm.getSimOperatorName();
            String country = tm.getSimCountryIso();
            String network = tm.getNetworkOperatorName();
            int state = tm.getSimState();
            if (operator == null || operator.isEmpty()) operator = "No SIM / unknown";
            return operator + " / " + (country == null ? "?" : country.toUpperCase(Locale.US))
                    + " / " + (network == null ? "?" : network) + " / state " + state;
        } catch (Exception e) {
            return "";
        }
    }

    private void checkSimOnStart() {
        if (!prefs().getBoolean("feat_sim", true)) return;
        String saved = prefs().getString("sim_fingerprint", "");
        if (saved.isEmpty()) return;
        String now = simFingerprint();
        if (!now.isEmpty() && !now.equals(saved)) {
            Store.logEvent(this, "SIM", "SIM CHANGE detected! Was: " + saved + " | Now: " + now);
            recordSimAlert(saved, now);
        }
    }

    private void checkSim(boolean interactive) {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
            requestPermissions(new String[]{Manifest.permission.READ_PHONE_STATE}, 102);
            toast("Allow phone permission, then tap again.");
            return;
        }
        String now = simFingerprint();
        String saved = prefs().getString("sim_fingerprint", "");
        if (saved.isEmpty()) {
            prefs().edit().putString("sim_fingerprint", now).apply();
            Store.logEvent(this, "SIM fingerprint saved: " + now);
            infoDialog("SIM saved", "Current SIM saved:\n" + now
                    + "\n\nIf the SIM changes, Zovara will warn when the app opens.");
        } else if (now.equals(saved)) {
            infoDialog("SIM OK", "SIM is unchanged:\n" + now);
        } else {
            Store.logEvent(this, "SIM", "SIM CHANGE detected! Was: " + saved + " | Now: " + now);
            recordSimAlert(saved, now);
            infoDialog("SIM CHANGED!", "Saved SIM: " + saved + "\nCurrent SIM: " + now
                    + "\n\nIf you did not change the SIM, treat this as a theft warning.");
        }
        if (interactive) buildShellRefresh();
    }

    // ---------- Device Admin ----------

    private ComponentName adminComponent() {
        return new ComponentName(this, ZovaraAdminReceiver.class);
    }

    private boolean isAdminActive() {
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        return dpm != null && dpm.isAdminActive(adminComponent());
    }

    private void requestAdmin() {
        Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent());
        intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "Zovara uses Device Admin to lock the phone immediately if it is stolen, "
                        + "and to notice failed unlock attempts.");
        startActivity(intent);
    }

    private void lockNow() {
        if (!isAdminActive()) {
            infoDialog("Device Admin needed",
                    "Activate Device Admin in the Protection tab first, then Zovara can lock the phone immediately.");
            return;
        }
        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        if (dpm != null) {
            Store.logEvent(this, "Phone locked with Device Admin");
            dpm.lockNow();
        }
    }

    // ---------- PIN ----------

    private void setPinDialog() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        EditText pin1 = input(box, "New PIN (4-6 digits)", "", true);
        EditText pin2 = input(box, "Repeat PIN", "", true);
        pin1.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin2.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("Set Zovara PIN")
                .setView(box)
                .setPositiveButton("Save", (d, w) -> {
                    String a = pin1.getText().toString().trim();
                    String b = pin2.getText().toString().trim();
                    if (a.length() < 4 || a.length() > 6) { toast("PIN must be 4-6 digits"); return; }
                    if (!a.equals(b)) { toast("PINs do not match"); return; }
                    String salt = UUID.randomUUID().toString();
                    prefs().edit()
                            .putString("pin_salt", salt)
                            .putString("pin_hash", Store.hashPin(a, salt))
                            .apply();
                    Store.logEvent(this, "Zovara PIN set");
                    toast("PIN saved");
                    buildShellRefresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private boolean checkPin(String pin) {
        String salt = prefs().getString("pin_salt", "");
        String hash = prefs().getString("pin_hash", "");
        return !hash.isEmpty() && hash.equals(Store.hashPin(pin, salt));
    }

    /** PIN pad. In thief-test mode a wrong PIN triggers the intruder selfie. */
    private void pinPadDialog(boolean thiefTest) {
        if (!prefs().contains("pin_hash")) {
            infoDialog("Set a PIN first", "Go to the Protection tab and set your Zovara PIN, then try again.");
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        box.addView(text(thiefTest ? "Thief test: enter a WRONG PIN to trigger the intruder selfie."
                : "Enter your Zovara PIN.", 14, MUTED, false));
        EditText pin = input(box, "PIN", "", true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("Enter PIN")
                .setView(box)
                .setPositiveButton("Unlock", (d, w) -> {
                    String entered = pin.getText().toString().trim();
                    if (checkPin(entered)) {
                        wrongPinCount = 0;
                        toast("Correct PIN. Welcome back!");
                        Store.logEvent(this, "Correct PIN entered");
                    } else {
                        wrongPinCount++;
                        Store.logEvent(this, "WRONG PIN", "Wrong PIN entered (#" + wrongPinCount + ")");
                        toast("Wrong PIN!");
                        if (prefs().getBoolean("feat_selfie", true)) {
                            captureIntruderSelfie();
                        }
                    }
                    buildShellRefresh();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- intruder selfie (legacy Camera API, front camera) ----------

    private void captureIntruderSelfie() {
        if (!hasPermission(Manifest.permission.CAMERA)) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, 103);
            toast("Allow camera permission for intruder selfie, then test again.");
            return;
        }
        try {
            int frontId = -1;
            for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
                Camera.CameraInfo info = new Camera.CameraInfo();
                Camera.getCameraInfo(i, info);
                if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) { frontId = i; break; }
            }
            if (frontId < 0) { toast("No front camera on this phone"); return; }

            final Camera camera = Camera.open(frontId);
            SurfaceView preview = new SurfaceView(this);
            FrameLayout holder = new FrameLayout(this);
            holder.addView(preview, new FrameLayout.LayoutParams(1, 1));
            content.addView(holder);

            preview.getHolder().addCallback(new SurfaceHolder.Callback() {
                @Override public void surfaceCreated(SurfaceHolder h) {
                    try {
                        camera.setPreviewDisplay(h);
                        camera.startPreview();
                        camera.takePicture(null, null, (data, cam) -> {
                            try {
                                String name = "intruder_" + System.currentTimeMillis() + ".jpg";
                                File file = new File(getFilesDir(), name);
                                FileOutputStream fos = new FileOutputStream(file);
                                fos.write(data);
                                fos.close();
                                prefs().edit().putString("last_selfie", file.getAbsolutePath()).apply();
                                Store.logEvent(MainActivity.this,
                                        "Intruder selfie captured after wrong PIN: " + name);
                                toast("Intruder selfie captured and saved inside Zovara.");
                            } catch (Exception e) {
                                toast("Selfie save failed: " + e.getMessage());
                            } finally {
                                try { cam.stopPreview(); cam.release(); } catch (Exception ignored) {}
                                content.removeView(holder);
                                buildShellRefresh();
                            }
                        });
                    } catch (Exception e) {
                        toast("Camera failed: " + e.getMessage());
                        try { camera.release(); } catch (Exception ignored) {}
                        content.removeView(holder);
                    }
                }
                @Override public void surfaceChanged(SurfaceHolder h, int f, int w, int ht) {}
                @Override public void surfaceDestroyed(SurfaceHolder h) {}
            });
        } catch (Exception e) {
            toast("Camera not available: " + e.getMessage());
        }
    }



    // ---------- Track tab (Phase 3 map) ----------

    private TileMapView trackMap;
    private TextView trackCoordsView;
    private final android.os.Handler trackHandler = new android.os.Handler(android.os.Looper.getMainLooper());
    private final Runnable trackRefresh = new Runnable() {
        @Override public void run() {
            if ("Track".equals(currentTab)) {
                refreshTrackMapFromPrefs();
                trackHandler.postDelayed(this, 5000);
            }
        }
    };

    private double[] savedLatLng() {
        try {
            String la = prefs().getString("last_lat", "");
            String lo = prefs().getString("last_lng", "");
            if (!la.isEmpty() && !lo.isEmpty()) {
                return new double[]{Double.parseDouble(la), Double.parseDouble(lo)};
            }
        } catch (Exception ignored) {}
        // Legacy fallback: parse "lat, lng (date)" text saved by Phase 1/2.
        try {
            String t = prefs().getString("last_location", "");
            java.util.regex.Matcher m = java.util.regex.Pattern
                    .compile("(-?\\d+\\.\\d+),\\s*(-?\\d+\\.\\d+)").matcher(t);
            if (m.find()) {
                return new double[]{Double.parseDouble(m.group(1)), Double.parseDouble(m.group(2))};
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void refreshTrackMapFromPrefs() {
        double[] ll = savedLatLng();
        if (ll != null && trackMap != null) trackMap.setLocation(ll[0], ll[1]);
        if (trackCoordsView != null) {
            long when = prefs().getLong("last_loc_time", 0);
            String whenText = when > 0
                    ? new SimpleDateFormat("dd MMM, HH:mm:ss", Locale.ENGLISH).format(new Date(when))
                    : "not yet";
            trackCoordsView.setText(ll == null
                    ? "GPS: no location saved yet. Tap Refresh location."
                    : String.format(Locale.US, "GPS: %.6f, %.6f\nLast update: %s",
                            ll[0], ll[1], whenText));
        }
    }

    private void recordSimAlert(String was, String now) {
        double[] ll = savedLatLng();
        SharedPreferences.Editor e = prefs().edit()
                .putLong("sim_alert_time", System.currentTimeMillis())
                .putString("sim_alert_text", "Was: " + was + "\nNow: " + now)
                .putBoolean("sim_alert_dismissed", false);
        if (ll != null) {
            e.putString("sim_alert_lat", String.valueOf(ll[0]))
             .putString("sim_alert_lng", String.valueOf(ll[1]));
        }
        e.apply();
    }

    private void trackTab() {
        LinearLayout intro = card();
        intro.addView(text("Track phone", 20, WHITE, true));
        intro.addView(text(backend.isCloudConfigured(this)
                ? "Showing live position from the cloud."
                : "This map shows THIS phone. Your paired phone's live position "
                        + "will appear here after Firebase cloud setup — Zovara "
                        + "never shows fake other-phone data.", 13, AMBER, false));

        // Device card
        LinearLayout device = card();
        String model = (Build.MANUFACTURER + " " + Build.MODEL).trim();
        device.addView(text(model, 19, WHITE, true));
        Intent battery = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        int level = battery == null ? -1 : battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = battery == null ? 100 : battery.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int pct = (level >= 0 && scale > 0) ? Math.round(level * 100f / scale) : -1;
        int plugged = battery == null ? 0 : battery.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
        boolean liveOn = prefs().getBoolean("p2_live_tracking", false);
        device.addView(text("Battery: " + (pct >= 0 ? pct + "%" : "unknown")
                + (plugged != 0 ? " (charging)" : ""), 15, GREEN, true));
        device.addView(text("Guard: " + (liveOn ? "Live tracking ON" : "Live tracking OFF")
                + "  •  Protection score " + protectionScore() + "%"
                + "  •  Device ID " + backend.thisDeviceId(this), 14, MUTED, false));
        trackCoordsView = text("", 14, WHITE, false);
        device.addView(trackCoordsView);

        // SIM alert card (only after a real detected change, until dismissed)
        long simAlertTime = prefs().getLong("sim_alert_time", 0);
        if (simAlertTime > 0 && !prefs().getBoolean("sim_alert_dismissed", false)) {
            LinearLayout alert = new LinearLayout(this);
            alert.setOrientation(LinearLayout.VERTICAL);
            alert.setBackground(rounded(0xFF7F1D1D, 18));
            alert.setPadding(dp(16), dp(14), dp(16), dp(14));
            LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            ap.setMargins(0, dp(6), 0, dp(6));
            alert.setLayoutParams(ap);
            content.addView(alert);
            String when = new SimpleDateFormat("dd MMM, HH:mm:ss", Locale.ENGLISH)
                    .format(new Date(simAlertTime));
            alert.addView(text("New untrusted SIM detected!", 17, WHITE, true));
            alert.addView(text(when + "\n" + prefs().getString("sim_alert_text", ""), 14, WHITE, false));
            String ala = prefs().getString("sim_alert_lat", "");
            String alo = prefs().getString("sim_alert_lng", "");
            if (!ala.isEmpty() && !alo.isEmpty()) {
                alert.addView(text("GPS at alert: " + ala + ", " + alo, 13, WHITE, false));
                bigButton(alert, "Open alert location in Maps", CARD, v -> {
                    Uri uri = Uri.parse("geo:" + ala + "," + alo + "?q=" + ala + "," + alo
                            + "(SIM alert)");
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                });
            }
            bigButton(alert, "Dismiss alert", CARD, v -> {
                prefs().edit().putBoolean("sim_alert_dismissed", true).apply();
                buildShellRefresh();
            });
        }

        // Low Battery Guard alert card (Phase 4)
        long lbTime = prefs().getLong("low_battery_alert_time", 0);
        if (lbTime > 0 && !prefs().getBoolean("low_battery_alert_dismissed", false)) {
            LinearLayout lb = new LinearLayout(this);
            lb.setOrientation(LinearLayout.VERTICAL);
            lb.setBackground(rounded(0xFF78350F, 18));
            lb.setPadding(dp(16), dp(14), dp(16), dp(14));
            LinearLayout.LayoutParams lp2 = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp2.setMargins(0, dp(6), 0, dp(6));
            lb.setLayoutParams(lp2);
            content.addView(lb);
            String lbWhen = new SimpleDateFormat("dd MMM, HH:mm:ss", Locale.ENGLISH)
                    .format(new Date(lbTime));
            lb.addView(text("Low battery — last location saved", 17, WHITE, true));
            lb.addView(text(lbWhen + "  •  Battery was "
                    + prefs().getInt("low_battery_alert_pct", 10) + "%", 14, WHITE, false));
            String bla = prefs().getString("low_battery_lat", "");
            String blo = prefs().getString("low_battery_lng", "");
            if (!bla.isEmpty() && !blo.isEmpty()) {
                lb.addView(text("GPS saved: " + bla + ", " + blo, 13, WHITE, false));
                bigButton(lb, "Open saved location in Maps", CARD, v -> {
                    Uri uri = Uri.parse("geo:" + bla + "," + blo + "?q=" + bla + "," + blo
                            + "(Low battery location)");
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                });
            }
            bigButton(lb, "Dismiss alert", CARD, v -> {
                prefs().edit().putBoolean("low_battery_alert_dismissed", true).apply();
                buildShellRefresh();
            });
        }

        // Map card
        LinearLayout mapCard = card();
        mapCard.addView(text("Map — this phone", 18, WHITE, true));
        trackMap = new TileMapView(this);
        trackMap.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(340)));
        mapCard.addView(trackMap);
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        Button zoomIn = new Button(this);
        zoomIn.setText("+");
        zoomIn.setTextSize(20);
        zoomIn.setTextColor(WHITE);
        zoomIn.setBackground(rounded(CARD, 14));
        zoomIn.setOnClickListener(v -> trackMap.zoomIn());
        Button zoomOut = new Button(this);
        zoomOut.setText("−");
        zoomOut.setTextSize(20);
        zoomOut.setTextColor(WHITE);
        zoomOut.setBackground(rounded(CARD, 14));
        zoomOut.setOnClickListener(v -> trackMap.zoomOut());
        Button sat = new Button(this);
        sat.setText("Satellite");
        sat.setAllCaps(false);
        sat.setTextSize(15);
        sat.setTextColor(WHITE);
        sat.setBackground(rounded(GREEN_DARK, 14));
        sat.setOnClickListener(v -> {
            boolean toSat = !trackMap.isSatellite();
            trackMap.setSatellite(toSat);
            sat.setText(toSat ? "Street" : "Satellite");
        });
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, dp(52), 1f);
        cp.setMargins(dp(3), dp(8), dp(3), 0);
        controls.addView(zoomOut, cp);
        controls.addView(zoomIn, cp);
        controls.addView(sat, new LinearLayout.LayoutParams(0, dp(52), 2f));
        mapCard.addView(controls);
        mapCard.addView(text("Map tiles load over the internet (OpenStreetMap / Esri). "
                + "Tile servers see the approximate map area. See privacy policy.",
                12, MUTED, false));

        LinearLayout actions = card();
        bigButton(actions, liveOn ? "Track Live: ON (tap to stop)" : "Track Live",
                liveOn ? RED : GREEN_DARK, v -> {
                    if (liveOn) {
                        requirePin("stop live tracking", () -> {
                            prefs().edit().putBoolean("p2_live_tracking", false).apply();
                            LiveTrackingService.stop(this);
                            Store.logEvent(this, "SETTINGS",
                                    "Live tracking turned OFF from Track tab (PIN confirmed)");
                            buildShellRefresh();
                        });
                    } else {
                        liveTrackingConsentDialog();
                    }
                });
        bigButton(actions, "Refresh location", GREEN_DARK, v -> {
            fetchLocation();
            trackHandler.postDelayed(this::refreshTrackMapFromPrefs, 2500);
        });
        bigButton(actions, "Open Maps", CARD, v -> {
            double[] ll = savedLatLng();
            if (ll == null) {
                toast("No location saved yet. Tap Refresh location first.");
                return;
            }
            Uri uri = Uri.parse("geo:" + ll[0] + "," + ll[1] + "?q=" + ll[0] + "," + ll[1]
                    + "(My phone)");
            startActivity(new Intent(Intent.ACTION_VIEW, uri));
        });

        // GPS satellite check (Phase 4)
        LinearLayout satCard = card();
        satCard.addView(text("GPS satellite check", 18, WHITE, true));
        satCard.addView(text("See how many satellites this phone can hear. "
                + "Works offline — useful to test GPS before you need it.", 13, MUTED, false));
        satelliteView = text("Tap Refresh satellites to start listening.", 14, WHITE, false);
        satCard.addView(satelliteView);
        bigButton(satCard, "Refresh satellites", GREEN_DARK, v -> startSatelliteCheck());

        refreshTrackMapFromPrefs();
        trackHandler.removeCallbacks(trackRefresh);
        if (liveOn) trackHandler.postDelayed(trackRefresh, 5000);
    }

    // ---------- Remote tab (Phase 2) ----------

    private void remoteTab() {
        LinearLayout status = card();
        status.addView(text("Remote control & live tracking", 20, WHITE, true));
        status.addView(text(backend.isCloudConfigured(this)
                ? "Cloud is connected."
                : "Cloud status: NOT live yet. " + backend.statusText(this), 14, AMBER, false));
        status.addView(text("Pairing and the command queue below work on this phone now "
                + "for testing. Commands to another phone need Firebase setup first "
                + "(simple steps at the bottom of this tab and in the README). "
                + "Zovara uses push/backend for remote commands — never SMS.", 13, MUTED, false));

        LinearLayout mine = card();
        mine.addView(text("This phone", 18, WHITE, true));
        mine.addView(text("Device ID: " + backend.thisDeviceId(this), 17, GREEN, true));
        String code = backend.currentPairingCode(this);
        mine.addView(text(code.isEmpty()
                ? "Generate a pairing code, then enter this Device ID + code on your other phone."
                : "Pairing code: " + code + "  (valid 10 minutes)", 14, MUTED, false));
        bigButton(mine, "Generate pairing code", GREEN_DARK, v -> {
            backend.generatePairingCode(this);
            buildShellRefresh();
        });

        LinearLayout pair = card();
        pair.addView(text("Pair another phone", 18, WHITE, true));
        pair.addView(text("On the other phone open Zovara → Remote tab, generate its "
                + "pairing code, then enter its Device ID and code here.", 13, MUTED, false));
        EditText otherId = input(pair, "Other phone Device ID (ZVR-XXXXXX)",
                backend.pairedDeviceId(this), false);
        EditText otherCode = input(pair, "Pairing code (6 digits)", "", true);
        bigButton(pair, "Save paired phone", GREEN_DARK, v -> {
            String id = otherId.getText().toString().trim();
            String c = otherCode.getText().toString().trim();
            if (id.isEmpty() || c.length() != 6) {
                toast("Enter the other phone's Device ID and 6-digit pairing code");
                return;
            }
            backend.savePairedDevice(this, id, c);
            toast("Paired phone saved: " + id.toUpperCase(Locale.US));
            buildShellRefresh();
        });
        if (!backend.pairedDeviceId(this).isEmpty()) {
            bigButton(pair, "Unpair phone (PIN required)", RED, v ->
                    requirePin("unpair the paired phone", () -> {
                        prefs().edit().remove("p2_paired_device")
                                .remove("p2_paired_code").apply();
                        Store.logEvent(this, "SETTINGS", "Paired phone removed (PIN confirmed)");
                        toast("Phone unpaired");
                        buildShellRefresh();
                    }));
        }

        LinearLayout live = card();
        live.addView(text("Live tracking (this phone)", 18, WHITE, true));
        boolean liveOn = prefs().getBoolean("p2_live_tracking", false);
        live.addView(text(liveOn
                ? "ON — a notification stays visible while tracking. Location updates "
                        + "about every 30 seconds; this uses extra battery."
                : "OFF. Turn on only if you agree to share this phone's live location "
                        + "with your paired phone.", 14, MUTED, false));
        String lastLive = backend.lastLiveLocationText(this);
        if (!lastLive.isEmpty()) live.addView(text("Last live location: " + lastLive, 13, MUTED, false));
        bigButton(live, liveOn ? "Turn OFF live tracking" : "Turn ON live tracking",
                liveOn ? RED : GREEN_DARK, v -> {
                    if (liveOn) {
                        requirePin("stop live tracking", () -> {
                            prefs().edit().putBoolean("p2_live_tracking", false).apply();
                            LiveTrackingService.stop(this);
                            Store.logEvent(this, "SETTINGS",
                                    "Live tracking turned OFF by owner (PIN confirmed)");
                            buildShellRefresh();
                        });
                    } else {
                        liveTrackingConsentDialog();
                    }
                });

        LinearLayout remote = card();
        remote.addView(text("Remote commands", 18, WHITE, true));
        String paired = backend.pairedDeviceId(this);
        remote.addView(text(paired.isEmpty()
                ? "Pair another phone above first. You can also test commands on this phone."
                : "Paired phone: " + paired
                        + (backend.isCloudConfigured(this) ? ""
                        : "\nLocal test mode: commands are queued here and run when tested "
                        + "on the target phone. Cloud delivery needs Firebase setup."),
                13, MUTED, false));
        String target = paired.isEmpty() ? backend.thisDeviceId(this) : paired;
        bigButton(remote, "Locate paired phone", GREEN_DARK,
                v -> queueCommand(RemoteCommand.LOCATE, target));
        bigButton(remote, "Alarm on paired phone", GREEN_DARK,
                v -> queueCommand(RemoteCommand.ALARM, target));
        bigButton(remote, "Lock paired phone", RED,
                v -> queueCommand(RemoteCommand.LOCK, target));
        bigButton(remote, "Lost Mode on paired phone", RED,
                v -> queueCommand(RemoteCommand.LOST_MODE, target));
        bigButton(remote, "Test: run queued commands on THIS phone", CARD,
                v -> runPendingCommandsHere());

        LinearLayout history = card();
        history.addView(text("Command history", 18, WHITE, true));
        java.util.List<RemoteCommand> cmds = backend.commandHistory(this);
        if (cmds.isEmpty()) {
            history.addView(text("No commands yet.", 13, MUTED, false));
        } else {
            StringBuilder sb = new StringBuilder();
            SimpleDateFormat fmt = new SimpleDateFormat("dd MMM, HH:mm", Locale.ENGLISH);
            for (RemoteCommand c : cmds) {
                sb.append(fmt.format(new Date(c.createdAt))).append(" — ")
                        .append(c.label()).append(" -> ").append(c.targetDeviceId)
                        .append(" [").append(c.status).append("]\n");
            }
            history.addView(text(sb.toString().trim(), 13, MUTED, false));
        }

        LinearLayout setup = card();
        setup.addView(text("Firebase setup (needed for real cloud)", 18, WHITE, true));
        setup.addView(text(
                "1. Go to console.firebase.google.com and create a free project named Zovara.\n"
                        + "2. Add an Android app with package name com.zovara.antitheft.\n"
                        + "3. Download google-services.json and give it to Muse to add to the project.\n"
                        + "4. In Firebase, turn on Authentication, Firestore Database, and Cloud Messaging.\n"
                        + "5. Muse then wires cloud sync + push commands and rebuilds the app.\n"
                        + "Until then, nothing is uploaded anywhere — local test mode only.",
                14, WHITE, false));
    }

    private void queueCommand(String type, String target) {
        RemoteCommand cmd = backend.sendCommand(this, type, target);
        infoDialog("Command queued",
                cmd.label() + " -> " + cmd.targetDeviceId + "\nStatus: " + cmd.status
                        + (backend.isCloudConfigured(this)
                        ? "\nSent through the cloud."
                        : "\nLocal test mode: not sent to another phone yet. "
                        + "Use \"Test: run queued commands on THIS phone\" after queueing "
                        + "a command for this phone, or finish Firebase setup for real delivery."));
        buildShellRefresh();
    }

    private void runPendingCommandsHere() {
        java.util.List<RemoteCommand> pending = backend.pendingCommandsForThisDevice(this);
        if (pending.isEmpty()) {
            infoDialog("No queued commands",
                    "No commands are waiting for this phone (" + backend.thisDeviceId(this) + "). "
                            + "Queue a command for this Device ID first to test.");
            return;
        }
        for (RemoteCommand c : pending) executeRemoteCommand(c);
        buildShellRefresh();
    }

    /** Executes a remote command on this phone (local queue today, FCM later). */
    private void executeRemoteCommand(RemoteCommand cmd) {
        boolean ok = true;
        switch (cmd.type) {
            case RemoteCommand.LOCATE:
                fetchLocation();
                break;
            case RemoteCommand.ALARM:
                startAlarm("Remote alarm command");
                break;
            case RemoteCommand.LOCK:
                if (isAdminActive()) lockNow(); else ok = false;
                break;
            case RemoteCommand.LOST_MODE:
                showLostMode();
                break;
            default:
                ok = false;
        }
        backend.markCommandDone(this, cmd.id, ok);
        Store.logEvent(this, "Remote command " + cmd.label() + " "
                + (ok ? "executed on this phone" : "FAILED (Device Admin needed?)"));
    }

    private void liveTrackingConsentDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Share live location?")
                .setMessage("Zovara will collect this phone's location in the background "
                        + "(about every 30 seconds) and share it with your paired phone"
                        + (backend.isCloudConfigured(this)
                        ? " through the cloud."
                        : ". Cloud is not set up yet, so points stay on this phone for testing.")
                        + "\n\nA notification will stay visible while tracking is on, "
                        + "and battery use will increase. You can turn it off any time "
                        + "in this tab. Only turn this on for your own phone.")
                .setPositiveButton("I agree — turn on", (d, w) -> startLiveTracking())
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void startLiveTracking() {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 201);
            toast("Allow location permission, then turn on live tracking again.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 33
                && !hasPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 202);
        }
        // Background location: ask separately, after the disclosure above.
        // The foreground service works with while-in-use permission too;
        // "Allow all the time" keeps tracking after reboot/app close.
        if (Build.VERSION.SDK_INT >= 29
                && !hasPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION}, 203);
            toast("For tracking after reboot, choose \"Allow all the time\" if Android asks.");
        }
        prefs().edit().putBoolean("p2_live_tracking", true).apply();
        LiveTrackingService.start(this);
        Store.logEvent(this, "Live tracking turned ON by owner (consent given)");
        buildShellRefresh();
    }

    // ---------- USB Guard ----------

    private void showUsbGuardScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(NAVY);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        root.addView(logo, new LinearLayout.LayoutParams(dp(100), dp(100)));
        root.addView(text("USB Guard", 28, WHITE, true));
        root.addView(text("A USB cable/charger was connected.\n"
                + "Enter your Zovara PIN to continue.", 16, MUTED, false));
        root.addView(text("Note: Zovara cannot fully block file transfer (MTP) or "
                + "USB debugging without Device Owner. This screen locks access, "
                + "alarms on wrong PIN, and the event is logged.", 12, MUTED, false));

        if (!prefs().contains("pin_hash")) {
            root.addView(text("No Zovara PIN is set yet. Set one in the Protection tab.",
                    15, AMBER, true));
            Button go = new Button(this);
            go.setText("Set PIN now");
            go.setAllCaps(false);
            go.setTextColor(WHITE);
            go.setBackground(rounded(GREEN_DARK, 16));
            go.setOnClickListener(v -> { buildShell(); showTab("Protection"); });
            root.addView(go);
            setContentView(root);
            return;
        }

        EditText pin = input(root, "Zovara PIN", "", true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setGravity(Gravity.CENTER);
        Button unlock = new Button(this);
        unlock.setText("Unlock");
        unlock.setAllCaps(false);
        unlock.setTextSize(18);
        unlock.setTypeface(Typeface.DEFAULT_BOLD);
        unlock.setTextColor(WHITE);
        unlock.setBackground(rounded(GREEN_DARK, 16));
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
        up.setMargins(0, dp(14), 0, 0);
        unlock.setLayoutParams(up);
        unlock.setOnClickListener(v -> {
            if (checkPin(pin.getText().toString().trim())) {
                wrongPinCount = 0;
                stopAlarm();
                Store.logEvent(this, "USB Guard unlocked by owner PIN");
                buildShell();
                showTab("Home");
            } else {
                wrongPinCount++;
                Store.logEvent(this, "WRONG PIN", "Wrong PIN on USB Guard screen (#" + wrongPinCount + ")");
                toast("Wrong PIN!");
                startAlarm("Wrong PIN on USB Guard screen");
                if (prefs().getBoolean("feat_selfie", true)) captureIntruderSelfie();
            }
        });
        root.addView(unlock);
        setContentView(root);
    }

    // ---------- Lost Mode ----------

    private void showLostMode() {
        String name = prefs().getString("trusted_name", "");
        String phone = prefs().getString("trusted_phone", "");

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF7F1D1D);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(28), dp(28), dp(28), dp(28));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.logo);
        root.addView(logo, new LinearLayout.LayoutParams(dp(110), dp(110)));
        root.addView(text("THIS PHONE IS LOST", 30, WHITE, true));
        root.addView(text("This phone is protected by Zovara.\nPlease return it to its owner.",
                17, WHITE, false));
        if (!phone.isEmpty()) {
            root.addView(text("Call: " + (name.isEmpty() ? "" : name + " ") + phone, 20, WHITE, true));
            Button call = new Button(this);
            call.setText("Call owner contact");
            call.setAllCaps(false);
            call.setTextSize(18);
            call.setTextColor(WHITE);
            call.setBackground(rounded(GREEN_DARK, 16));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(60));
            cp.setMargins(0, dp(16), 0, dp(8));
            call.setLayoutParams(cp);
            call.setOnClickListener(v ->
                    startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone))));
            root.addView(call);
        } else {
            root.addView(text("Add a trusted contact in the Contacts tab so a finder can call you.",
                    15, WHITE, false));
        }

        Button exit = new Button(this);
        exit.setText("I am the owner — enter PIN");
        exit.setAllCaps(false);
        exit.setTextSize(16);
        exit.setTextColor(WHITE);
        exit.setBackground(rounded(0xFF450A0A, 16));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(56));
        ep.setMargins(0, dp(20), 0, 0);
        exit.setLayoutParams(ep);
        exit.setOnClickListener(v -> exitLostMode());
        root.addView(exit);

        Store.logEvent(this, "Lost Mode turned ON");
        setContentView(root);
    }

    private void exitLostMode() {
        if (!prefs().contains("pin_hash")) {
            Store.logEvent(this, "Lost Mode turned OFF (no PIN set)");
            buildShellRefresh();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        EditText pin = input(box, "Owner PIN", "", true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("Owner PIN")
                .setView(box)
                .setPositiveButton("Unlock", (d, w) -> {
                    if (checkPin(pin.getText().toString().trim())) {
                        Store.logEvent(this, "Lost Mode turned OFF by owner");
                        buildShellRefresh();
                    } else {
                        wrongPinCount++;
                        Store.logEvent(this, "WRONG PIN", "Wrong PIN on Lost Mode screen (#" + wrongPinCount + ")");
                        toast("Wrong PIN!");
                        if (prefs().getBoolean("feat_selfie", true)) captureIntruderSelfie();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ---------- Phase 4: PIN gates, history, battery, satellites ----------

    /** Ask for the Zovara PIN before a sensitive settings change. */
    private void requirePin(String actionLabel, Runnable onSuccess) {
        if (!prefs().contains("pin_hash")) {
            infoDialog("Set a PIN first",
                    "Set your Zovara PIN in the Protection tab first. "
                            + "Then Zovara can protect settings changes with it.");
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(20), dp(10), dp(20), 0);
        box.addView(text("Enter your Zovara PIN to " + actionLabel + ".",
                14, MUTED, false));
        EditText pin = input(box, "PIN", "", true);
        pin.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        new AlertDialog.Builder(this)
                .setTitle("PIN required")
                .setView(box)
                .setPositiveButton("Confirm", (d, w) -> {
                    if (checkPin(pin.getText().toString().trim())) {
                        wrongPinCount = 0;
                        onSuccess.run();
                    } else {
                        wrongPinCount++;
                        Store.logEvent(this, "WRONG PIN",
                                "Wrong PIN while trying to " + actionLabel
                                        + " (#" + wrongPinCount + ")");
                        toast("Wrong PIN! Change not made.");
                        if (prefs().getBoolean("feat_selfie", true)) {
                            captureIntruderSelfie();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void clearHistory() {
        Runnable clear = () -> {
            prefs().edit().remove("events").apply();
            Store.logEvent(this, "SETTINGS", "Trigger history cleared (PIN confirmed)");
            buildShellRefresh();
        };
        if (prefs().contains("pin_hash")) {
            requirePin("clear the trigger history", clear);
        } else {
            clear.run();
        }
    }

    /** Unified typed security-event history (Phase 4). */
    private void historyTab() {
        LinearLayout intro = card();
        intro.addView(text("Trigger history", 20, WHITE, true));
        intro.addView(text("Every security event Zovara noticed: USB connections, "
                + "SIM changes, low battery, Fake Power Off, wrong PINs, alarms, "
                + "locks and settings changes. Stored only on this phone.",
                13, MUTED, false));
        LinearLayout list = card();
        String log = prefs().getString("events", "");
        list.addView(text(log.isEmpty()
                ? "No events yet. Use the Thief Test tab or turn on guards to see events here."
                : log, 13, WHITE, false));
        bigButton(list, "Clear history (PIN required)", RED, v -> clearHistory());
    }

    private boolean hasUsageAccess() {
        try {
            android.app.AppOpsManager ops = (android.app.AppOpsManager)
                    getSystemService(Context.APP_OPS_SERVICE);
            if (ops == null) return false;
            int mode = ops.checkOpNoThrow(
                    android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), getPackageName());
            return mode == android.app.AppOpsManager.MODE_ALLOWED;
        } catch (Exception e) {
            return false;
        }
    }

    /** BATTERY_CHANGED can only be registered dynamically (not in manifest). */
    private void registerBatteryReceiver() {
        if (batteryReceiver != null) return;
        batteryReceiver = new LowBatteryReceiver();
        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_BATTERY_CHANGED);
        filter.addAction(Intent.ACTION_BATTERY_LOW);
        filter.addAction(Intent.ACTION_BATTERY_OKAY);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        try {
            registerReceiver(batteryReceiver, filter);
        } catch (Exception ignored) {}
    }

    /** Long-press app-icon shortcut to the Fake Power Off decoy. */
    private void installFakePowerOffShortcut() {
        try {
            ShortcutManager sm = getSystemService(ShortcutManager.class);
            if (sm == null) return;
            Intent intent = new Intent(this, FakePowerOffActivity.class);
            intent.setAction(Intent.ACTION_VIEW);
            ShortcutInfo shortcut = new ShortcutInfo.Builder(this, "fake_power_off")
                    .setShortLabel("Fake Power Off")
                    .setLongLabel("Fake Power Off (Zovara decoy)")
                    .setIcon(Icon.createWithResource(this, R.drawable.ic_launcher))
                    .setIntent(intent)
                    .build();
            sm.setDynamicShortcuts(java.util.Collections.singletonList(shortcut));
        } catch (Exception ignored) {}
    }

    // ---------- GPS satellite check ----------

    private TextView satelliteView;
    private GnssStatus.Callback gnssCallback;
    private LocationListener satelliteListener;

    private void startSatelliteCheck() {
        if (!hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION}, 301);
            toast("Allow location permission, then tap Refresh satellites again.");
            return;
        }
        LocationManager lm = (LocationManager) getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) { toast("Location service not available"); return; }
        boolean gpsOn = lm.isProviderEnabled(LocationManager.GPS_PROVIDER);
        if (satelliteView != null) {
            satelliteView.setText("GPS: " + (gpsOn ? "ON" : "OFF — turn on Location/GPS")
                    + "\nListening for satellites… go near a window or outdoors.");
        }
        stopSatelliteCheck();
        gnssCallback = new GnssStatus.Callback() {
            @Override public void onSatelliteStatusChanged(GnssStatus status) {
                if (satelliteView == null || !"Track".equals(currentTab)) return;
                int total = status.getSatelliteCount();
                int used = 0;
                java.util.List<String> rows = new java.util.ArrayList<>();
                for (int i = 0; i < total; i++) {
                    float cn0 = status.getCn0DbHz(i);
                    boolean inFix = status.usedInFix(i);
                    if (inFix) used++;
                    rows.add(String.format(Locale.US, "%s #%d  %s %.0f dB-Hz%s",
                            constellationName(status.getConstellationType(i)),
                            status.getSvid(i), signalBar(cn0), cn0,
                            inFix ? "  • used" : ""));
                }
                rows.sort((a, b) -> b.compareTo(a));
                StringBuilder sb = new StringBuilder();
                sb.append("GPS: ").append(gpsOn ? "ON" : "OFF")
                        .append("\nSatellites in view: ").append(total)
                        .append("  •  Used in fix: ").append(used);
                double[] ll = savedLatLng();
                long when = prefs().getLong("last_loc_time", 0);
                if (ll != null && when > 0) {
                    sb.append("\nLast fix: ")
                            .append(new SimpleDateFormat("dd MMM, HH:mm:ss",
                                    Locale.ENGLISH).format(new Date(when)));
                }
                int shown = 0;
                for (String row : rows) {
                    if (shown++ >= 14) { sb.append("\n…"); break; }
                    sb.append("\n").append(row);
                }
                if (total == 0) {
                    sb.append("\nNo satellites yet. Outdoors works best.");
                }
                satelliteView.setText(sb.toString());
            }
        };
        try {
            lm.registerGnssStatusCallback(gnssCallback, null);
            satelliteListener = new LocationListener() {
                @Override public void onLocationChanged(Location location) {
                    if (satelliteView != null && "Track".equals(currentTab)) {
                        String extra = String.format(Locale.US,
                                "\nAccuracy: ±%.0f m", location.getAccuracy());
                        String cur = satelliteView.getText().toString();
                        if (!cur.contains("Accuracy:")) {
                            satelliteView.setText(cur + extra);
                        }
                    }
                }
                @Override public void onProviderEnabled(String provider) {}
                @Override public void onProviderDisabled(String provider) {}
                @Override public void onStatusChanged(String provider, int status, Bundle extras) {}
            };
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 2000L, 0f,
                    satelliteListener);
        } catch (Exception e) {
            toast("Satellite check failed: " + e.getMessage());
        }
    }

    private void stopSatelliteCheck() {
        try {
            LocationManager lm = (LocationManager)
                    getSystemService(Context.LOCATION_SERVICE);
            if (lm != null) {
                if (gnssCallback != null) lm.unregisterGnssStatusCallback(gnssCallback);
                if (satelliteListener != null) lm.removeUpdates(satelliteListener);
            }
        } catch (Exception ignored) {}
        gnssCallback = null;
        satelliteListener = null;
    }

    private String constellationName(int type) {
        switch (type) {
            case GnssStatus.CONSTELLATION_GPS: return "GPS";
            case GnssStatus.CONSTELLATION_GLONASS: return "GLONASS";
            case GnssStatus.CONSTELLATION_GALILEO: return "Galileo";
            case GnssStatus.CONSTELLATION_BEIDOU: return "BeiDou";
            case GnssStatus.CONSTELLATION_QZSS: return "QZSS";
            case GnssStatus.CONSTELLATION_IRNSS: return "IRNSS";
            case GnssStatus.CONSTELLATION_SBAS: return "SBAS";
            default: return "GNSS";
        }
    }

    private String signalBar(float cn0) {
        int bars = cn0 >= 40 ? 5 : cn0 >= 32 ? 4 : cn0 >= 25 ? 3 : cn0 >= 18 ? 2 : cn0 > 0 ? 1 : 0;
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 5; i++) sb.append(i < bars ? "█" : "░");
        return sb.toString();
    }
}
