package com.dzgems.expansion;

import com.dzgems.DzGemsPlugin;
import com.dzgems.model.PlayerData;
import com.dzgems.util.NumberFormatter;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * PlaceholderAPI Expansion for DzGems.
 * Exposes player gem balances, total lifetime gems, rankings, top leaderboards, and currency settings.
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
        if (identifier == null) {
            return "";
        }

        String lower = identifier.toLowerCase();

        // Server-wide & Top Leaderboard Placeholders
        if (lower.startsWith("top_name_")) {
            int rank = parseRank(lower.substring("top_name_".length()));
            return getTopPlayerName(rank);
        }

        if (lower.startsWith("top_balance_raw_")) {
            int rank = parseRank(lower.substring("top_balance_raw_".length()));
            return getTopPlayerBalanceRaw(rank);
        }

        if (lower.startsWith("top_balance_")) {
            int rank = parseRank(lower.substring("top_balance_".length()));
            return getTopPlayerBalanceFormatted(rank);
        }

        if (lower.equals("currency")) {
            return plugin.getConfigManager().getCurrencyName();
        }

        if (lower.equals("currency_symbol")) {
            return plugin.getConfigManager().getCurrencySymbol();
        }

        // Player-specific placeholders
        if (player == null) {
            return "";
        }

        UUID uuid = player.getUniqueId();
        PlayerData data = plugin.getPlayerDataCache().get(uuid);

        switch (lower) {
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

    private int parseRank(String str) {
        try {
            return Integer.parseInt(str);
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private String getTopPlayerName(int rank) {
        if (rank < 1 || rank > 10) {
            return "---";
        }
        List<PlayerData> top = plugin.getGemsManager().getCachedTopPlayers();
        int index = rank - 1;
        if (index < top.size()) {
            PlayerData data = top.get(index);
            return data.getUsername() != null ? data.getUsername() : "---";
        }
        return "---";
    }

    private String getTopPlayerBalanceFormatted(int rank) {
        if (rank < 1 || rank > 10) {
            return "0";
        }
        List<PlayerData> top = plugin.getGemsManager().getCachedTopPlayers();
        int index = rank - 1;
        if (index < top.size()) {
            return NumberFormatter.format(top.get(index).getGems());
        }
        return "0";
    }

    private String getTopPlayerBalanceRaw(int rank) {
        if (rank < 1 || rank > 10) {
            return "0";
        }
        List<PlayerData> top = plugin.getGemsManager().getCachedTopPlayers();
        int index = rank - 1;
        if (index < top.size()) {
            return String.valueOf(top.get(index).getGems());
        }
        return "0";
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
