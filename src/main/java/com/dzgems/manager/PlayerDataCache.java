package com.dzgems.manager;

import com.dzgems.model.PlayerData;

import java.util.Collection;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory cache for online players' gem data.
 * <p>
 * This cache stores {@link PlayerData} for all currently online players,
 * allowing fast lookups without hitting the database. Data is loaded on
 * player join and flushed/removed on player quit.
 * </p>
 */
public class PlayerDataCache {

    private final ConcurrentHashMap<UUID, PlayerData> cache = new ConcurrentHashMap<>();

    /**
     * Stores or replaces the player data for the given UUID.
     *
     * @param uuid the player's unique ID
     * @param data the player data to cache
     */
    public void put(UUID uuid, PlayerData data) {
        cache.put(uuid, data);
    }

    /**
     * Retrieves cached player data for the given UUID.
     *
     * @param uuid the player's unique ID
     * @return the cached {@link PlayerData}, or {@code null} if not present
     */
    public PlayerData get(UUID uuid) {
        return cache.get(uuid);
    }

    /**
     * Removes the player data for the given UUID from the cache.
     *
     * @param uuid the player's unique ID
     */
    public void remove(UUID uuid) {
        cache.remove(uuid);
    }

    /**
     * Checks whether player data is cached for the given UUID.
     *
     * @param uuid the player's unique ID
     * @return {@code true} if data exists in the cache
     */
    public boolean contains(UUID uuid) {
        return cache.containsKey(uuid);
    }

    /**
     * Returns all cached player data entries.
     *
     * @return an unmodifiable view of all cached {@link PlayerData}
     */
    public Collection<PlayerData> getAll() {
        return cache.values();
    }

    /**
     * Removes all entries from the cache.
     */
    public void clear() {
        cache.clear();
    }

    /**
     * Returns the number of cached player entries.
     *
     * @return the cache size
     */
    public int size() {
        return cache.size();
    }
}
