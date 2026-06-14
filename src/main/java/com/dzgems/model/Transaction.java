package com.dzgems.model;

/**
 * Represents a single gem transaction record for audit and history purposes.
 * Each transaction captures who performed the action, the amount, type, and reason.
 */
public class Transaction {

    /**
     * The type of gem transaction.
     */
    public enum TransactionType {
        /** Gems were added to a player's balance. */
        ADD,
        /** Gems were removed from a player's balance. */
        REMOVE,
        /** A player's gem balance was set to a specific value. */
        SET,
        /** Gems were spent on a purchase (e.g., shop item). */
        PURCHASE
    }

    private final int id;
    private final String uuid;
    private final String username;
    private final long amount;
    private final TransactionType type;
    private final String reason;
    private final String executedBy;
    private final long timestamp;

    /**
     * Constructs a new Transaction with all fields.
     *
     * @param id         the unique transaction ID (database primary key)
     * @param uuid       the UUID string of the target player
     * @param username   the username of the target player at the time of transaction
     * @param amount     the gem amount involved in this transaction
     * @param type       the type of transaction
     * @param reason     the reason or description for this transaction
     * @param executedBy the name of who executed this transaction (player name or "CONSOLE")
     * @param timestamp  the timestamp of this transaction in epoch milliseconds
     */
    public Transaction(int id, String uuid, String username, long amount,
                       TransactionType type, String reason, String executedBy,
                       long timestamp) {
        this.id = id;
        this.uuid = uuid;
        this.username = username;
        this.amount = amount;
        this.type = type;
        this.reason = reason;
        this.executedBy = executedBy;
        this.timestamp = timestamp;
    }

    /**
     * Constructs a new Transaction without an ID (for creating new records
     * before database insertion).
     *
     * @param uuid       the UUID string of the target player
     * @param username   the username of the target player at the time of transaction
     * @param amount     the gem amount involved in this transaction
     * @param type       the type of transaction
     * @param reason     the reason or description for this transaction
     * @param executedBy the name of who executed this transaction
     * @param timestamp  the timestamp of this transaction in epoch milliseconds
     */
    public Transaction(String uuid, String username, long amount,
                       TransactionType type, String reason, String executedBy,
                       long timestamp) {
        this(-1, uuid, username, amount, type, reason, executedBy, timestamp);
    }

    // -------------------------------------------------------------------------
    // Getters
    // -------------------------------------------------------------------------

    /**
     * @return the unique transaction ID, or {@code -1} if not yet persisted
     */
    public int getId() {
        return id;
    }

    /**
     * @return the UUID string of the target player
     */
    public String getUuid() {
        return uuid;
    }

    /**
     * @return the username of the target player at the time of transaction
     */
    public String getUsername() {
        return username;
    }

    /**
     * @return the gem amount involved in this transaction
     */
    public long getAmount() {
        return amount;
    }

    /**
     * @return the type of transaction
     */
    public TransactionType getType() {
        return type;
    }

    /**
     * @return the reason or description for this transaction
     */
    public String getReason() {
        return reason;
    }

    /**
     * @return the name of who executed this transaction
     */
    public String getExecutedBy() {
        return executedBy;
    }

    /**
     * @return the timestamp of this transaction in epoch milliseconds
     */
    public long getTimestamp() {
        return timestamp;
    }

    @Override
    public String toString() {
        return "Transaction{" +
                "id=" + id +
                ", uuid='" + uuid + '\'' +
                ", username='" + username + '\'' +
                ", amount=" + amount +
                ", type=" + type +
                ", reason='" + reason + '\'' +
                ", executedBy='" + executedBy + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}
