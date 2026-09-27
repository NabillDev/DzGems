package com.dzgems.model;

import java.util.UUID;

/**
 * Represents a player's gem data stored in the database.
 * Tracks current balance, total gems ever added, and timestamps.
 *
 * <p>The {@code previousGems} field stores the balance at last logout,
 * enabling detection of offline gem additions when the player next joins.</p>
 */
public class PlayerData {

    private final UUID uuid;
    private volatile String username;
    private volatile long gems;
    private volatile long totalAdded;
    private volatile long lastSeen;
    private volatile long createdAt;
    private volatile long previousGems;

    /**
     * Constructs a new PlayerData instance with all fields.
     *
     * @param uuid         the player's unique identifier
     * @param username     the player's current username
     * @param gems         the current gem balance
     * @param totalAdded   the total gems ever added to this player
     * @param lastSeen     the last seen timestamp in epoch milliseconds
     * @param createdAt    the account creation timestamp in epoch milliseconds
     * @param previousGems the gem balance at the player's last logout
     */
    public PlayerData(UUID uuid, String username, long gems, long totalAdded,
                      long lastSeen, long createdAt, long previousGems) {
        this.uuid = uuid;
        this.username = username;
        this.gems = gems;
        this.totalAdded = totalAdded;
        this.lastSeen = lastSeen;
        this.createdAt = createdAt;
        this.previousGems = previousGems;
    }

    /**
     * Constructs a new PlayerData without explicit previousGems (defaults to 0).
     * Typically used when loading from the database.
     *
     * @param uuid       the player's unique identifier
     * @param username   the player's current username
     * @param gems       the current gem balance
     * @param totalAdded the total gems ever added to this player
     * @param lastSeen   the last seen timestamp in epoch milliseconds
     * @param createdAt  the account creation timestamp in epoch milliseconds
     */
    public PlayerData(UUID uuid, String username, long gems, long totalAdded,
                      long lastSeen, long createdAt) {
        this(uuid, username, gems, totalAdded, lastSeen, createdAt, 0L);
    }

    /**
     * Constructs a new PlayerData with default values for a first-time player.
     *
     * @param uuid     the player's unique identifier
     * @param username the player's current username
     */
    public PlayerData(UUID uuid, String username) {
        this(uuid, username, 0L, 0L, System.currentTimeMillis(), System.currentTimeMillis(), 0L);
    }

    // -------------------------------------------------------------------------
    // Gem operations
    // -------------------------------------------------------------------------

    /**
     * Adds the specified amount of gems to the player's balance.
     * Also increments the totalAdded counter.
     *
     * @param amount the amount of gems to add (must be positive)
     * @throws IllegalArgumentException if amount is negative
     */
    public synchronized void addGems(long amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount to add cannot be negative: " + amount);
        }
        this.gems += amount;
        this.totalAdded += amount;
    }

    /**
     * Removes the specified amount of gems from the player's balance.
     *
     * @param amount        the amount of gems to remove (must be positive)
     * @param allowNegative if {@code true}, the balance may go below zero;
     *                      if {@code false}, the operation fails when the player
     *                      does not have enough gems
     * @return {@code true} if the removal was successful, {@code false} if the
     *         player had insufficient gems and {@code allowNegative} was false
     * @throws IllegalArgumentException if amount is negative
     */
    public synchronized boolean removeGems(long amount, boolean allowNegative) {
        if (amount < 0) {
            throw new IllegalArgumentException("Amount to remove cannot be negative: " + amount);
        }
        if (!allowNegative && this.gems < amount) {
            return false;
        }
        this.gems -= amount;
        return true;
    }

    /**
     * Sets the player's gem balance to the specified amount.
     *
     * @param amount the new gem balance
     */
    public synchronized void setGems(long amount) {
        this.gems = amount;
    }

    // -------------------------------------------------------------------------
    // Getters and Setters
    // -------------------------------------------------------------------------

    /**
     * @return the player's unique identifier
     */
    public UUID getUuid() {
        return uuid;
    }

    /**
     * @return the player's current username
     */
    public String getUsername() {
        return username;
    }

    /**
     * @param username the new username to set
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /**
     * @return the current gem balance
     */
    public long getGems() {
        return gems;
    }

    /**
     * @return the total gems ever added to this player
     */
    public long getTotalAdded() {
        return totalAdded;
    }

    /**
     * @param totalAdded the new total added value
     */
    public void setTotalAdded(long totalAdded) {
        this.totalAdded = totalAdded;
    }

    /**
     * @return the last seen timestamp in epoch milliseconds
     */
    public long getLastSeen() {
        return lastSeen;
    }

    /**
     * @param lastSeen the new last seen timestamp in epoch milliseconds
     */
    public void setLastSeen(long lastSeen) {
        this.lastSeen = lastSeen;
    }

    /**
     * @return the account creation timestamp in epoch milliseconds
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * @param createdAt the creation timestamp in epoch milliseconds
     */
    public void setCreatedAt(long createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * Returns the gem balance recorded at the player's last logout.
     * Compare with {@link #getGems()} on join to detect offline additions.
     *
     * @return the previous gem balance
     */
    public long getPreviousGems() {
        return previousGems;
    }

    /**
     * @param previousGems the gem balance to record (typically set at logout)
     */
    public void setPreviousGems(long previousGems) {
        this.previousGems = previousGems;
    }

    @Override
    public String toString() {
        return "PlayerData{" +
                "uuid=" + uuid +
                ", username='" + username + '\'' +
                ", gems=" + gems +
                ", totalAdded=" + totalAdded +
                ", previousGems=" + previousGems +
                ", lastSeen=" + lastSeen +
                ", createdAt=" + createdAt +
                '}';
    }
}
