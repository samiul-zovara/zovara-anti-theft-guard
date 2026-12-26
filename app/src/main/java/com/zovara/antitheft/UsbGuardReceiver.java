package com.zovara.antitheft;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * USB Guard: when a USB cable / charger is connected and the owner has
 * enabled USB Guard, Zovara opens a full-screen PIN prompt and logs the
 * event. Wrong PIN can trigger the loud alarm + intruder selfie.
 *
 * Honest Android limit: a normal app cannot fully block MTP file
 * transfer or USB debugging — that needs Device Owner mode. USB Guard
 * locks the screen behind the Zovara PIN, alarms, and logs instead.
 */
public class UsbGuardReceiver extends BroadcastReceiver {

    public static final String ACTION_USB_STATE = "android.hardware.usb.action.USB_STATE";

    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) return;
        boolean enabled = Store.prefs(context).getBoolean("feat_usb_guard", false);
        String action = intent.getAction();

        boolean connected;
        if (ACTION_USB_STATE.equals(action)) {
            connected = intent.getBooleanExtra("connected", false);
        } else if (Intent.ACTION_POWER_CONNECTED.equals(action)) {
            connected = true;
        } else if (Intent.ACTION_POWER_DISCONNECTED.equals(action)) {
            connected = false;
        } else {
            return;
        }

        if (!connected) {
            Store.prefs(context).edit().putBoolean("usb_guard_prompted", false).apply();
            if (enabled) Store.logEvent(context, "USB", "USB/charger disconnected");
            return;
        }
        if (!enabled) return;
        // Prompt once per connection, not on every broadcast repeat.
        if (Store.prefs(context).getBoolean("usb_guard_prompted", false)) return;
        Store.prefs(context).edit().putBoolean("usb_guard_prompted", true).apply();
        Store.logEvent(context, "USB", "USB/charger connected — USB Guard PIN prompt shown");

        Intent open = new Intent(context, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("usb_guard_prompt", true);
        context.startActivity(open);
    }
}
