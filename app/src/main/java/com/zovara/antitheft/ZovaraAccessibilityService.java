package com.zovara.antitheft;

import android.accessibilityservice.AccessibilityService;
import android.content.Intent;
import android.content.SharedPreferences;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Locale;

/**
 * Zovara Accessibility Shield (optional, OFF until the owner enables it
 * in Android Settings → Accessibility → Zovara Shield).
 *
 * What it does — and only this:
 *  - Watches window-state changes (a new screen/dialog appearing).
 *  - If the power menu appears (Shutdown Guard), or a Zovara
 *    uninstall / app-info / Device Admin screen appears (Uninstall
 *    Guard), or optionally the Settings app opens (Settings Lock),
 *    it shows the Zovara PIN gate ({@link ShieldPinActivity}).
 *
 * Privacy: it does not read messages, chats, passwords, or app
 * content. Window content is inspected ONLY on Settings / package
 * installer / system power-menu windows, and only to answer one
 * question: "does this screen mention Zovara / Power off?" Nothing is
 * stored or sent anywhere; the check happens on-device and the text
 * is discarded immediately. This limited content check is necessary
 * so the shield gates Zovara's own uninstall screen without blocking
 * every other app's info page.
 *
 * Limits: OEM power menus differ, so detection is heuristic and may
 * miss on some phones. A hardware force-restart (long power + volume)
 * cannot be blocked by any normal app. Google Play restricts
 * Accessibility use — see README/privacy policy declaration notes.
 */
public class ZovaraAccessibilityService extends AccessibilityService {

