package com.pressf.jobsmod.job;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;

import java.util.List;
import java.util.Map;

/**
 * Immutable description of a single job, loaded from jobs.yml.
 *
 * <p>Buff/debuff maps hold the raw numeric values as declared in YAML. They
 * are not applied by this milestone — the enforcement phase will consume them
 * via typed accessors on {@link #buffs()} and {@link #debuffs()}.</p>
 */
public final class Job {

    private final String id;
    private final String displayNameRaw;
    private final Component displayName;
    private final Material icon;
    private final NamedTextColor color;
    private final String tagline;
    private final int quota;
    private final Map<String, Object> buffs;
    private final Map<String, Object> debuffs;
    private final List<Material> craftableIronTools;
    private final List<String> displayBuffs;
    private final List<String> displayDebuffs;

    public Job(String id,
               String displayNameRaw,
               Material icon,
               NamedTextColor color,
               String tagline,
               int quota,
               Map<String, Object> buffs,
               Map<String, Object> debuffs,
               List<Material> craftableIronTools,
               List<String> displayBuffs,
               List<String> displayDebuffs) {
        this.id = id;
        this.displayNameRaw = displayNameRaw;
        this.displayName = Component.text(displayNameRaw, color);
        this.icon = icon;
        this.color = color;
        this.tagline = tagline;
        this.quota = quota;
        this.buffs = Map.copyOf(buffs);
        this.debuffs = Map.copyOf(debuffs);
        this.craftableIronTools = List.copyOf(craftableIronTools);
        this.displayBuffs = List.copyOf(displayBuffs);
        this.displayDebuffs = List.copyOf(displayDebuffs);
    }

    public String id() { return id; }
    public String displayNameRaw() { return displayNameRaw; }
    public Component displayName() { return displayName; }
    public Material icon() { return icon; }
    public NamedTextColor color() { return color; }
    public String tagline() { return tagline; }
    public int quota() { return quota; }
    public Map<String, Object> buffs() { return buffs; }
    public Map<String, Object> debuffs() { return debuffs; }
    public List<Material> craftableIronTools() { return craftableIronTools; }
    public List<String> displayBuffs() { return displayBuffs; }
    public List<String> displayDebuffs() { return displayDebuffs; }
}
