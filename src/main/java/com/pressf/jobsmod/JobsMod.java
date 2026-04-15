package com.pressf.jobsmod;

import com.pressf.jobsmod.command.JobCommand;
import com.pressf.jobsmod.config.JobsConfig;
import com.pressf.jobsmod.gui.JobSelectionGui;
import com.pressf.jobsmod.gui.JobSelectionListener;
import com.pressf.jobsmod.job.JobManager;
import com.pressf.jobsmod.job.JobRegistry;
import com.pressf.jobsmod.listener.PendingSelectionListener;
import com.pressf.jobsmod.listener.PlayerJoinListener;
import com.pressf.jobsmod.storage.PlayerDataStore;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class JobsMod extends JavaPlugin {

    private JobsConfig jobsConfig;
    private JobRegistry jobRegistry;
    private PlayerDataStore playerDataStore;
    private JobManager jobManager;
    private JobSelectionGui jobSelectionGui;

    @Override
    public void onEnable() {
        getLogger().info("Enabling JobsMod v" + getPluginMeta().getVersion());

        // --- Configs ---
        this.jobsConfig = new JobsConfig(this);
        jobsConfig.load();

        this.jobRegistry = new JobRegistry(this);
        jobRegistry.load();
        if (jobRegistry.size() == 0) {
            getLogger().severe("No jobs loaded from jobs.yml — disabling plugin.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        // --- Storage ---
        this.playerDataStore = new PlayerDataStore(this);
        playerDataStore.load();
        playerDataStore.startAutosave(jobsConfig.autosaveIntervalSeconds());

        // --- Managers ---
        this.jobManager = new JobManager(jobRegistry, playerDataStore, jobsConfig);

        // --- GUI ---
        NamespacedKey jobIdKey = new NamespacedKey(this, "job-id");
        this.jobSelectionGui = new JobSelectionGui(jobManager, jobsConfig, jobIdKey);

        // --- Command ---
        PluginCommand jobCmd = getCommand("job");
        if (jobCmd == null) {
            getLogger().severe("/job command is not registered in plugin.yml — disabling plugin.");
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        JobCommand handler = new JobCommand(jobManager, jobSelectionGui, jobsConfig);
        jobCmd.setExecutor(handler);
        jobCmd.setTabCompleter(handler);

        // --- Listeners ---
        Bukkit.getPluginManager().registerEvents(new JobSelectionListener(this, jobManager, jobSelectionGui), this);
        Bukkit.getPluginManager().registerEvents(new PlayerJoinListener(this, jobManager, jobSelectionGui, jobsConfig), this);
        Bukkit.getPluginManager().registerEvents(new PendingSelectionListener(jobManager), this);

        // --- Reload recovery ---
        // If the plugin was /reloaded while players were online, re-open the GUI
        // for anyone without a job when force-selection is enabled.
        if (jobsConfig.forceSelectionOnFirstJoin()) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (!jobManager.hasJob(p.getUniqueId())) {
                    jobSelectionGui.startSelection(p);
                }
            }
        }

        getLogger().info("JobsMod ready.");
    }

    @Override
    public void onDisable() {
        getLogger().info("Disabling JobsMod");
        if (playerDataStore != null) {
            playerDataStore.saveSync();
        }
        // Clear freezes so players aren't stuck if the plugin unloads mid-selection.
        if (jobSelectionGui != null) {
            for (Player p : Bukkit.getOnlinePlayers()) {
                if (jobManager != null && jobManager.isPending(p.getUniqueId())) {
                    jobSelectionGui.clearFreeze(p);
                    p.closeInventory();
                }
            }
        }
    }

    // --- Accessors (useful for tests / future phases) ---
    public JobsConfig jobsConfig() { return jobsConfig; }
    public JobRegistry jobRegistry() { return jobRegistry; }
    public PlayerDataStore playerDataStore() { return playerDataStore; }
    public JobManager jobManager() { return jobManager; }
    public JobSelectionGui jobSelectionGui() { return jobSelectionGui; }
}
