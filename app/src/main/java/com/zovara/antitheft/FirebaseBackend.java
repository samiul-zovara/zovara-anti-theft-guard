package com.zovara.antitheft;

import android.content.Context;
import android.location.Location;

import java.io.InputStream;
import java.util.List;

/**
 * Firebase Firestore + FCM backend structure for Zovara Phase 2.
 *
 * STATUS: NOT LIVE until Samiul completes Firebase setup (README:
 * "Firebase setup for Samiul"). This class deliberately does not fake
 * cloud sync: until app/google-services.json exists AND the Firebase
 * SDKs are added, every call delegates to {@link LocalBackend} and
 * {@link #isCloudConfigured} returns false, which the UI shows honestly.
 *
 * Planned Firestore schema (original Zovara design):
 *   devices/{deviceId}
 *       ownerUid, displayName, fcmToken, pairedWith, updatedAt
 *       lastLocation: { lat, lng, accuracy, time }
 *   devices/{deviceId}/locations/{autoId}
 *       lat, lng, accuracy, time            (live-tracking trail)
 *   commands/{commandId}
 *       type (LOCATE|ALARM|LOCK|LOST_MODE), targetDeviceId,
 *       sourceDeviceId, status (QUEUED|SENT|DONE|FAILED), createdAt
 *
 * Planned FCM data message to the target phone:
 *   { "zovara_command": "ALARM", "command_id": "...", "target": "ZVR-XXXXXX" }
 * The receiving service then runs the same executor used by the local
 * queue in MainActivity. Security rules must allow a signed-in owner to
 * read/write only their own devices and commands they sent.
 *
 * To go live (developer steps):
 *   1. Create Firebase project, register Android app com.zovara.antitheft.
 *   2. Put google-services.json in app/ and apply the google-services
 *      Gradle plugin.
 *   3. Add firebase-firestore + firebase-messaging dependencies.
 *   4. Replace the LocalBackend delegation below with Firestore writes
 *      and an FCM send (via a small Cloud Function — never embed a
 *      server key in the app).
 *   5. Add Firebase Auth sign-in and the security rules above.
 */
public final class FirebaseBackend implements ZovaraBackend {

    private final LocalBackend local = new LocalBackend();

    /** True only when google-services.json is bundled with the app. */
    public boolean hasFirebaseConfig(Context ctx) {
        try (InputStream in = ctx.getAssets().open("google-services.json")) {
            return in.available() > 0;
        } catch (Exception e) {
            return false;
        }
    }

    @Override public boolean isCloudConfigured(Context ctx) {
        // Even with the config file present, the Firestore/FCM SDK calls
        // below are not wired yet, so we keep reporting "not live".
        return false;
    }

    @Override public String statusText(Context ctx) {
        if (hasFirebaseConfig(ctx)) {
            return "Firebase config found, but cloud sync code is not wired yet. "
                    + "Local test mode is active.";
        }
        return "Cloud not set up yet — Firebase project + google-services.json "
                + "needed (simple steps in README). Local test mode is active.";
    }

    // Until Firebase is wired, everything uses the honest local queue.
    @Override public String thisDeviceId(Context ctx) { return local.thisDeviceId(ctx); }
    @Override public String generatePairingCode(Context ctx) { return local.generatePairingCode(ctx); }
    @Override public String currentPairingCode(Context ctx) { return local.currentPairingCode(ctx); }
    @Override public void savePairedDevice(Context ctx, String d, String c) { local.savePairedDevice(ctx, d, c); }
    @Override public String pairedDeviceId(Context ctx) { return local.pairedDeviceId(ctx); }
    @Override public RemoteCommand sendCommand(Context ctx, String t, String target) { return local.sendCommand(ctx, t, target); }
    @Override public List<RemoteCommand> pendingCommandsForThisDevice(Context ctx) { return local.pendingCommandsForThisDevice(ctx); }
    @Override public void markCommandDone(Context ctx, String id, boolean ok) { local.markCommandDone(ctx, id, ok); }
    @Override public List<RemoteCommand> commandHistory(Context ctx) { return local.commandHistory(ctx); }
    @Override public void publishLocation(Context ctx, Location loc) { local.publishLocation(ctx, loc); }
    @Override public String lastLiveLocationText(Context ctx) { return local.lastLiveLocationText(ctx); }
}
