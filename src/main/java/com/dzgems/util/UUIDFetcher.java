package com.dzgems.util;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;

import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Utility class for resolving player names to UUIDs and parsing UUID strings.
 *
 * <p>This class uses Bukkit's offline player data to resolve names.
 * It does <strong>not</strong> perform Mojang API lookups; it only checks
 * players who have joined the server before.</p>
 */
public final class UUIDFetcher {

    /**
     * Regex pattern matching a standard UUID with dashes
     * (e.g., {@code 069a79f4-44e9-4726-a5be-fca90e38aaf5}).
     */
    private static final Pattern UUID_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    );

    /**
     * Regex pattern matching a UUID without dashes
     * (e.g., {@code 069a79f444e94726a5befca90e38aaf5}).
     */
    private static final Pattern UUID_NO_DASHES_PATTERN = Pattern.compile(
            "^[0-9a-fA-F]{32}$"
    );

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private UUIDFetcher() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Attempts to resolve a player name to their UUID using Bukkit's
     * offline player data.
     *
     * <p>This method checks if the player has played on the server before.
     * If they have, their UUID is returned. Otherwise, {@code null} is returned.</p>
     *
     * <p><strong>Note:</strong> This method should be called from the main thread
     * as it accesses Bukkit player data. For use in async contexts, schedule
     * the call back to the main thread first.</p>
     *
     * @param name the player's username to look up
     * @return the player's UUID if found, or {@code null} if the player has never joined
     */
    @SuppressWarnings("deprecation")
    public static UUID getUUID(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(name);
        if (offlinePlayer.hasPlayedBefore() || offlinePlayer.isOnline()) {
            return offlinePlayer.getUniqueId();
        }
        return null;
    }

    /**
     * Checks whether the given string is a valid UUID format.
     * Accepts UUIDs with dashes only (standard format).
     *
     * @param input the string to validate
     * @return {@code true} if the input matches UUID format, {@code false} otherwise
     */
    public static boolean isValidUUID(String input) {
        if (input == null || input.isEmpty()) {
            return false;
        }
        return UUID_PATTERN.matcher(input).matches();
    }

    /**
     * Parses a UUID string with or without dashes.
     *
     * <p>If the input is a 32-character hex string (no dashes), dashes will
     * be inserted at the appropriate positions before parsing.</p>
     *
     * @param input the UUID string to parse (with or without dashes)
     * @return the parsed UUID
     * @throws IllegalArgumentException if the input is not a valid UUID format
     */
    public static UUID parseUUID(String input) {
        if (input == null || input.isEmpty()) {
            throw new IllegalArgumentException("UUID string cannot be null or empty");
        }

        // If it already has dashes, parse directly
        if (UUID_PATTERN.matcher(input).matches()) {
            return UUID.fromString(input);
        }

        // If it's a 32-character hex string, insert dashes
        if (UUID_NO_DASHES_PATTERN.matcher(input).matches()) {
            String withDashes = input.substring(0, 8) + "-" +
                    input.substring(8, 12) + "-" +
                    input.substring(12, 16) + "-" +
                    input.substring(16, 20) + "-" +
                    input.substring(20, 32);
            return UUID.fromString(withDashes);
        }

        throw new IllegalArgumentException("Invalid UUID format: " + input);
    }
}
