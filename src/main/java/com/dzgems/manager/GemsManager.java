package com.dzgems.manager;

import com.dzgems.api.event.GemsBalanceChangeEvent;
import com.dzgems.api.event.GemsPreTransactionEvent;
import com.dzgems.config.ConfigManager;
import com.dzgems.database.DatabaseManager;
import com.dzgems.model.PlayerData;
import com.dzgems.model.Transaction;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;

/**
 * Core business-logic manager for all gem operations.
 * <p>
 * Every mutating method returns a {@link CompletableFuture} so that database
 * I/O never blocks the main server thread. The cache is updated optimistically
 * for online players; offline players are updated directly in the database.
 * </p>
 */
public class GemsManager {

    private final JavaPlugin plugin;
    private final DatabaseManager database;
    private final PlayerDataCache cache;
    private final ConfigManager config;
    private final List<PlayerData> topPlayersCache = new CopyOnWriteArrayList<>();
    private volatile long lastTopCacheTime = 0L;

    /**
     * Constructs a new GemsManager.
     *
     * @param plugin   the owning plugin instance
     * @param database the database manager for persistence
     * @param cache    the in-memory player data cache
     * @param config   the configuration manager
     */
    public GemsManager(JavaPlugin plugin, DatabaseManager database, PlayerDataCache cache, ConfigManager config) {
        this.plugin = plugin;
        this.database = database;
        this.cache = cache;
        this.config = config;

        // Schedule periodic leaderboard cache refresh every 30 seconds
        Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, this::refreshTopPlayersCache, 20L, 600L);
    }

    // -------------------------------------------------------------------------
    // Mutating operations
    // -------------------------------------------------------------------------

    /**
     * Adds gems to a player's balance.
     *
     * @param uuid     the player's UUID
     * @param username the player's display name (for logging)
     * @param amount   the positive amount to add
     * @param reason   the reason for the transaction (may be {@code null})
     * @param executor who executed this action (e.g. "CONSOLE" or a player name)
     * @return a future that resolves to the new balance on success
     */
    public CompletableFuture<Long> addGems(UUID uuid, String username, long amount, String reason, String executor) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                PlayerData data = cache.get(uuid);
                long currentBalance = 0L;
                if (data != null) {
                    currentBalance = data.getGems();
                } else {
                    PlayerData dbData = database.getPlayerData(uuid).join();
                    if (dbData != null) {
                        currentBalance = dbData.getGems();
                    }
                }

                // Fire pre-transaction event (can be cancelled by other plugins)
                GemsPreTransactionEvent preEvent = new GemsPreTransactionEvent(
                        uuid, username, currentBalance, amount, Transaction.TransactionType.ADD, reason, executor
                );
                Bukkit.getPluginManager().callEvent(preEvent);
                if (preEvent.isCancelled()) {
                    return null;
                }

                long oldBalance = currentBalance;
                long newBalance;

                if (data != null) {
                    // Player is online – update cache and persist
                    data.addGems(amount);
                    newBalance = data.getGems();
                    database.updateGems(uuid, data.getGems(), data.getTotalAdded()).join();
                } else {
                    // Player is offline – load from DB, mutate, save
                    data = database.getPlayerData(uuid).join();
                    if (data == null) {
                        data = createNewPlayerData(uuid, username);
                        data.addGems(amount);
                        newBalance = data.getGems();
                        database.createOrUpdatePlayer(data).join();
                    } else {
                        data.addGems(amount);
                        newBalance = data.getGems();
                        database.updateGems(uuid, data.getGems(), data.getTotalAdded()).join();
                    }
                }

                logTransaction(uuid, username, amount, Transaction.TransactionType.ADD, reason, executor);

                // Fire balance change event
                GemsBalanceChangeEvent changeEvent = new GemsBalanceChangeEvent(
                        uuid, username, oldBalance, newBalance, amount, Transaction.TransactionType.ADD, reason, executor
                );
                Bukkit.getPluginManager().callEvent(changeEvent);

                return newBalance;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to add gems to " + username, e);
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Removes gems from a player's balance.
     *
     * @param uuid     the player's UUID
     * @param username the player's display name
     * @param amount   the positive amount to remove
     * @param reason   the reason for the transaction (may be {@code null})
     * @param executor who executed this action
     * @return a future that resolves to the new balance on success,
     *         or {@code null} if the player has insufficient balance and negative
     *         balances are not allowed
     */
    public CompletableFuture<Long> removeGems(UUID uuid, String username, long amount, String reason, String executor) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                PlayerData data = cache.get(uuid);
                long currentBalance = 0L;
                if (data != null) {
                    currentBalance = data.getGems();
                } else {
                    PlayerData dbData = database.getPlayerData(uuid).join();
                    if (dbData != null) {
                        currentBalance = dbData.getGems();
                    } else {
                        return null;
                    }
                }

                boolean allowNegative = config.isAllowNegativeBalance();
                if (!allowNegative && currentBalance < amount) {
                    return null;
                }

                // Fire pre-transaction event
                GemsPreTransactionEvent preEvent = new GemsPreTransactionEvent(
                        uuid, username, currentBalance, amount, Transaction.TransactionType.REMOVE, reason, executor
                );
                Bukkit.getPluginManager().callEvent(preEvent);
                if (preEvent.isCancelled()) {
                    return null;
                }

                long oldBalance = currentBalance;
                long newBalance;

                if (data != null) {
                    // Player is online
                    boolean success = data.removeGems(amount, allowNegative);
                    if (!success) {
                        return null;
                    }
                    newBalance = data.getGems();
                    database.updateGems(uuid, data.getGems(), data.getTotalAdded()).join();
                } else {
                    // Player is offline
                    data = database.getPlayerData(uuid).join();
                    if (data == null) {
                        return null;
                    }
                    boolean success = data.removeGems(amount, allowNegative);
                    if (!success) {
                        return null;
                    }
                    newBalance = data.getGems();
                    database.updateGems(uuid, data.getGems(), data.getTotalAdded()).join();
                }

                logTransaction(uuid, username, amount, Transaction.TransactionType.REMOVE, reason, executor);

                // Fire balance change event
                GemsBalanceChangeEvent changeEvent = new GemsBalanceChangeEvent(
                        uuid, username, oldBalance, newBalance, amount, Transaction.TransactionType.REMOVE, reason, executor
                );
                Bukkit.getPluginManager().callEvent(changeEvent);

                return newBalance;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to remove gems from " + username, e);
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Sets a player's gem balance to an exact value.
     *
     * @param uuid     the player's UUID
     * @param username the player's display name
     * @param amount   the new balance
     * @param reason   the reason for the change (may be {@code null})
     * @param executor who executed this action
     * @return a future that resolves to the new balance on success
     */
    public CompletableFuture<Long> setGems(UUID uuid, String username, long amount, String reason, String executor) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                PlayerData data = cache.get(uuid);
                long currentBalance = 0L;
                if (data != null) {
                    currentBalance = data.getGems();
                } else {
                    PlayerData dbData = database.getPlayerData(uuid).join();
                    if (dbData != null) {
                        currentBalance = dbData.getGems();
                    }
                }

                // Fire pre-transaction event
                GemsPreTransactionEvent preEvent = new GemsPreTransactionEvent(
                        uuid, username, currentBalance, amount, Transaction.TransactionType.SET, reason, executor
                );
                Bukkit.getPluginManager().callEvent(preEvent);
                if (preEvent.isCancelled()) {
                    return null;
                }

                long oldBalance = currentBalance;
                long newBalance = amount;

                if (data != null) {
                    data.setGems(amount);
                    database.updateGems(uuid, data.getGems(), data.getTotalAdded()).join();
                } else {
                    data = database.getPlayerData(uuid).join();
                    if (data == null) {
                        data = createNewPlayerData(uuid, username);
                        data.setGems(amount);
                        database.createOrUpdatePlayer(data).join();
                    } else {
                        data.setGems(amount);
                        database.updateGems(uuid, data.getGems(), data.getTotalAdded()).join();
                    }
                }

                long changeAmount = Math.abs(newBalance - oldBalance);
                logTransaction(uuid, username, amount, Transaction.TransactionType.SET, reason, executor);

                // Fire balance change event
                GemsBalanceChangeEvent changeEvent = new GemsBalanceChangeEvent(
                        uuid, username, oldBalance, newBalance, changeAmount, Transaction.TransactionType.SET, reason, executor
                );
                Bukkit.getPluginManager().callEvent(changeEvent);

                return newBalance;
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to set gems for " + username, e);
                throw new RuntimeException(e);
            }
        });
    }

    /**
     * Updates previous_gems balance for offline detection.
     *
     * @param uuid         the player's UUID
     * @param previousGems the balance to set as previous
     * @return a future completing when updated
     */
    public CompletableFuture<Void> updatePreviousGems(UUID uuid, long previousGems) {
        PlayerData cached = cache.get(uuid);
        if (cached != null) {
            cached.setPreviousGems(previousGems);
        }
        return database.updatePreviousGems(uuid, previousGems);
    }

    /**
     * Gets the cached top 10 players for fast leaderboard / PAPI lookup.
     *
     * @return unmodifiable list of top players
     */
    public List<PlayerData> getCachedTopPlayers() {
        if (System.currentTimeMillis() - lastTopCacheTime > 30000L || topPlayersCache.isEmpty()) {
            refreshTopPlayersCache();
        }
        return Collections.unmodifiableList(topPlayersCache);
    }

    /**
     * Refreshes the top 10 players cache from the database asynchronously.
     */
    public void refreshTopPlayersCache() {
        database.getTopPlayers(1, 10).thenAccept(list -> {
            if (list != null) {
                topPlayersCache.clear();
                topPlayersCache.addAll(list);
                lastTopCacheTime = System.currentTimeMillis();
            }
        });
    }

    /**
     * Resets a player's gem balance to zero.
     *
     * @param uuid     the player's UUID
     * @param username the player's display name
     * @param executor who executed this action
     * @return a future that resolves to {@code true} on success
     */
    public CompletableFuture<Boolean> resetGems(UUID uuid, String username, String executor) {
        return setGems(uuid, username, 0, "Balance reset", executor)
                .thenApply(newBalance -> newBalance != null);
    }

    /**
     * Retrieves the total count of registered players in the database.
     *
     * @return a future containing the total count of players
     */
    public CompletableFuture<Integer> getPlayerCount() {
        return database.getPlayerCount();
    }

    /**
     * Retrieves the rank of a player in the leaderboard (1-indexed).
     *
     * @param uuid the player's unique identifier
     * @return a future containing the rank, or -1 if not found
     */
    public CompletableFuture<Integer> getPlayerRank(UUID uuid) {
        return database.getPlayerRank(uuid);
    }

    // -------------------------------------------------------------------------
    // Read operations
    // -------------------------------------------------------------------------

    /**
     * Returns the current gem balance for a player.
     * Checks the in-memory cache first, then falls back to the database.
     *
     * @param uuid the player's UUID
     * @return a future containing the balance, or {@code 0} if the player
     *         has never been seen
     */
    public CompletableFuture<Long> getBalance(UUID uuid) {
        PlayerData cached = cache.get(uuid);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached.getGems());
        }
        return database.getPlayerData(uuid).thenApply(data -> data != null ? data.getGems() : 0L);
    }

    /**
     * Retrieves the full {@link PlayerData} for a player.
     * Checks the in-memory cache first, then falls back to the database.
     *
     * @param uuid the player's UUID
     * @return a future containing the player data, or {@code null}
     */
    public CompletableFuture<PlayerData> getPlayerData(UUID uuid) {
        PlayerData cached = cache.get(uuid);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return database.getPlayerData(uuid);
    }

    /**
     * Retrieves the full {@link PlayerData} for a player by name.
     * Checks the in-memory cache first (case-insensitive), then falls back
     * to the database.
     *
     * @param name the player's username
     * @return a future containing the player data, or {@code null}
     */
    public CompletableFuture<PlayerData> getPlayerDataByName(String name) {
        // Check cache first (iterate – small set, online players only)
        for (PlayerData data : cache.getAll()) {
            if (data.getUsername() != null && data.getUsername().equalsIgnoreCase(name)) {
                return CompletableFuture.completedFuture(data);
            }
        }
        return database.getPlayerDataByName(name);
    }

    /**
     * Retrieves the top players ordered by gem balance (paginated).
     *
     * @param page     the 1-based page number
     * @param pageSize the number of entries per page
     * @return a future containing the list of top players
     */
    public CompletableFuture<List<PlayerData>> getTopPlayers(int page, int pageSize) {
        return database.getTopPlayers(page, pageSize);
    }

    /**
     * Retrieves the transaction history for a player (paginated).
     *
     * @param uuid     the player's UUID
     * @param page     the 1-based page number
     * @param pageSize the number of entries per page
     * @return a future containing the list of transactions
     */
    public CompletableFuture<List<Transaction>> getTransactionHistory(UUID uuid, int page, int pageSize) {
        return database.getTransactionHistory(uuid, page, pageSize);
    }

    // -------------------------------------------------------------------------
    // Cache lifecycle
    // -------------------------------------------------------------------------

    /**
     * Asynchronously loads a player's data from the database into the cache.
     * If the player does not exist in the database, a new record is created.
     *
     * @param uuid     the player's UUID
     * @param username the player's current username
     */
    public void loadPlayerData(UUID uuid, String username) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                PlayerData data = database.getPlayerData(uuid).join();

                if (data == null) {
                    // First-time player – create a new record
                    data = createNewPlayerData(uuid, username);
                    database.createOrUpdatePlayer(data).join();
                } else {
                    // Existing player – update username if changed
                    data.setUsername(username);
                }

                cache.put(uuid, data);
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to load player data for " + username + " (" + uuid + ")", e);
            }
        });
    }

    /**
     * Saves the cached player data to the database and removes it from the cache.
     * Called on player quit.
     *
     * @param uuid the player's UUID
     */
    public void saveAndRemovePlayer(UUID uuid) {
        PlayerData data = cache.get(uuid);
        if (data == null) {
            return;
        }

        // Remove from cache immediately to prevent stale reads
        cache.remove(uuid);

        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            try {
                database.savePlayerData(data).join();
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE, "Failed to save player data for " + data.getUsername() + " (" + uuid + ")", e);
            }
        });
    }

    /**
     * Synchronously saves all cached player data to the database.
     * <p>
     * This method blocks the calling thread and is intended to be called
     * only during {@code onDisable()} to guarantee data integrity on
     * server shutdown.
     * </p>
     */
    public void saveAllPlayers() {
        for (PlayerData data : cache.getAll()) {
            try {
                database.savePlayerData(data).join();
            } catch (Exception e) {
                plugin.getLogger().log(Level.SEVERE,
                        "Failed to save player data on shutdown for " + data.getUsername() + " (" + data.getUuid() + ")", e);
            }
        }
        cache.clear();
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Creates a fresh {@link PlayerData} instance with sensible defaults.
     */
    private PlayerData createNewPlayerData(UUID uuid, String username) {
        return new PlayerData(uuid, username);
    }

    /**
     * Logs a transaction to the database if transaction logging is enabled
     * in the configuration.
     */
    private void logTransaction(UUID uuid, String username, long amount,
                                Transaction.TransactionType type, String reason, String executor) {
        if (!config.isLogTransactions()) {
            return;
        }

        Transaction transaction = new Transaction(
                uuid.toString(),
                username,
                amount,
                type,
                reason != null ? reason : "",
                executor != null ? executor : "UNKNOWN",
                System.currentTimeMillis()
        );

        database.logTransaction(transaction).exceptionally(ex -> {
            plugin.getLogger().log(Level.WARNING, "Failed to log transaction for " + username, ex);
            return null;
        });
    }
}
