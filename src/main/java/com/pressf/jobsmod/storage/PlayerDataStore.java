package com.pressf.jobsmod.storage;

import org.bukkit.Bukkit;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;

/**
 * Loads and persists per-player job data in {@code players.yml}.
 *
 * <p>Design notes:</p>
 * <ul>
 *   <li>All mutation happens on the main thread; only the in-memory map is
 *       {@link ConcurrentHashMap} to allow the async save task to snapshot safely.</li>
 *   <li>A dirty flag + periodic async save prevents disk thrashing.</li>
 *   <li>{@link #saveSync()} is called on {@code onDisable} to guarantee durability.</li>
 * </ul>
 */
public final class PlayerDataStore {

    private static final String FILE_NAME = "players.yml";

    private final Plugin plugin;
    private final File file;
    private final Map<UUID, PlayerData> data = new ConcurrentHashMap<>();
    private final AtomicBoolean dirty = new AtomicBoolean(false);

    private BukkitTask autosaveTask;

    public PlayerDataStore(Plugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), FILE_NAME);
    }

    /** Load from disk. Call once on enable. */
    public void load() {
        data.clear();
        if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
            plugin.getLogger().warning("Could not create data folder: " + plugin.getDataFolder());
        }
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection root = yaml.getConfigurationSection("players");
        if (root == null) return;

        for (String key : root.getKeys(false)) {
            try {
                UUID uuid = UUID.fromString(key);
                ConfigurationSection s = root.getConfigurationSection(key);
                if (s == null) continue;
                String jobId = s.getString("job");
                long assignedAt = s.getLong("assignedAt", 0L);
                long lastSwitchedAt = s.getLong("lastSwitchedAt", 0L);
                data.put(uuid, new PlayerData(uuid, jobId, assignedAt, lastSwitchedAt));
            } catch (IllegalArgumentException e) {
                plugin.getLogger().warning("Skipping invalid UUID in players.yml: " + key);
            }
        }
        plugin.getLogger().info("Loaded " + data.size() + " player records from " + FILE_NAME);
    }

    /** Fetch or create an empty record. Never returns null. */
    public PlayerData getOrCreate(UUID uuid) {
        return data.computeIfAbsent(uuid, PlayerData::new);
    }

    /** Fetch a record if one exists. May return null. */
    public PlayerData get(UUID uuid) {
        return data.get(uuid);
    }

    public void markDirty() {
        dirty.set(true);
    }

    /** Start the periodic async save task. */
    public void startAutosave(long intervalSeconds) {
        if (autosaveTask != null) autosaveTask.cancel();
        long ticks = intervalSeconds * 20L;
        autosaveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::saveIfDirtyAsync, ticks, ticks);
    }

    /** Save asynchronously only if dirty. Safe to call from any thread. */
    public void saveIfDirtyAsync() {
        if (!dirty.compareAndSet(true, false)) return;
        try {
            writeToDisk();
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Async save of players.yml failed", e);
            dirty.set(true); // try again next tick
        }
    }

    /** Synchronous save (call from onDisable). */
    public void saveSync() {
        if (autosaveTask != null) {
            autosaveTask.cancel();
            autosaveTask = null;
        }
        dirty.set(false);
        try {
            writeToDisk();
        } catch (IOException e) {
            plugin.getLogger().log(Level.SEVERE, "Sync save of players.yml failed", e);
        }
    }

    private synchronized void writeToDisk() throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerData> e : data.entrySet()) {
            PlayerData pd = e.getValue();
            String path = "players." + e.getKey();
            if (pd.jobId() != null) yaml.set(path + ".job", pd.jobId());
            yaml.set(path + ".assignedAt", pd.assignedAtMillis());
            yaml.set(path + ".lastSwitchedAt", pd.lastSwitchedAtMillis());
        }
        yaml.save(file);
    }

    /** For debugging/inspection. */
    public Map<UUID, PlayerData> snapshot() {
        return Collections.unmodifiableMap(data);
    }
}
