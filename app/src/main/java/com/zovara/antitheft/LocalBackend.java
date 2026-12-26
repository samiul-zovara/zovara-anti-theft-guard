package com.zovara.antitheft;

import android.content.Context;
import android.content.SharedPreferences;
import android.location.Location;

import java.security.SecureRandom;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * On-device Phase 2 backend for testing: pairing IDs/codes, a local
 * command queue + history, and live-location points stored in
 * SharedPreferences. This is NOT cloud sync — commands queued here run
 * on this phone (test mode) until Firebase is configured.
 */
public final class LocalBackend implements ZovaraBackend {

    private static final String KEY_COMMANDS = "p2_commands";
    private static final long PAIRING_VALID_MS = 10 * 60 * 1000L;

    @Override public boolean isCloudConfigured(Context ctx) { return false; }

    @Override public String statusText(Context ctx) {
        return "Local test mode — pairing and command queue work on this phone. "
                + "Cloud sync needs Firebase setup (see below).";
    }

    @Override public String thisDeviceId(Context ctx) {
        SharedPreferences p = Store.prefs(ctx);
        String id = p.getString("p2_device_id", "");
        if (id.isEmpty()) {
            String raw = UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.US);
            id = "ZVR-" + raw.substring(0, 6);
            p.edit().putString("p2_device_id", id).apply();
        }
        return id;
    }

    @Override public String generatePairingCode(Context ctx) {
        String code = String.format(Locale.US, "%06d",
                new SecureRandom().nextInt(1_000_000));
        Store.prefs(ctx).edit()
                .putString("p2_pairing_code", code)
                .putLong("p2_pairing_expiry", System.currentTimeMillis() + PAIRING_VALID_MS)
                .apply();
        Store.logEvent(ctx, "Pairing code generated (valid 10 minutes)");
        return code;
    }

    @Override public String currentPairingCode(Context ctx) {
        SharedPreferences p = Store.prefs(ctx);
        long expiry = p.getLong("p2_pairing_expiry", 0);
        if (System.currentTimeMillis() > expiry) return "";
        return p.getString("p2_pairing_code", "");
    }

    @Override public void savePairedDevice(Context ctx, String deviceId, String pairingCode) {
        Store.prefs(ctx).edit()
                .putString("p2_paired_device", deviceId.trim().toUpperCase(Locale.US))
                .putString("p2_paired_code", pairingCode.trim())
                .apply();
        Store.logEvent(ctx, "Paired phone saved: " + deviceId.trim().toUpperCase(Locale.US));
    }

    @Override public String pairedDeviceId(Context ctx) {
        return Store.prefs(ctx).getString("p2_paired_device", "");
    }

    private List<RemoteCommand> loadAll(Context ctx) {
        List<RemoteCommand> out = new ArrayList<>();
        String raw = Store.prefs(ctx).getString(KEY_COMMANDS, "");
        if (raw.isEmpty()) return out;
        for (String line : raw.split("\n")) {
            RemoteCommand c = RemoteCommand.parse(line.trim());
            if (c != null) out.add(c);
        }
        return out;
    }

    private void saveAll(Context ctx, List<RemoteCommand> commands) {
        StringBuilder sb = new StringBuilder();
        int limit = Math.min(commands.size(), 50);
        for (int i = 0; i < limit; i++) {
            if (i > 0) sb.append("\n");
            sb.append(commands.get(i).serialize());
        }
        Store.prefs(ctx).edit().putString(KEY_COMMANDS, sb.toString()).apply();
    }

    @Override public RemoteCommand sendCommand(Context ctx, String type, String targetDeviceId) {
        RemoteCommand cmd = new RemoteCommand(
                UUID.randomUUID().toString().substring(0, 8),
                type,
                targetDeviceId.trim().toUpperCase(Locale.US),
                thisDeviceId(ctx),
                RemoteCommand.STATUS_QUEUED,
                System.currentTimeMillis());
        List<RemoteCommand> all = loadAll(ctx);
        all.add(0, cmd);
        saveAll(ctx, all);
        Store.logEvent(ctx, "Remote command queued: " + cmd.label()
                + " -> " + cmd.targetDeviceId + " (local test queue)");
        return cmd;
    }

    @Override public List<RemoteCommand> pendingCommandsForThisDevice(Context ctx) {
        String me = thisDeviceId(ctx);
        List<RemoteCommand> out = new ArrayList<>();
        for (RemoteCommand c : loadAll(ctx)) {
            if (c.targetDeviceId.equals(me)
                    && RemoteCommand.STATUS_QUEUED.equals(c.status)) out.add(c);
        }
        return out;
    }

    @Override public void markCommandDone(Context ctx, String commandId, boolean success) {
        List<RemoteCommand> all = loadAll(ctx);
        for (RemoteCommand c : all) {
            if (c.id.equals(commandId)) {
                c.status = success ? RemoteCommand.STATUS_DONE : RemoteCommand.STATUS_FAILED;
            }
        }
        saveAll(ctx, all);
    }

    @Override public List<RemoteCommand> commandHistory(Context ctx) {
        return loadAll(ctx);
    }

    @Override public void publishLocation(Context ctx, Location location) {
        String when = new SimpleDateFormat("dd MMM, HH:mm:ss", Locale.ENGLISH)
                .format(new Date(location.getTime()));
        String text = String.format(Locale.US, "%.6f, %.6f (%s)",
                location.getLatitude(), location.getLongitude(), when);
        Store.prefs(ctx).edit()
                .putString("p2_live_location", text)
                .putString("last_location", text)
                .putString("last_lat", String.valueOf(location.getLatitude()))
                .putString("last_lng", String.valueOf(location.getLongitude()))
                .putLong("last_loc_time", location.getTime())
                .apply();
    }

    @Override public String lastLiveLocationText(Context ctx) {
        return Store.prefs(ctx).getString("p2_live_location", "");
    }
}
