package com.dzgems.database.impl;

import com.dzgems.database.DatabaseManager;
import com.dzgems.database.HikariConnectionPool;
import com.dzgems.model.PlayerData;
import com.dzgems.model.Transaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * PostgreSQL implementation of {@link DatabaseManager}.
 * <p>
 * Uses PostgreSQL-specific DDL (SERIAL, ON CONFLICT ... DO UPDATE) and
 * standard SQL pagination (LIMIT / OFFSET).
 * </p>
 *
 * @author DzGems
 */
public class PostgreSQLDatabase extends DatabaseManager {

    private static final Logger LOGGER = Logger.getLogger("DzGems");

    private final HikariConnectionPool pool;

    /**
     * Creates a new PostgreSQL database manager.
     *
     * @param pool        the HikariCP connection pool
     * @param tablePrefix the table name prefix
     */
    public PostgreSQLDatabase(HikariConnectionPool pool, String tablePrefix) {
        super(tablePrefix);
        this.pool = pool;
    }

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    public void initialize() throws Exception {
        try (Connection conn = pool.getConnection()) {
            // Create players table
            String createPlayers = "CREATE TABLE IF NOT EXISTS " + getPlayersTable() + " ("
                    + "uuid VARCHAR(36) NOT NULL PRIMARY KEY, "
                    + "username VARCHAR(16) NOT NULL, "
                    + "gems BIGINT NOT NULL DEFAULT 0, "
                    + "total_added BIGINT NOT NULL DEFAULT 0, "
                    + "previous_gems BIGINT NOT NULL DEFAULT 0, "
                    + "last_seen TIMESTAMP DEFAULT CURRENT_TIMESTAMP, "
                    + "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");";

            try (PreparedStatement ps = conn.prepareStatement(createPlayers)) {
                ps.executeUpdate();
            }

            // Migration: ensure previous_gems column exists on existing tables
            try (ResultSet rs = conn.getMetaData().getColumns(null, null, getPlayersTable(), "previous_gems")) {
                if (!rs.next()) {
                    try (PreparedStatement ps = conn.prepareStatement(
                            "ALTER TABLE " + getPlayersTable() + " ADD COLUMN previous_gems BIGINT NOT NULL DEFAULT 0;")) {
                        ps.executeUpdate();
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.WARNING, "[DzGems] Could not check/add previous_gems column in PostgreSQL: " + e.getMessage());
            }

            // Create indexes separately (PostgreSQL does not allow inline INDEX in CREATE TABLE)
            String idxUsername = "CREATE INDEX IF NOT EXISTS idx_" + getPlayersTable() + "_username ON "
                    + getPlayersTable() + " (username);";
            String idxGems = "CREATE INDEX IF NOT EXISTS idx_" + getPlayersTable() + "_gems ON "
                    + getPlayersTable() + " (gems);";

            try (PreparedStatement ps = conn.prepareStatement(idxUsername)) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(idxGems)) {
                ps.executeUpdate();
            }

            // Create transactions table
            String createTransactions = "CREATE TABLE IF NOT EXISTS " + getTransactionsTable() + " ("
                    + "id SERIAL PRIMARY KEY, "
                    + "uuid VARCHAR(36) NOT NULL, "
                    + "username VARCHAR(16) NOT NULL, "
                    + "amount BIGINT NOT NULL, "
                    + "type VARCHAR(10) NOT NULL, "
                    + "reason VARCHAR(255), "
                    + "executed_by VARCHAR(36), "
                    + "timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP"
                    + ");";

            try (PreparedStatement ps = conn.prepareStatement(createTransactions)) {
                ps.executeUpdate();
            }

            // Create indexes for transactions
            String idxTxUuid = "CREATE INDEX IF NOT EXISTS idx_" + getTransactionsTable() + "_uuid ON "
                    + getTransactionsTable() + " (uuid);";
            String idxTxTimestamp = "CREATE INDEX IF NOT EXISTS idx_" + getTransactionsTable() + "_timestamp ON "
                    + getTransactionsTable() + " (timestamp);";

            try (PreparedStatement ps = conn.prepareStatement(idxTxUuid)) {
                ps.executeUpdate();
            }
            try (PreparedStatement ps = conn.prepareStatement(idxTxTimestamp)) {
                ps.executeUpdate();
            }

            LOGGER.info("[DzGems] PostgreSQL tables initialized successfully.");
        }
    }

    @Override
    public void close() {
        pool.close();
    }

    // =========================================================================
    // Player Data
    // =========================================================================

    @Override
    public CompletableFuture<PlayerData> getPlayerData(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM " + getPlayersTable() + " WHERE uuid = ?;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapPlayerData(rs);
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to get player data for " + uuid, e);
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<PlayerData> getPlayerDataByName(String name) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT * FROM " + getPlayersTable() + " WHERE LOWER(username) = LOWER(?);";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, name);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return mapPlayerData(rs);
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to get player data for name " + name, e);
            }
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> savePlayerData(PlayerData data) {
        return CompletableFuture.runAsync(() -> {
            // Use ON CONFLICT to either insert or fully replace
            String sql = "INSERT INTO " + getPlayersTable()
                    + " (uuid, username, gems, total_added, previous_gems, last_seen, created_at)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?)"
                    + " ON CONFLICT (uuid) DO UPDATE SET"
                    + " username = EXCLUDED.username,"
                    + " gems = EXCLUDED.gems,"
                    + " total_added = EXCLUDED.total_added,"
                    + " previous_gems = EXCLUDED.previous_gems,"
                    + " last_seen = EXCLUDED.last_seen,"
                    + " created_at = EXCLUDED.created_at;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, data.getUuid().toString());
                ps.setString(2, data.getUsername());
                ps.setLong(3, data.getGems());
                ps.setLong(4, data.getTotalAdded());
                ps.setLong(5, data.getPreviousGems());
                ps.setTimestamp(6, new Timestamp(data.getLastSeen()));
                ps.setTimestamp(7, new Timestamp(data.getCreatedAt()));
                ps.executeUpdate();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to save player data for " + data.getUuid(), e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> updateGems(UUID uuid, long gems, long totalAdded) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE " + getPlayersTable()
                    + " SET gems = ?, total_added = ?, last_seen = CURRENT_TIMESTAMP WHERE uuid = ?;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setLong(1, gems);
                ps.setLong(2, totalAdded);
                ps.setString(3, uuid.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to update gems for " + uuid, e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> updatePreviousGems(UUID uuid, long previousGems) {
        return CompletableFuture.runAsync(() -> {
            String sql = "UPDATE " + getPlayersTable()
                    + " SET previous_gems = ? WHERE uuid = ?;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setLong(1, previousGems);
                ps.setString(2, uuid.toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to update previous_gems for " + uuid, e);
            }
        });
    }

    @Override
    public CompletableFuture<Void> createOrUpdatePlayer(PlayerData data) {
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO " + getPlayersTable()
                    + " (uuid, username, gems, total_added, previous_gems, last_seen, created_at)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?)"
                    + " ON CONFLICT (uuid) DO UPDATE SET"
                    + " username = EXCLUDED.username,"
                    + " gems = EXCLUDED.gems,"
                    + " total_added = EXCLUDED.total_added,"
                    + " previous_gems = EXCLUDED.previous_gems,"
                    + " last_seen = EXCLUDED.last_seen;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, data.getUuid().toString());
                ps.setString(2, data.getUsername());
                ps.setLong(3, data.getGems());
                ps.setLong(4, data.getTotalAdded());
                ps.setLong(5, data.getPreviousGems());
                ps.setTimestamp(6, new Timestamp(data.getLastSeen()));
                ps.setTimestamp(7, new Timestamp(data.getCreatedAt()));
                ps.executeUpdate();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to create/update player " + data.getUuid(), e);
            }
        });
    }

    @Override
    public CompletableFuture<Boolean> playerExists(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT 1 FROM " + getPlayersTable() + " WHERE uuid = ? LIMIT 1;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to check player existence for " + uuid, e);
            }
            return false;
        });
    }

    @Override
    public CompletableFuture<Boolean> playerExistsByName(String name) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT 1 FROM " + getPlayersTable() + " WHERE LOWER(username) = LOWER(?) LIMIT 1;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, name);
                try (ResultSet rs = ps.executeQuery()) {
                    return rs.next();
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to check player existence for name " + name, e);
            }
            return false;
        });
    }

    // =========================================================================
    // Transactions
    // =========================================================================

    @Override
    public CompletableFuture<Void> logTransaction(Transaction transaction) {
        return CompletableFuture.runAsync(() -> {
            String sql = "INSERT INTO " + getTransactionsTable()
                    + " (uuid, username, amount, type, reason, executed_by, timestamp)"
                    + " VALUES (?, ?, ?, ?, ?, ?, ?);";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, transaction.getUuid());
                ps.setString(2, transaction.getUsername());
                ps.setLong(3, transaction.getAmount());
                ps.setString(4, transaction.getType().name());
                ps.setString(5, transaction.getReason());
                ps.setString(6, transaction.getExecutedBy());
                ps.setTimestamp(7, new Timestamp(transaction.getTimestamp()));
                ps.executeUpdate();
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to log transaction for " + transaction.getUuid(), e);
            }
        });
    }

    @Override
    public CompletableFuture<List<Transaction>> getTransactionHistory(UUID uuid, int page, int pageSize) {
        return CompletableFuture.supplyAsync(() -> {
            List<Transaction> transactions = new ArrayList<>();
            int offset = (page - 1) * pageSize;

            String sql = "SELECT * FROM " + getTransactionsTable()
                    + " WHERE uuid = ? ORDER BY timestamp DESC LIMIT ? OFFSET ?;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setString(1, uuid.toString());
                ps.setInt(2, pageSize);
                ps.setInt(3, offset);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        transactions.add(mapTransaction(rs));
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to get transaction history for " + uuid, e);
            }
            return transactions;
        });
    }

    // =========================================================================
    // Leaderboard
    // =========================================================================

    @Override
    public CompletableFuture<List<PlayerData>> getTopPlayers(int page, int pageSize) {
        return CompletableFuture.supplyAsync(() -> {
            List<PlayerData> players = new ArrayList<>();
            int offset = (page - 1) * pageSize;

            String sql = "SELECT * FROM " + getPlayersTable()
                    + " ORDER BY gems DESC LIMIT ? OFFSET ?;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {

                ps.setInt(1, pageSize);
                ps.setInt(2, offset);

                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        players.add(mapPlayerData(rs));
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to get top players", e);
            }
            return players;
        });
    }

    @Override
    public CompletableFuture<Integer> getPlayerCount() {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT COUNT(*) FROM " + getPlayersTable() + ";";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return rs.getInt(1);
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to get player count", e);
            }
            return 0;
        });
    }

    @Override
    public CompletableFuture<Integer> getPlayerRank(UUID uuid) {
        return CompletableFuture.supplyAsync(() -> {
            String sql = "SELECT (SELECT COUNT(*) FROM " + getPlayersTable()
                    + " WHERE gems > p.gems) + 1 AS rank FROM " + getPlayersTable()
                    + " p WHERE p.uuid = ?;";
            try (Connection conn = pool.getConnection();
                 PreparedStatement ps = conn.prepareStatement(sql)) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return rs.getInt("rank");
                    }
                }
            } catch (SQLException e) {
                LOGGER.log(Level.SEVERE, "[DzGems] Failed to get player rank for " + uuid, e);
            }
            return -1;
        });
    }

    // =========================================================================
    // Result Set Mappers
    // =========================================================================

    /**
     * Maps the current row of a {@link ResultSet} to a {@link PlayerData} object.
     *
     * @param rs the result set positioned at a valid row
     * @return a populated PlayerData instance
     * @throws SQLException if a database access error occurs
     */
    private PlayerData mapPlayerData(ResultSet rs) throws SQLException {
        UUID uuid = UUID.fromString(rs.getString("uuid"));
        String username = rs.getString("username");
        long gems = rs.getLong("gems");
        long totalAdded = rs.getLong("total_added");

        Timestamp lastSeenTs = rs.getTimestamp("last_seen");
        long lastSeen = lastSeenTs != null ? lastSeenTs.getTime() : System.currentTimeMillis();

        Timestamp createdAtTs = rs.getTimestamp("created_at");
        long createdAt = createdAtTs != null ? createdAtTs.getTime() : System.currentTimeMillis();

        long previousGems = 0L;
        try {
            previousGems = rs.getLong("previous_gems");
        } catch (SQLException ignored) {
            // In case column was not yet added on older schema
        }

        return new PlayerData(uuid, username, gems, totalAdded, lastSeen, createdAt, previousGems);
    }

    /**
     * Maps the current row of a {@link ResultSet} to a {@link Transaction} object.
     *
     * @param rs the result set positioned at a valid row
     * @return a populated Transaction instance
     * @throws SQLException if a database access error occurs
     */
    private Transaction mapTransaction(ResultSet rs) throws SQLException {
        int id = rs.getInt("id");
        String uuid = rs.getString("uuid");
        String username = rs.getString("username");
        long amount = rs.getLong("amount");
        Transaction.TransactionType type = Transaction.TransactionType.valueOf(rs.getString("type"));
        String reason = rs.getString("reason");
        String executedBy = rs.getString("executed_by");

        Timestamp timestampTs = rs.getTimestamp("timestamp");
        long timestamp = timestampTs != null ? timestampTs.getTime() : System.currentTimeMillis();

        return new Transaction(id, uuid, username, amount, type, reason, executedBy, timestamp);
    }
}
