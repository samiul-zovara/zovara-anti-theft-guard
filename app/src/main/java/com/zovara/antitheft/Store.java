package com.zovara.antitheft;

import android.content.Context;
import android.content.SharedPreferences;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Small local storage helper (SharedPreferences). No backend in Phase 1. */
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
}
