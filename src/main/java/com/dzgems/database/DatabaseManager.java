package com.dzgems.database;

import com.dzgems.model.PlayerData;
import com.dzgems.model.Transaction;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * Abstract database manager that defines the contract for all database implementations.
 * <p>
 * All data-access methods return {@link CompletableFuture} to ensure database
 * operations never block the main server thread.
 * </p>
 *
 * @author DzGems
 */
public abstract class DatabaseManager {

    /** Table name prefix, pulled from configuration. */
    protected final String tablePrefix;

    /**
     * Constructs a new DatabaseManager with the given table prefix.
     *
     * @param tablePrefix the prefix to prepend to all table names (e.g. "dzgems_")
     */
    protected DatabaseManager(String tablePrefix) {
        this.tablePrefix = tablePrefix;
    }

    // =========================================================================
    // Lifecycle
    // =========================================================================

    /**
     * Initializes the database connection and creates the required tables
     * if they do not already exist.
     *
     * @throws Exception if table creation or connection setup fails
     */
    public abstract void initialize() throws Exception;

    /**
     * Closes the database connection pool and releases all resources.
     */
    public abstract void close();

    // =========================================================================
    // Player Data Operations
    // =========================================================================

    /**
     * Retrieves player data by UUID.
     *
     * @param uuid the player's unique identifier
     * @return a future containing the player data, or {@code null} if not found
     */
    public abstract CompletableFuture<PlayerData> getPlayerData(UUID uuid);

    /**
     * Retrieves player data by username (case-insensitive).
     *
     * @param name the player's username
     * @return a future containing the player data, or {@code null} if not found
     */
    public abstract CompletableFuture<PlayerData> getPlayerDataByName(String name);

    /**
     * Saves (inserts or fully replaces) player data.
     *
     * @param data the player data to persist
     * @return a future that completes when the save is done
     */
    public abstract CompletableFuture<Void> savePlayerData(PlayerData data);

    /**
     * Updates only the gems balance and total-added counter for a player.
     *
     * @param uuid       the player's UUID
     * @param gems       the new gems balance
     * @param totalAdded the new cumulative total of gems added
     * @return a future that completes when the update is done
     */
    public abstract CompletableFuture<Void> updateGems(UUID uuid, long gems, long totalAdded);

    /**
     * Updates the previous_gems balance for a player (used for offline detection).
     *
     * @param uuid         the player's UUID
     * @param previousGems the previous gems balance
     * @return a future that completes when the update is done
     */
    public abstract CompletableFuture<Void> updatePreviousGems(UUID uuid, long previousGems);

    /**
     * Creates a new player record or updates an existing one (upsert).
     *
     * @param data the player data to upsert
     * @return a future that completes when the operation is done
     */
    public abstract CompletableFuture<Void> createOrUpdatePlayer(PlayerData data);

    /**
     * Checks whether a player record exists for the given UUID.
     *
     * @param uuid the player's UUID
     * @return a future containing {@code true} if the player exists
     */
    public abstract CompletableFuture<Boolean> playerExists(UUID uuid);

    /**
     * Checks whether a player record exists for the given username (case-insensitive).
     *
     * @param name the player's username
     * @return a future containing {@code true} if the player exists
     */
    public abstract CompletableFuture<Boolean> playerExistsByName(String name);

    // =========================================================================
    // Transaction Operations
    // =========================================================================

    /**
     * Logs a gem transaction to the database.
     *
     * @param transaction the transaction to log
     * @return a future that completes when the log entry is written
     */
    public abstract CompletableFuture<Void> logTransaction(Transaction transaction);

    /**
     * Retrieves a page of transaction history for a specific player,
     * ordered by timestamp descending (newest first).
     *
     * @param uuid     the player's UUID
     * @param page     the page number (1-indexed)
     * @param pageSize the number of records per page
     * @return a future containing the list of transactions for the requested page
     */
    public abstract CompletableFuture<List<Transaction>> getTransactionHistory(UUID uuid, int page, int pageSize);

    // =========================================================================
    // Leaderboard
    // =========================================================================

    /**
     * Retrieves a page of players ordered by gems balance descending.
     *
     * @param page     the page number (1-indexed)
     * @param pageSize the number of records per page
     * @return a future containing the list of top players for the requested page
     */
    public abstract CompletableFuture<List<PlayerData>> getTopPlayers(int page, int pageSize);

    /**
     * Retrieves the total count of registered players in the database.
     *
     * @return a future containing the total count of players
     */
    public abstract CompletableFuture<Integer> getPlayerCount();

    /**
     * Retrieves the rank of a player in the leaderboard (1-indexed).
     *
     * @param uuid the player's unique identifier
     * @return a future containing the rank, or -1 if the player does not exist
     */
    public abstract CompletableFuture<Integer> getPlayerRank(UUID uuid);

    // =========================================================================
    // Table Name Helpers
    // =========================================================================

    /**
     * Returns the fully-qualified players table name (prefix + "players").
     *
     * @return the players table name
     */
    protected String getPlayersTable() {
        return tablePrefix + "players";
    }

    /**
     * Returns the fully-qualified transactions table name (prefix + "transactions").
     *
     * @return the transactions table name
     */
    protected String getTransactionsTable() {
        return tablePrefix + "transactions";
    }
}
