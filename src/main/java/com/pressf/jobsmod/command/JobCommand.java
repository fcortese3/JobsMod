package com.pressf.jobsmod.command;

import com.pressf.jobsmod.config.JobsConfig;
import com.pressf.jobsmod.gui.JobSelectionGui;
import com.pressf.jobsmod.job.Job;
import com.pressf.jobsmod.job.JobManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Handles all {@code /job} subcommands and tab completion.
 */
public final class JobCommand implements CommandExecutor, TabCompleter {

    private static final String PERM_ADMIN = "jobsmod.command.job.admin";

    private final JobManager manager;
    private final JobSelectionGui gui;
    private final JobsConfig config;

    public JobCommand(JobManager manager, JobSelectionGui gui, JobsConfig config) {
        this.manager = manager;
        this.gui = gui;
        this.config = config;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            return handleDefault(sender);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "select" -> handleSelect(sender, args);
            case "current" -> handleCurrent(sender);
            case "info"    -> handleInfo(sender, args);
            case "list"    -> handleList(sender);
            case "admin"   -> handleAdmin(sender, args);
            case "help"    -> { sendHelp(sender); yield true; }
            default -> {
                sender.sendMessage(Component.text("Unknown subcommand. Try /job help.", NamedTextColor.RED));
                yield true;
            }
        };
    }

    private boolean handleDefault(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sendHelp(sender);
            return true;
        }
        if (manager.hasJob(player.getUniqueId())) {
            sendCurrent(player);
        } else {
            gui.startSelection(player);
        }
        return true;
    }

    private boolean handleSelect(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players can select a job.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /job select <job>", NamedTextColor.RED));
            return true;
        }
        String jobId = args[1].toLowerCase(Locale.ROOT);
        JobManager.Result result = manager.assignJob(player.getUniqueId(), jobId);
        switch (result) {
            case SUCCESS -> {
                Job job = manager.registry().get(jobId);
                player.sendMessage(Component.text("You are now a ", NamedTextColor.GREEN)
                        .append(job.displayName())
                        .append(Component.text(".", NamedTextColor.GREEN)));
                gui.clearFreeze(player);
                player.closeInventory();
            }
            case UNKNOWN_JOB -> player.sendMessage(Component.text("Unknown job: " + jobId, NamedTextColor.RED));
            case ON_COOLDOWN -> {
                long remaining = manager.cooldownRemainingMillis(player.getUniqueId());
                player.sendMessage(Component.text("You can't switch jobs yet. " + formatDuration(remaining) + " remaining.", NamedTextColor.RED));
            }
            default -> {}
        }
        return true;
    }

    private boolean handleCurrent(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            sender.sendMessage(Component.text("Only players have a current job.", NamedTextColor.RED));
            return true;
        }
        sendCurrent(player);
        return true;
    }

    private void sendCurrent(Player player) {
        Job job = manager.getJob(player.getUniqueId());
        if (job == null) {
            player.sendMessage(Component.text("You have no job. Run /job to pick one.", NamedTextColor.YELLOW));
            return;
        }
        Component line1 = Component.text("You are a ", NamedTextColor.GRAY)
                .append(job.displayName().decoration(TextDecoration.BOLD, true))
                .append(Component.text(".", NamedTextColor.GRAY));
        player.sendMessage(line1);

        long remaining = manager.cooldownRemainingMillis(player.getUniqueId());
        if (remaining > 0L) {
            player.sendMessage(Component.text("Next switch available in " + formatDuration(remaining) + ".", NamedTextColor.GRAY));
        } else {
            player.sendMessage(Component.text("You may switch jobs now.", NamedTextColor.GRAY));
        }
    }

    private boolean handleInfo(CommandSender sender, String[] args) {
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /job info <job>", NamedTextColor.RED));
            return true;
        }
        Job job = manager.registry().get(args[1]);
        if (job == null) {
            sender.sendMessage(Component.text("Unknown job: " + args[1], NamedTextColor.RED));
            return true;
        }
        sender.sendMessage(job.displayName().decoration(TextDecoration.BOLD, true));
        if (!job.tagline().isBlank()) {
            sender.sendMessage(Component.text(job.tagline(), NamedTextColor.GRAY).decoration(TextDecoration.ITALIC, true));
        }
        sender.sendMessage(Component.text("Buffs:", NamedTextColor.GREEN).decoration(TextDecoration.BOLD, true));
        for (String b : job.displayBuffs()) {
            sender.sendMessage(Component.text("  + " + b, NamedTextColor.GREEN));
        }
        sender.sendMessage(Component.text("Debuffs:", NamedTextColor.RED).decoration(TextDecoration.BOLD, true));
        for (String d : job.displayDebuffs()) {
            sender.sendMessage(Component.text("  - " + d, NamedTextColor.RED));
        }
        sender.sendMessage(Component.text("Quota: " + job.quota() + " per 5 in-game days.", NamedTextColor.AQUA));
        return true;
    }

    private boolean handleList(CommandSender sender) {
        sender.sendMessage(Component.text("Available jobs:", NamedTextColor.YELLOW).decoration(TextDecoration.BOLD, true));
        for (Job job : manager.registry().all()) {
            Component line = Component.text("  - ", NamedTextColor.GRAY)
                    .append(job.displayName())
                    .append(Component.text(" — " + job.tagline(), NamedTextColor.GRAY));
            sender.sendMessage(line);
        }
        return true;
    }

    private boolean handleAdmin(CommandSender sender, String[] args) {
        if (!sender.hasPermission(PERM_ADMIN)) {
            sender.sendMessage(Component.text("You lack permission for admin commands.", NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("Usage: /job admin <set|reset> ...", NamedTextColor.RED));
            return true;
        }
        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "set": {
                if (args.length < 4) {
                    sender.sendMessage(Component.text("Usage: /job admin set <player> <job>", NamedTextColor.RED));
                    return true;
                }
                OfflinePlayer target = resolvePlayer(args[2]);
                if (target == null) {
                    sender.sendMessage(Component.text("Unknown player: " + args[2], NamedTextColor.RED));
                    return true;
                }
                String jobId = args[3].toLowerCase(Locale.ROOT);
                JobManager.Result result = manager.adminSet(target.getUniqueId(), jobId);
                if (result == JobManager.Result.UNKNOWN_JOB) {
                    sender.sendMessage(Component.text("Unknown job: " + jobId, NamedTextColor.RED));
                    return true;
                }
                Job job = manager.registry().get(jobId);
                sender.sendMessage(Component.text("Set ", NamedTextColor.GREEN)
                        .append(Component.text(args[2], NamedTextColor.WHITE))
                        .append(Component.text(" to ", NamedTextColor.GREEN))
                        .append(job.displayName())
                        .append(Component.text(".", NamedTextColor.GREEN)));
                if (target.isOnline() && target.getPlayer() != null) {
                    gui.clearFreeze(target.getPlayer());
                    target.getPlayer().closeInventory();
                    target.getPlayer().sendMessage(Component.text("An admin set your job to ", NamedTextColor.GREEN)
                            .append(job.displayName())
                            .append(Component.text(".", NamedTextColor.GREEN)));
                }
                return true;
            }
            case "reset": {
                if (args.length < 3) {
                    sender.sendMessage(Component.text("Usage: /job admin reset <player>", NamedTextColor.RED));
                    return true;
                }
                OfflinePlayer target = resolvePlayer(args[2]);
                if (target == null) {
                    sender.sendMessage(Component.text("Unknown player: " + args[2], NamedTextColor.RED));
                    return true;
                }
                manager.adminResetCooldown(target.getUniqueId());
                sender.sendMessage(Component.text("Reset cooldown for " + args[2] + ".", NamedTextColor.GREEN));
                return true;
            }
            default:
                sender.sendMessage(Component.text("Unknown admin action: " + action, NamedTextColor.RED));
                return true;
        }
    }

    private OfflinePlayer resolvePlayer(String name) {
        // Try online first (exact, case-sensitive fast path).
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) return online;

        // Parse UUID if the caller passed one directly.
        try {
            UUID uuid = UUID.fromString(name);
            return Bukkit.getOfflinePlayer(uuid);
        } catch (IllegalArgumentException ignored) { /* not a UUID, fall through */ }

        // Fall back to offline lookup by name. Blocks briefly if not cached.
        @SuppressWarnings("deprecation")
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        if (offline.hasPlayedBefore() || offline.isOnline()) return offline;
        return null;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(Component.text("JobsMod commands", NamedTextColor.GOLD).decoration(TextDecoration.BOLD, true));
        sender.sendMessage(Component.text("  /job", NamedTextColor.AQUA).append(Component.text(" — open selector or view current job", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("  /job select <job>", NamedTextColor.AQUA).append(Component.text(" — pick a job", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("  /job current", NamedTextColor.AQUA).append(Component.text(" — show your job and cooldown", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("  /job info <job>", NamedTextColor.AQUA).append(Component.text(" — show job details", NamedTextColor.GRAY)));
        sender.sendMessage(Component.text("  /job list", NamedTextColor.AQUA).append(Component.text(" — list all jobs", NamedTextColor.GRAY)));
        if (sender.hasPermission(PERM_ADMIN)) {
            sender.sendMessage(Component.text("  /job admin set <player> <job>", NamedTextColor.LIGHT_PURPLE).append(Component.text(" — force-assign", NamedTextColor.GRAY)));
            sender.sendMessage(Component.text("  /job admin reset <player>", NamedTextColor.LIGHT_PURPLE).append(Component.text(" — reset cooldown", NamedTextColor.GRAY)));
        }
    }

    private String formatDuration(long millis) {
        long totalMinutes = millis / 60_000L;
        long hours = totalMinutes / 60L;
        long minutes = totalMinutes % 60L;
        if (hours > 0) return hours + "h " + minutes + "m";
        if (minutes > 0) return minutes + "m";
        return (millis / 1000L) + "s";
    }

    // -------- Tab completion --------

    @Override
    public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command cmd, @NotNull String alias, @NotNull String[] args) {
        if (args.length == 1) {
            List<String> base = new ArrayList<>(List.of("select", "current", "info", "list", "help"));
            if (sender.hasPermission(PERM_ADMIN)) base.add("admin");
            return filter(base, args[0]);
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "select":
            case "info":
                if (args.length == 2) return filter(jobIds(), args[1]);
                break;
            case "admin":
                if (!sender.hasPermission(PERM_ADMIN)) return Collections.emptyList();
                if (args.length == 2) return filter(List.of("set", "reset"), args[1]);
                if (args.length == 3) return filter(onlinePlayerNames(), args[2]);
                if (args.length == 4 && args[1].equalsIgnoreCase("set")) return filter(jobIds(), args[3]);
                break;
        }
        return Collections.emptyList();
    }

    private List<String> jobIds() {
        return manager.registry().all().stream().map(Job::id).collect(Collectors.toList());
    }

    private List<String> onlinePlayerNames() {
        return Bukkit.getOnlinePlayers().stream().map(Player::getName).collect(Collectors.toList());
    }

    private List<String> filter(List<String> source, String prefix) {
        String p = prefix == null ? "" : prefix.toLowerCase(Locale.ROOT);
        return source.stream().filter(s -> s.toLowerCase(Locale.ROOT).startsWith(p)).collect(Collectors.toList());
    }
}
