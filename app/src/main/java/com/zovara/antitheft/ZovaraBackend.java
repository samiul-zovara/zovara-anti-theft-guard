package com.zovara.antitheft;

import android.content.Context;
import android.location.Location;

import java.util.List;

/**
 * Backend contract for Zovara Phase 2 (cloud live tracking + remote commands).
 *
 * Two implementations:
 *  - {@link LocalBackend}: on-device pairing + command queue for testing.
 *    Works today with no account and no server.
 *  - {@link FirebaseBackend}: Firebase Firestore + FCM structure. Goes live
 *    only after Samiul creates a Firebase project and adds
 *    google-services.json + the Firebase SDKs (see README "Firebase setup").
 *
 * Remote commands travel by push/backend only. Zovara never requests
 * SMS or call-log permissions (Google Play restricts them).
 */
public interface ZovaraBackend {

    /** True only when a real cloud project is configured. Never faked. */
    boolean isCloudConfigured(Context ctx);

    /** Human-readable backend status for the UI. */
    String statusText(Context ctx);

    /** Stable ID for this phone, e.g. ZVR-8F3K2Q. Created once. */
    String thisDeviceId(Context ctx);

    /** Generate a fresh 6-digit pairing code (valid 10 minutes). */
    String generatePairingCode(Context ctx);

    /** Current pairing code if still valid, else "". */
    String currentPairingCode(Context ctx);

    /** Save the other phone this device may control / be controlled by. */
    void savePairedDevice(Context ctx, String deviceId, String pairingCode);

    String pairedDeviceId(Context ctx);

    /** Queue (and, when cloud is live, send) a command to a paired phone. */
    RemoteCommand sendCommand(Context ctx, String type, String targetDeviceId);

    /** Commands waiting to run on THIS phone. */
    List<RemoteCommand> pendingCommandsForThisDevice(Context ctx);

    void markCommandDone(Context ctx, String commandId, boolean success);

    /** Full command history, newest first. */
    List<RemoteCommand> commandHistory(Context ctx);

    /** Publish a live-tracking location point for this phone. */
    void publishLocation(Context ctx, Location location);

    /** Last live location point known for this phone (display text). */
    String lastLiveLocationText(Context ctx);
}
