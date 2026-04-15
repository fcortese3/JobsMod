package com.pressf.jobsmod.job;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;

import java.io.File;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;

/**
 * Loads and exposes the set of jobs declared in {@code jobs.yml}.
 *
 * <p>Job order in the file determines GUI order — use a {@link LinkedHashMap}
 * to preserve insertion order.</p>
 */
public final class JobRegistry {

    private final Plugin plugin;
    private final Map<String, Job> jobs = new LinkedHashMap<>();

    public JobRegistry(Plugin plugin) {
        this.plugin = plugin;
    }

    /**
     * Load jobs.yml from the plugin data folder, falling back to the jar's
     * default resource if absent.
     */
    public void load() {
        jobs.clear();

        File file = new File(plugin.getDataFolder(), "jobs.yml");
        if (!file.exists()) {
            plugin.saveResource("jobs.yml", false);
        }

        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection jobsSection = yaml.getConfigurationSection("jobs");
        if (jobsSection == null) {
            plugin.getLogger().severe("jobs.yml is missing the top-level 'jobs:' section. No jobs loaded.");
            return;
        }

        for (String id : jobsSection.getKeys(false)) {
            ConfigurationSection section = jobsSection.getConfigurationSection(id);
            if (section == null) continue;
            try {
                jobs.put(id.toLowerCase(Locale.ROOT), parseJob(id.toLowerCase(Locale.ROOT), section));
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING,
                        "Failed to parse job '" + id + "' in jobs.yml — skipping. " + e.getMessage());
            }
        }

        plugin.getLogger().info("Loaded " + jobs.size() + " jobs from jobs.yml: " + String.join(", ", jobs.keySet()));
    }

    private Job parseJob(String id, ConfigurationSection section) {
        String displayName = section.getString("display-name", id);

        Material icon = parseMaterial(section.getString("icon", "BARRIER"), Material.BARRIER, id);

        NamedTextColor color = parseColor(section.getString("color", "WHITE"), id);

        String tagline = section.getString("tagline", "");
        int quota = section.getInt("quota", 0);

        Map<String, Object> buffs = toFlatMap(section.getConfigurationSection("buffs"));
        Map<String, Object> debuffs = toFlatMap(section.getConfigurationSection("debuffs"));

        List<Material> craftable = new ArrayList<>();
        for (String mat : section.getStringList("craftable-iron-tools")) {
            Material parsed = parseMaterial(mat, null, id);
            if (parsed != null) craftable.add(parsed);
        }

        ConfigurationSection displaySection = section.getConfigurationSection("display");
        List<String> displayBuffs = displaySection != null ? displaySection.getStringList("buffs") : Collections.emptyList();
        List<String> displayDebuffs = displaySection != null ? displaySection.getStringList("debuffs") : Collections.emptyList();

        return new Job(id, displayName, icon, color, tagline, quota,
                buffs, debuffs, craftable, displayBuffs, displayDebuffs);
    }

    private Material parseMaterial(String name, Material fallback, String jobId) {
        if (name == null) return fallback;
        try {
            return Material.valueOf(name.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Unknown Material '" + name + "' for job '" + jobId
                    + "'. Using " + (fallback == null ? "skip" : fallback.name()) + ".");
            return fallback;
        }
    }

    private NamedTextColor parseColor(String name, String jobId) {
        if (name == null) return NamedTextColor.WHITE;
        NamedTextColor c = NamedTextColor.NAMES.value(name.trim().toLowerCase(Locale.ROOT));
        if (c == null) {
            plugin.getLogger().warning("Unknown color '" + name + "' for job '" + jobId + "'. Using WHITE.");
            return NamedTextColor.WHITE;
        }
        return c;
    }

    private Map<String, Object> toFlatMap(ConfigurationSection section) {
        if (section == null) return Collections.emptyMap();
        return new LinkedHashMap<>(section.getValues(false));
    }

    public Job get(String id) {
        if (id == null) return null;
        return jobs.get(id.toLowerCase(Locale.ROOT));
    }

    public Collection<Job> all() {
        return Collections.unmodifiableCollection(jobs.values());
    }

    public int size() { return jobs.size(); }

    public boolean contains(String id) {
        return id != null && jobs.containsKey(id.toLowerCase(Locale.ROOT));
    }
}
