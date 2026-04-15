package com.pressf.jobsmod.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Typed accessor for config.yml. Values are snapshotted at load time so we
 * don't re-read the FileConfiguration on every access.
 */
public final class JobsConfig {

    private final Plugin plugin;

    private long jobSwitchCooldownMillis;
    private boolean forceSelectionOnFirstJoin;
    private int autosaveIntervalSeconds;
    private int guiSize;
    private String guiTitle;
    private List<Integer> guiJobSlots;

    public JobsConfig(Plugin plugin) {
        this.plugin = plugin;
    }

    public void load() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        int hours = cfg.getInt("job-switch-cooldown-hours", 48);
        this.jobSwitchCooldownMillis = hours * 60L * 60L * 1000L;

        this.forceSelectionOnFirstJoin = cfg.getBoolean("force-selection-on-first-join", true);
        this.autosaveIntervalSeconds = Math.max(10, cfg.getInt("autosave-interval-seconds", 60));

        int size = cfg.getInt("gui-size", 27);
        if (size < 9 || size > 54 || size % 9 != 0) {
            plugin.getLogger().warning("gui-size " + size + " is invalid (must be 9, 18, 27, 36, 45, or 54). Using 27.");
            size = 27;
        }
        this.guiSize = size;

        this.guiTitle = cfg.getString("gui-title", "Choose your Job");
        this.guiJobSlots = new ArrayList<>(cfg.getIntegerList("gui-job-slots"));
        if (this.guiJobSlots.isEmpty()) {
            plugin.getLogger().warning("gui-job-slots is empty. Using default slots [10,12,14,20,22,24].");
            this.guiJobSlots = List.of(10, 12, 14, 20, 22, 24);
        }
    }

    public long jobSwitchCooldownMillis() { return jobSwitchCooldownMillis; }
    public boolean forceSelectionOnFirstJoin() { return forceSelectionOnFirstJoin; }
    public int autosaveIntervalSeconds() { return autosaveIntervalSeconds; }
    public int guiSize() { return guiSize; }
    public String guiTitle() { return guiTitle; }
    public List<Integer> guiJobSlots() { return guiJobSlots; }
}
