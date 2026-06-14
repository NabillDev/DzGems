package com.dzgems.listener;

import com.dzgems.manager.GemsManager;
import com.dzgems.manager.PlayerDataCache;
import com.dzgems.model.PlayerData;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.UUID;

/**
 * Listens for player quit events to persist gem data and prepare
 * for offline-change detection on the next login.
 */
public class PlayerQuitListener implements Listener {

    private final GemsManager gemsManager;
    private final PlayerDataCache cache;

    /**
     * Constructs a new PlayerQuitListener.
     *
     * @param gemsManager the gems business-logic manager
     * @param cache       the in-memory player data cache
     */
    public PlayerQuitListener(GemsManager gemsManager, PlayerDataCache cache) {
        this.gemsManager = gemsManager;
        this.cache = cache;
    }

    /**
     * Handles the player quit event.
     * <p>
     * Snapshots the player's current gem balance into {@code previousGems}
     * so that the next join can detect any gems added while the player was
     * offline. Updates {@code lastSeen} and flushes the data to the database.
     * </p>
     *
     * @param event the quit event
     */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        PlayerData data = cache.get(uuid);

        if (data == null) {
            return;
        }

        // Snapshot current balance so we can detect offline additions on next join
        data.setPreviousGems(data.getGems());

        // Update last-seen timestamp
        data.setLastSeen(System.currentTimeMillis());

        // Persist to database and remove from cache
        gemsManager.saveAndRemovePlayer(uuid);
    }
}
