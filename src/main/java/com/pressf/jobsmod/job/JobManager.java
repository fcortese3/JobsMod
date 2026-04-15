package com.pressf.jobsmod.job;

import com.pressf.jobsmod.config.JobsConfig;
import com.pressf.jobsmod.storage.PlayerData;
import com.pressf.jobsmod.storage.PlayerDataStore;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Business logic for assigning jobs, checking cooldowns, and tracking players
 * who are mid-selection.
 */
public final class JobManager {

    private final JobRegistry registry;
    private final PlayerDataStore store;
    private final JobsConfig config;

    /** UUIDs of players currently frozen in the selection GUI. */
    private final Set<UUID> pending = Collections.synchronizedSet(new HashSet<>());

    public JobManager(JobRegistry registry, PlayerDataStore store, JobsConfig config) {
        this.registry = registry;
        this.store = store;
        this.config = config;
    }

    public JobRegistry registry() { return registry; }
    public PlayerDataStore store() { return store; }

    public Job getJob(UUID uuid) {
        PlayerData pd = store.get(uuid);
        if (pd == null || pd.jobId() == null) return null;
        return registry.get(pd.jobId());
    }

    public boolean hasJob(UUID uuid) {
        return getJob(uuid) != null;
    }

    public void markPending(UUID uuid) {
        pending.add(uuid);
    }

    public boolean isPending(UUID uuid) {
        return pending.contains(uuid);
    }

    public void clearPending(UUID uuid) {
        pending.remove(uuid);
    }

    /** Returns 0 if the player can switch now; otherwise millis remaining. */
    public long cooldownRemainingMillis(UUID uuid) {
        PlayerData pd = store.get(uuid);
        if (pd == null || pd.lastSwitchedAtMillis() == 0L) return 0L;
        long elapsed = System.currentTimeMillis() - pd.lastSwitchedAtMillis();
        long remaining = config.jobSwitchCooldownMillis() - elapsed;
        return Math.max(0L, remaining);
    }

    /** Assignment outcomes. */
    public enum Result {
        SUCCESS,
        UNKNOWN_JOB,
        ON_COOLDOWN,
        ALREADY_HAS_JOB,  // (not used by /select — reserved for UI flows)
    }

    /**
     * Attempt to assign a job to a player. Respects the cooldown unless this is
     * the player's first-ever selection.
     */
    public Result assignJob(UUID uuid, String jobId) {
        Job job = registry.get(jobId);
        if (job == null) return Result.UNKNOWN_JOB;

        PlayerData pd = store.getOrCreate(uuid);
        boolean isFirst = !pd.hasJob();
        if (!isFirst && cooldownRemainingMillis(uuid) > 0L) {
            return Result.ON_COOLDOWN;
        }
        pd.setJob(job.id(), System.currentTimeMillis());
        store.markDirty();
        pending.remove(uuid);
        return Result.SUCCESS;
    }

    /** Admin: assign ignoring cooldowns. Works for offline players. */
    public Result adminSet(UUID uuid, String jobId) {
        Job job = registry.get(jobId);
        if (job == null) return Result.UNKNOWN_JOB;
        PlayerData pd = store.getOrCreate(uuid);
        pd.setJob(job.id(), System.currentTimeMillis());
        store.markDirty();
        pending.remove(uuid);
        return Result.SUCCESS;
    }

    /** Admin: wipe the switch cooldown so the player can reselect immediately. */
    public void adminResetCooldown(UUID uuid) {
        PlayerData pd = store.get(uuid);
        if (pd == null) return;
        pd.resetCooldown();
        store.markDirty();
    }
}
