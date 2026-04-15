package com.pressf.jobsmod.storage;

import java.util.UUID;

/**
 * Per-player persisted state: current job and timestamps.
 *
 * <p>Timestamps are epoch millis (clock-skew safe across server downtime).</p>
 */
public final class PlayerData {

    private final UUID uuid;
    private String jobId;            // null = no job yet
    private long assignedAtMillis;   // 0 = never assigned
    private long lastSwitchedAtMillis; // 0 = first-ever selection (no cooldown applies)

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public PlayerData(UUID uuid, String jobId, long assignedAtMillis, long lastSwitchedAtMillis) {
        this.uuid = uuid;
        this.jobId = jobId;
        this.assignedAtMillis = assignedAtMillis;
        this.lastSwitchedAtMillis = lastSwitchedAtMillis;
    }

    public UUID uuid() { return uuid; }
    public String jobId() { return jobId; }
    public long assignedAtMillis() { return assignedAtMillis; }
    public long lastSwitchedAtMillis() { return lastSwitchedAtMillis; }

    public boolean hasJob() { return jobId != null; }

    /**
     * Assign a job and stamp both timestamps to {@code nowMillis}. The cooldown
     * gate is enforced in {@link com.pressf.jobsmod.job.JobManager}, which
     * skips the check on a player's first-ever selection.
     */
    public void setJob(String jobId, long nowMillis) {
        this.jobId = jobId;
        this.assignedAtMillis = nowMillis;
        this.lastSwitchedAtMillis = nowMillis;
    }

    /** Admin override: wipe cooldown timestamps so the player can switch freely. */
    public void resetCooldown() {
        this.lastSwitchedAtMillis = 0L;
    }
}
