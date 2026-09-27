package com.dzgems.listener;

import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.manager.GemsManager;
import com.dzgems.manager.PlayerDataCache;
import com.dzgems.model.PlayerData;
import com.dzgems.util.ColorUtils;
import com.dzgems.util.NumberFormatter;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Listens for player join events to load gem data from the database
 * and notify players of gems received while they were offline.
 */
public class PlayerJoinListener implements Listener {

    private final JavaPlugin plugin;
    private final GemsManager gemsManager;
    private final PlayerDataCache cache;
    private final ConfigManager config;
    private final MessageManager messages;

    /**
     * Constructs a new PlayerJoinListener.
     *
     * @param plugin      the owning plugin instance
     * @param gemsManager the gems business-logic manager
     * @param cache       the in-memory player data cache
     * @param config      the configuration manager
     * @param messages    the message manager for localised messages
     */
    public PlayerJoinListener(JavaPlugin plugin, GemsManager gemsManager,
                              PlayerDataCache cache, ConfigManager config,
                              MessageManager messages) {
        this.plugin = plugin;
        this.gemsManager = gemsManager;
        this.cache = cache;
        this.config = config;
        this.messages = messages;
    }

    /**
     * Handles the player join event.
     * <p>
     * Loads the player's gem data asynchronously. Once loaded, checks
     * whether the player received any gems while offline and sends a
     * notification if configured to do so.
     * </p>
     *
     * @param event the join event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        String username = player.getName();

        // Kick off async loading – this populates the cache
        gemsManager.loadPlayerData(uuid, username);

        // Schedule a delayed task to handle post-load logic.
        // We delay by 20 ticks (1 second) to give the async load time to
        // complete before we attempt to read from the cache.
        Bukkit.getScheduler().runTaskLaterAsynchronously(plugin, () -> {
            try {
                // Wait a moment for the cache to be populated by loadPlayerData
                PlayerData data = cache.get(uuid);

                if (data == null) {
                    // Data hasn't loaded yet – try fetching from DB directly
                    data = gemsManager.getPlayerData(uuid).join();
                    if (data == null) {
                        return;
                    }
                }

                // Update metadata
                data.setLastSeen(System.currentTimeMillis());
                data.setUsername(username);

                // Check for offline gem changes
                long currentGems = data.getGems();
                long previousGems = data.getPreviousGems();

                if (config.isNotifyOfflineGems()) {
                    if (currentGems > previousGems && previousGems >= 0) {
                        long difference = currentGems - previousGems;

                        // Send notification on the main thread
                        final long diff = difference;
                        final long current = currentGems;
                        Bukkit.getScheduler().runTask(plugin, () -> {
                            Player onlinePlayer = Bukkit.getPlayer(uuid);
                            if (onlinePlayer != null && onlinePlayer.isOnline()) {
                                Map<String, String> placeholders = new HashMap<>();
                                placeholders.put("amount", NumberFormatter.format(diff));
                                placeholders.put("balance", NumberFormatter.format(current));
                                placeholders.put("currency", config.getCurrencyName());
                                placeholders.put("symbol", config.getCurrencySymbol());

                                String message = messages.getMessage("offline-gems-received", placeholders);
                                onlinePlayer.sendMessage(ColorUtils.colorize(message));
                            }
                        });
                    }
                }

                if (previousGems != currentGems) {
                    data.setPreviousGems(currentGems);
                    gemsManager.updatePreviousGems(uuid, currentGems);
                }
            } catch (Exception e) {
                plugin.getLogger().log(Level.WARNING,
                        "Error processing join data for " + username, e);
            }
        }, 20L); // 1-second delay
    }
}
