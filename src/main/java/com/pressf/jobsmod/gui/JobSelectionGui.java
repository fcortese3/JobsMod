package com.pressf.jobsmod.gui;

import com.pressf.jobsmod.config.JobsConfig;
import com.pressf.jobsmod.job.Job;
import com.pressf.jobsmod.job.JobManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

/**
 * Builds and opens the chest inventory used to pick a job.
 *
 * <p>Each job is represented as a single item whose meta carries the job id in
 * a {@link org.bukkit.persistence.PersistentDataContainer} keyed by
 * {@link #jobIdKey()}. The click listener reads that key back out — no fragile
 * slot-matching or display-name parsing.</p>
 */
public final class JobSelectionGui {

    private final JobManager manager;
    private final JobsConfig config;
    private final NamespacedKey jobIdKey;

    public JobSelectionGui(JobManager manager, JobsConfig config, NamespacedKey jobIdKey) {
        this.manager = manager;
        this.config = config;
        this.jobIdKey = jobIdKey;
    }

    public NamespacedKey jobIdKey() {
        return jobIdKey;
    }

    /**
     * Mark the player as pending, freeze them with potion effects, and open
     * the selection GUI. Use this to start a forced selection flow.
     */
    public void startSelection(Player player) {
        manager.markPending(player.getUniqueId());
        applyFreeze(player);
        open(player);
    }

    /** Remove the "frozen in selection" potion effects. */
    public void clearFreeze(Player player) {
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        player.removePotionEffect(PotionEffectType.MINING_FATIGUE);
        player.removePotionEffect(PotionEffectType.SLOWNESS);
    }

    private void applyFreeze(Player player) {
        int forever = Integer.MAX_VALUE;
        player.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, forever, 0, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, forever, 9, false, false, false));
        player.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, forever, 9, false, false, false));
    }

    /** Build a fresh inventory for this player and open it. */
    public void open(Player player) {
        Component title = Component.text(config.guiTitle());
        JobSelectionHolder holder = new JobSelectionHolder(config.guiSize(), title);
        Inventory inv = holder.getInventory();

        Collection<Job> jobs = manager.registry().all();
        List<Integer> slots = config.guiJobSlots();

        int i = 0;
        for (Job job : jobs) {
            if (i >= slots.size()) break; // more jobs than configured slots — ignore extras
            int slot = slots.get(i++);
            if (slot < 0 || slot >= inv.getSize()) continue;
            inv.setItem(slot, buildJobItem(player, job));
        }

        player.openInventory(inv);
    }

    private ItemStack buildJobItem(Player viewer, Job job) {
        ItemStack stack = new ItemStack(job.icon());
        stack.editMeta(meta -> {
            Component name = Component.text(job.displayNameRaw(), job.color())
                    .decoration(TextDecoration.ITALIC, false)
                    .decoration(TextDecoration.BOLD, true);
            meta.displayName(name);

            List<Component> lore = new ArrayList<>();
            if (!job.tagline().isBlank()) {
                lore.add(plain(job.tagline(), NamedTextColor.GRAY));
                lore.add(Component.empty());
            }

            lore.add(plain("Buffs", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true));
            for (String line : job.displayBuffs()) lore.add(plain("+ " + line, NamedTextColor.GREEN));
            lore.add(Component.empty());

            lore.add(plain("Debuffs", NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
            for (String line : job.displayDebuffs()) lore.add(plain("- " + line, NamedTextColor.RED));
            lore.add(Component.empty());

            // Quota + cooldown info
            lore.add(plain("Quota: " + job.quota() + " per 5 days", NamedTextColor.AQUA));

            long remaining = manager.cooldownRemainingMillis(viewer.getUniqueId());
            Job current = manager.getJob(viewer.getUniqueId());
            if (current != null && current.id().equals(job.id())) {
                lore.add(plain("Currently selected", NamedTextColor.YELLOW));
            } else if (remaining > 0L) {
                lore.add(plain("On cooldown: " + formatDuration(remaining), NamedTextColor.DARK_RED));
            } else {
                lore.add(plain("Click to select", NamedTextColor.WHITE));
            }

            meta.lore(lore);
            meta.getPersistentDataContainer().set(jobIdKey, PersistentDataType.STRING, job.id());
        });
        return stack;
    }

    private Component plain(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private String formatDuration(long millis) {
        long totalMinutes = millis / 60_000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m";
        return (millis / 1000L) + "s";
    }
}
