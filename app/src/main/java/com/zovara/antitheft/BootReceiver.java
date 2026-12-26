package com.zovara.antitheft;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Restarts opt-in live tracking after reboot if the owner left it ON. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        if (Store.prefs(context).getBoolean("p2_live_tracking", false)) {
            try {
                LiveTrackingService.start(context);
                Store.logEvent(context, "Live tracking restarted after reboot");
            } catch (Exception e) {
                Store.logEvent(context, "Live tracking restart failed: " + e.getMessage());
            }
        }
    }
}
