package com.pressf.jobsmod.listener;

import com.pressf.jobsmod.config.JobsConfig;
import com.pressf.jobsmod.gui.JobSelectionGui;
import com.pressf.jobsmod.job.JobManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.Plugin;

/**
 * When a player joins without a job, start a forced-selection flow if the
 * config enables it, otherwise just send a reminder.
 */
public final class PlayerJoinListener implements Listener {

    private final Plugin plugin;
    private final JobManager manager;
    private final JobSelectionGui gui;
    private final JobsConfig config;

    public PlayerJoinListener(Plugin plugin, JobManager manager, JobSelectionGui gui, JobsConfig config) {
        this.plugin = plugin;
        this.manager = manager;
        this.gui = gui;
        this.config = config;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (manager.hasJob(player.getUniqueId())) return;

        if (config.forceSelectionOnFirstJoin()) {
            // Run on next tick so the client finishes joining before we open the inventory.
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline() && !manager.hasJob(player.getUniqueId())) {
                    gui.startSelection(player);
                }
            });
        } else {
            player.sendMessage(Component.text("You haven't chosen a job yet. Run ", NamedTextColor.YELLOW)
                    .append(Component.text("/job", NamedTextColor.AQUA))
                    .append(Component.text(" to pick one.", NamedTextColor.YELLOW)));
        }
    }
}