    private static final long COOLDOWN_MS = 2_500L;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Store.prefs(this).edit().putBoolean("a11y_connected", true).apply();
        Store.logEvent(this, "SHIELD", "Accessibility Shield service connected");
    }

    @Override
    public boolean onUnbind(Intent intent) {
        Store.prefs(this).edit().putBoolean("a11y_connected", false).apply();
        Store.logEvent(this, "SHIELD", "Accessibility Shield service disconnected");
        return super.onUnbind(intent);
    }

    @Override
    public void onInterrupt() {}

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null
                || event.getEventType() != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            return;
        }
        CharSequence pkgCs = event.getPackageName();
        if (pkgCs == null) return;
        String pkg = pkgCs.toString();
        if (pkg.equals(getPackageName())) return;      // Never gate Zovara itself.
        if (ShieldPinActivity.showing) return;          // Gate already on screen.

        SharedPreferences p = Store.prefs(this);
        if (!p.contains("pin_hash")) return;            // No PIN: never trap owner.
        long now = System.currentTimeMillis();
        if (now < p.getLong("shield_grace_until", 0)) return;  // Owner just unlocked.
        if (now - p.getLong("shield_last_launch", 0) < COOLDOWN_MS) return;

        CharSequence clsCs = event.getClassName();
        String cls = clsCs == null ? "" : clsCs.toString().toLowerCase(Locale.US);
        boolean settingsBypass = now < p.getLong("shield_settings_bypass_until", 0);

        String reason = null;

        // 1) Power menu (Shutdown Guard).
        if (p.getBoolean("feat_shutdown_guard", true) && isPowerMenu(pkg, cls, event)) {
            reason = "shutdown";
        }
        // 2) Uninstall / app-info / Device Admin screens for Zovara.
        if (reason == null && !settingsBypass
                && p.getBoolean("feat_uninstall_guard", true)) {
            reason = uninstallReason(pkg, cls);
        }
        // 3) Settings app (Settings Lock, separate opt-in toggle).
        if (reason == null && !settingsBypass
                && p.getBoolean("feat_settings_lock", false)
                && isSettingsPackage(pkg)) {
            reason = "settings";
        }

        if (reason != null) {
            p.edit().putLong("shield_last_launch", now).apply();
            Store.logEvent(this, "SHIELD",
                    "Shield PIN gate shown (" + reason + ") for " + pkg);
            Intent gate = new Intent(this, ShieldPinActivity.class);
            gate.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                    | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            gate.putExtra(ShieldPinActivity.EXTRA_REASON, reason);
            startActivity(gate);
        }
    }

    // ---------- detection helpers ----------

    private boolean isSystemUiPackage(String pkg) {
        return pkg.equals("android")
                || pkg.equals("com.android.systemui")
                || pkg.contains("globalactions")
                || pkg.startsWith("com.samsung.android.systemui")
                || pkg.equals("com.miui.systemui")
                || pkg.equals("com.coloros.systemui")
                || pkg.equals("com.oplus.systemui");
    }

    private boolean isPowerMenu(String pkg, String cls, AccessibilityEvent event) {
        if (!isSystemUiPackage(pkg)) return false;
        if (cls.contains("globalactions") || cls.contains("globalaction")
                || cls.contains("powermenu") || cls.contains("powerdialog")
                || cls.contains("shutdown") || cls.contains("poweroff")) {
            return true;
        }
        // Some OEMs use a generic dialog class; fall back to the window
        // text, but only for system UI windows.
        String text = windowText(event);
        return text.contains("power off") || text.contains("shut down")
                || text.contains("shutdown")
                || (text.contains("restart") && text.contains("emergency"));
    }

    private boolean isSettingsPackage(String pkg) {
        return pkg.equals("com.android.settings")
                || pkg.equals("com.samsung.android.settings")
                || pkg.equals("com.coloros.settings")
                || pkg.equals("com.oplus.settings")
                || pkg.equals("com.vivo.settings")
                || pkg.equals("com.miui.securitycenter");
    }

    private boolean isPackageInstaller(String pkg) {
        return pkg.equals("com.android.packageinstaller")
                || pkg.equals("com.google.android.packageinstaller")
                || pkg.equals("com.miui.packageinstaller")
                || pkg.equals("com.samsung.android.packageinstaller");
    }

    /**
     * Returns "uninstall"/"admin" if this window is a Zovara uninstall,
     * app-info, or Device Admin screen; otherwise null.
     */
    private String uninstallReason(String pkg, String cls) {
        boolean uninstallCls = cls.contains("uninstall");
        boolean appInfoCls = cls.contains("installedappdetails")
                || cls.contains("appinfo")
                || cls.contains("applicationdetails");
        boolean adminCls = cls.contains("deviceadmin");
        if (!uninstallCls && !appInfoCls && !adminCls) return null;
        if (!isSettingsPackage(pkg) && !isPackageInstaller(pkg)
                && !pkg.equals("android")) {
            return null;
        }
        // Only gate Zovara's own screens. If the window text cannot be
        // read at all, fail safe and gate (owner PIN still exits).
        Boolean mentionsZovara = windowMentionsZovara();
        if (mentionsZovara != null && !mentionsZovara) return null;
        return adminCls ? "admin" : "uninstall";
    }

    /** Event text + (system windows only) a shallow window-text scan. */
    private String windowText(AccessibilityEvent event) {
        StringBuilder sb = new StringBuilder();
        if (event.getText() != null) {
            for (CharSequence t : event.getText()) {
                if (t != null) sb.append(t).append(' ');
            }
        }
        if (event.getContentDescription() != null) {
            sb.append(event.getContentDescription()).append(' ');
        }
        String scanned = scanWindowText();
        if (scanned != null) sb.append(scanned);
        return sb.toString().toLowerCase(Locale.US);
    }

    /** True/false if window text was readable; null if unavailable. */
    private Boolean windowMentionsZovara() {
        String text = scanWindowText();
        if (text == null) return null;
        return text.toLowerCase(Locale.US).contains("zovara");
    }

    /**
     * Shallow, bounded scan of visible text/content-descriptions.
     * Result is used for a single contains-check and discarded.
     */
    private String scanWindowText() {
        AccessibilityNodeInfo root = null;
        try {
            root = getRootInActiveWindow();
            if (root == null) return null;
            StringBuilder sb = new StringBuilder();
            int[] budget = {220};
            collectText(root, sb, budget);
            return sb.toString();
        } catch (Exception e) {
            return null;
        } finally {
            if (root != null) {
                try { root.recycle(); } catch (Exception ignored) {}
            }
        }
    }

    private void collectText(AccessibilityNodeInfo node, StringBuilder sb,
                             int[] budget) {
        if (node == null || budget[0]-- <= 0 || sb.length() > 4000) return;
        CharSequence t = node.getText();
        if (t != null) sb.append(t).append(' ');
        CharSequence d = node.getContentDescription();
        if (d != null) sb.append(d).append(' ');
        int children = node.getChildCount();
        for (int i = 0; i < children && budget[0] > 0; i++) {
            AccessibilityNodeInfo child = null;
            try {
                child = node.getChild(i);
                collectText(child, sb, budget);
            } catch (Exception ignored) {
            } finally {
                if (child != null) {
                    try { child.recycle(); } catch (Exception ignored) {}
                }
            }
        }
    }
}
