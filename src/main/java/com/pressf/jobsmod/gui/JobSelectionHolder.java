package com.pressf.jobsmod.gui;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Marker {@link InventoryHolder} that tags the job-selection chest GUI.
 *
 * <p>Listeners use {@code inventory.getHolder() instanceof JobSelectionHolder}
 * to reliably identify clicks/closes on our GUI rather than matching chest
 * titles (which can collide with other plugins).</p>
 */
public final class JobSelectionHolder implements InventoryHolder {

    private final Inventory inventory;

    public JobSelectionHolder(int size, Component title) {
        this.inventory = Bukkit.createInventory(this, size, title);
    }

    @NotNull
    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
