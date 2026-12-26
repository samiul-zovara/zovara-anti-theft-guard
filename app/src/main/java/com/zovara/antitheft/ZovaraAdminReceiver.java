package com.zovara.antitheft;

import android.app.admin.DeviceAdminReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * Device Admin receiver. With the owner's permission this lets Zovara
 * lock the phone immediately (force-lock) and notice failed unlock
 * attempts on the system lock screen (watch-login).
 */
public class ZovaraAdminReceiver extends DeviceAdminReceiver {

    @Override
    public void onEnabled(Context context, Intent intent) {
        Store.logEvent(context, "Device Admin protection turned ON");
    }

    @Override
    public void onDisabled(Context context, Intent intent) {
        Store.logEvent(context, "Device Admin protection turned OFF");
    }

    @Override
    public void onPasswordFailed(Context context, Intent intent) {
        int count = Store.prefs(context).getInt("failed_unlocks", 0) + 1;
        Store.prefs(context).edit().putInt("failed_unlocks", count).apply();
        Store.logEvent(context, "Failed unlock attempt on lock screen (#" + count + ")");
    }

    @Override
    public void onPasswordSucceeded(Context context, Intent intent) {
        Store.prefs(context).edit().putInt("failed_unlocks", 0).apply();
    }
}
