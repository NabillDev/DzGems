package com.dzgems.expansion;

import com.dzgems.DzGemsPlugin;
import com.dzgems.model.PlayerData;
import com.dzgems.util.NumberFormatter;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PlaceholderAPI Expansion for DzGems.
 * Exposes player gem balances, total lifetime gems, rankings, and currency settings.
 */
public class DzGemsExpansion extends PlaceholderExpansion {

    private final DzGemsPlugin plugin;

    // Cache to store player rank positions (UUID -> RankCacheEntry)
    private static class RankCacheEntry {
        final int rank;
        final long timestamp;

        RankCacheEntry(int rank, long timestamp) {
            this.rank = rank;
            this.timestamp = timestamp;
        }
    }

    private final Map<UUID, RankCacheEntry> rankCache = new ConcurrentHashMap<>();

    /**
     * Constructs a new DzGems expansion.
     *
     * @param plugin the DzGems plugin instance
     */
    public DzGemsExpansion(DzGemsPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public String getIdentifier() {
        return "dzgems";
    }

    @Override
    public String getAuthor() {
        return "DzGems";
    }

    @Override
    public String getVersion() {
        return plugin.getDescription().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public boolean canRegister() {
        return true;
    }

    @Override
    public String onPlaceholderRequest(Player player, String identifier) {
        return onRequest(player, identifier);
    }

    @Override
    public String onRequest(OfflinePlayer player, String identifier) {
        if (player == null) {
            return "";
        }

        UUID uuid = player.getUniqueId();
        PlayerData data = plugin.getPlayerDataCache().get(uuid);

        switch (identifier.toLowerCase()) {
            case "balance":
                if (data != null) {
                    return NumberFormatter.format(data.getGems());
                }
                return "0";

            case "balance_raw":
                if (data != null) {
                    return String.valueOf(data.getGems());
                }
                return "0";

            case "total_received":
                if (data != null) {
                    return NumberFormatter.format(data.getTotalAdded());
                }
                return "0";

            case "rank":
                return getPlayerRank(uuid);

            case "currency":
                return plugin.getConfigManager().getCurrencyName();

            case "currency_symbol":
                return plugin.getConfigManager().getCurrencySymbol();

            case "formatted": {
                String symbol = plugin.getConfigManager().getCurrencySymbol();
                String balanceStr = (data != null) 
                        ? NumberFormatter.format(data.getGems()) 
                        : "0";
                String currency = plugin.getConfigManager().getCurrencyName();
                return symbol + " " + balanceStr + " " + currency;
            }

            default:
                return "";
        }
    }

    /**
     * Retrieves the leaderboard rank of a player.
     * Uses a thread-safe cache to avoid database spamming. Rank is refreshed every 60 seconds.
     *
     * @param uuid the player's unique ID
     * @return the rank position as a String, or "N/A" if it cannot be determined
     */
    private String getPlayerRank(UUID uuid) {
        long now = System.currentTimeMillis();
        RankCacheEntry entry = rankCache.get(uuid);

        if (entry != null && (now - entry.timestamp) < 60000L) {
            return entry.rank == -1 ? "N/A" : String.valueOf(entry.rank);
        }

        // Query database asynchronously and update the cache
        plugin.getGemsManager().getPlayerRank(uuid).thenAccept(rank -> {
            rankCache.put(uuid, new RankCacheEntry(rank, System.currentTimeMillis()));
        });

        // Fallback to stale cached rank or N/A
        return (entry != null && entry.rank != -1) ? String.valueOf(entry.rank) : "N/A";
    }
}
