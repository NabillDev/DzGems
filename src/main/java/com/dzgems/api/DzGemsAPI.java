package com.dzgems.api;

import com.dzgems.DzGemsPlugin;
import com.dzgems.manager.GemsManager;
import com.dzgems.util.NumberFormatter;
import org.bukkit.entity.Player;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Public Developer API for DzGems.
 * Provides static utility methods for third-party plugins to interact with
 * the DzGems economy system.
 */
public final class DzGemsAPI {

    private DzGemsAPI() {
        throw new UnsupportedOperationException("Utility API class cannot be instantiated");
    }

    /**
     * Gets the main plugin instance.
     *
     * @return the {@link DzGemsPlugin} instance
     */
    public static DzGemsPlugin getPlugin() {
        return DzGemsPlugin.getInstance();
    }

    /**
     * Gets the core gems manager.
     *
     * @return the {@link GemsManager} instance
     */
    public static GemsManager getGemsManager() {
        DzGemsPlugin plugin = getPlugin();
        return plugin != null ? plugin.getGemsManager() : null;
    }

    /**
     * Retrieves a player's gem balance asynchronously.
     *
     * @param uuid the player's unique identifier
     * @return a future containing the player's balance
     */
    public static CompletableFuture<Long> getBalance(UUID uuid) {
        GemsManager manager = getGemsManager();
        if (manager == null) {
            return CompletableFuture.completedFuture(0L);
        }
        return manager.getBalance(uuid);
    }

    /**
     * Retrieves an online player's gem balance asynchronously.
     *
     * @param player the online player
     * @return a future containing the player's balance
     */
    public static CompletableFuture<Long> getBalance(Player player) {
        if (player == null) {
            return CompletableFuture.completedFuture(0L);
        }
        return getBalance(player.getUniqueId());
    }

    /**
     * Checks if a player has at least the specified amount of gems.
     *
     * @param uuid   the player's unique identifier
     * @param amount the required gem amount
     * @return a future containing {@code true} if the player has enough gems
     */
    public static CompletableFuture<Boolean> hasEnough(UUID uuid, long amount) {
        return getBalance(uuid).thenApply(balance -> balance >= amount);
    }

    /**
     * Adds gems to a player's balance asynchronously.
     *
     * @param uuid     the player's unique identifier
     * @param username the player's username (for logging)
     * @param amount   the amount of gems to add
     * @param reason   the reason for adding gems
     * @param executor who initiated this transaction
     * @return a future containing the updated balance
     */
    public static CompletableFuture<Long> addGems(UUID uuid, String username, long amount, String reason, String executor) {
        GemsManager manager = getGemsManager();
        if (manager == null) {
            return CompletableFuture.completedFuture(null);
        }
        return manager.addGems(uuid, username, amount, reason, executor);
    }

    /**
     * Removes gems from a player's balance asynchronously.
     *
     * @param uuid     the player's unique identifier
     * @param username the player's username (for logging)
     * @param amount   the amount of gems to remove
     * @param reason   the reason for removing gems
     * @param executor who initiated this transaction
     * @return a future containing the updated balance, or null if insufficient
     */
    public static CompletableFuture<Long> removeGems(UUID uuid, String username, long amount, String reason, String executor) {
        GemsManager manager = getGemsManager();
        if (manager == null) {
            return CompletableFuture.completedFuture(null);
        }
        return manager.removeGems(uuid, username, amount, reason, executor);
    }

    /**
     * Sets a player's gem balance to a specific amount asynchronously.
     *
     * @param uuid     the player's unique identifier
     * @param username the player's username (for logging)
     * @param amount   the new gem balance
     * @param reason   the reason for setting gems
     * @param executor who initiated this transaction
     * @return a future containing the updated balance
     */
    public static CompletableFuture<Long> setGems(UUID uuid, String username, long amount, String reason, String executor) {
        GemsManager manager = getGemsManager();
        if (manager == null) {
            return CompletableFuture.completedFuture(null);
        }
        return manager.setGems(uuid, username, amount, reason, executor);
    }

    /**
     * Gets the configured currency display name (e.g. "Gems").
     *
     * @return the currency name
     */
    public static String getCurrencyName() {
        DzGemsPlugin plugin = getPlugin();
        return plugin != null ? plugin.getConfigManager().getCurrencyName() : "Gems";
    }

    /**
     * Gets the configured currency symbol (e.g. "💎").
     *
     * @return the currency symbol
     */
    public static String getCurrencySymbol() {
        DzGemsPlugin plugin = getPlugin();
        return plugin != null ? plugin.getConfigManager().getCurrencySymbol() : "♦";
    }

    /**
     * Formats a raw number of gems with thousands separators.
     *
     * @param amount the number of gems
     * @return the formatted number string (e.g. "1,000,000")
     */
    public static String format(long amount) {
        return NumberFormatter.format(amount);
    }
}
