package com.pressf.jobsmod.gui;

import com.pressf.jobsmod.job.Job;
import com.pressf.jobsmod.job.JobManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

/**
 * Translates inventory events on the job-selection GUI into {@link JobManager}
 * calls, and reopens the GUI if a pending player closes it.
 */
public final class JobSelectionListener implements Listener {

    private final Plugin plugin;
    private final JobManager manager;
    private final JobSelectionGui gui;

    public JobSelectionListener(Plugin plugin, JobManager manager, JobSelectionGui gui) {
        this.plugin = plugin;
        this.manager = manager;
        this.gui = gui;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof JobSelectionHolder)) return;

        // Always cancel — hotbar swaps, shift-clicks, drag-drops, number keys...
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player player)) return;

        // Only react to clicks on one of our job items (not player inventory).
        if (event.getClickedInventory() == null || event.getClickedInventory().getHolder() == null
                || !(event.getClickedInventory().getHolder() instanceof JobSelectionHolder)) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || !clicked.hasItemMeta()) return;

        String jobId = clicked.getItemMeta().getPersistentDataContainer()
                .get(gui.jobIdKey(), PersistentDataType.STRING);
        if (jobId == null) return;

        JobManager.Result result = manager.assignJob(player.getUniqueId(), jobId);
        switch (result) {
            case SUCCESS -> {
                Job job = manager.registry().get(jobId);
                player.sendMessage(Component.text("You are now a ", NamedTextColor.GREEN)
                        .append(job.displayName())
                        .append(Component.text(".", NamedTextColor.GREEN)));
                gui.clearFreeze(player);
                player.closeInventory();
                manager.clearPending(player.getUniqueId());
            }
            case ON_COOLDOWN -> {
                long remaining = manager.cooldownRemainingMillis(player.getUniqueId());
                player.sendMessage(Component.text("You can't switch jobs yet. " + formatDuration(remaining) + " remaining.", NamedTextColor.RED));
            }
            case UNKNOWN_JOB -> player.sendMessage(Component.text("Unknown job.", NamedTextColor.RED));
            default -> {}
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof JobSelectionHolder)) return;
        if (!(event.getPlayer() instanceof Player player)) return;

        if (!manager.isPending(player.getUniqueId())) return;

        // Reopen next tick. Guard against logout — player.isOnline() must still be true.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (player.isOnline() && manager.isPending(player.getUniqueId())) {
                gui.open(player);
            }
        });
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
