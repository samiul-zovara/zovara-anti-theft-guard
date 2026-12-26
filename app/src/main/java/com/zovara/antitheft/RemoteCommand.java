package com.zovara.antitheft;

/** A remote command sent to a paired phone. Original Zovara design. */
public final class RemoteCommand {
    public static final String LOCATE = "LOCATE";
    public static final String ALARM = "ALARM";
    public static final String LOCK = "LOCK";
    public static final String LOST_MODE = "LOST_MODE";

    public static final String STATUS_QUEUED = "QUEUED";
    public static final String STATUS_SENT = "SENT";
    public static final String STATUS_DONE = "DONE";
    public static final String STATUS_FAILED = "FAILED";

    public final String id;
    public final String type;
    public final String targetDeviceId;
    public final String sourceDeviceId;
    public String status;
    public final long createdAt;

    public RemoteCommand(String id, String type, String targetDeviceId,
                         String sourceDeviceId, String status, long createdAt) {
        this.id = id; this.type = type; this.targetDeviceId = targetDeviceId;
        this.sourceDeviceId = sourceDeviceId; this.status = status;
        this.createdAt = createdAt;
    }

    public String label() {
        switch (type) {
            case LOCATE: return "Locate";
            case ALARM: return "Alarm";
            case LOCK: return "Lock";
            case LOST_MODE: return "Lost Mode";
            default: return type;
        }
    }

    /** Pipe-delimited storage form (IDs/types never contain '|'). */
    public String serialize() {
        return id + "|" + type + "|" + targetDeviceId + "|" + sourceDeviceId
                + "|" + status + "|" + createdAt;
    }

    public static RemoteCommand parse(String line) {
        try {
            String[] p = line.split("\\|", -1);
            if (p.length != 6) return null;
            return new RemoteCommand(p[0], p[1], p[2], p[3], p[4], Long.parseLong(p[5]));
        } catch (Exception e) { return null; }
    }
}
