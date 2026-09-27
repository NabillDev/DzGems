package com.dzgems.gui;

import com.dzgems.DzGemsPlugin;
import com.dzgems.util.ColorUtils;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.ItemStack;

/**
 * Event listener that manages user interaction in the Leaderboard GUI.
 * Cancels item taking, moving, or dragging, and handles close & refresh actions.
 * Modern Native implementation for Minecraft 1.21+.
 */
public class LeaderboardGUIListener implements Listener {

    private final DzGemsPlugin plugin;

    public LeaderboardGUIListener(DzGemsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory() == null || !(event.getInventory().getHolder() instanceof LeaderboardHolder)) {
            return;
        }

        // Always cancel to prevent picking up or shift-clicking items
        event.setCancelled(true);

        if (!(event.getWhoClicked() instanceof Player)) {
            return;
        }

        Player player = (Player) event.getWhoClicked();
        int rawSlot = event.getRawSlot();

        // If clicked outside GUI or inside player's bottom inventory
        if (rawSlot < 0 || rawSlot >= LeaderboardGUI.INVENTORY_SIZE) {
            return;
        }

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getType() == Material.AIR) {
            return;
        }

        if (rawSlot == LeaderboardGUI.SLOT_CLOSE) {
            playSound(player, Sound.UI_BUTTON_CLICK);
            player.closeInventory();
        } else if (rawSlot == LeaderboardGUI.SLOT_REFRESH) {
            playSound(player, Sound.ENTITY_EXPERIENCE_ORB_PICKUP);
            player.sendMessage(ColorUtils.colorize("&a[DzGems] &7Refreshing leaderboard data..."));
            LeaderboardGUI.open(player, plugin, true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory() != null && event.getInventory().getHolder() instanceof LeaderboardHolder) {
            event.setCancelled(true);
        }
    }

    private void playSound(Player player, Sound sound) {
        try {
            player.playSound(player.getLocation(), sound, 1.0f, 1.2f);
        } catch (Exception ignored) {
        }
    }
}
