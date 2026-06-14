package com.dzgems.util;

import org.bukkit.ChatColor;

/**
 * Utility class for handling Minecraft chat color codes.
 * Provides convenient methods to translate {@code &} color codes
 * and strip existing color formatting.
 */
public final class ColorUtils {

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private ColorUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Translates alternate color codes using {@code &} as the color code
     * character into Minecraft-compatible {@code §} color codes.
     *
     * <p>Example: {@code "&aHello &bWorld"} becomes {@code "§aHello §bWorld"}.</p>
     *
     * @param message the message containing {@code &} color codes
     * @return the colorized message, or an empty string if message is {@code null}
     */
    public static String colorize(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    /**
     * Strips all Minecraft color and formatting codes from the given message.
     *
     * @param message the message to strip colors from
     * @return the message without any color codes, or an empty string if message is {@code null}
     */
    public static String stripColor(String message) {
        if (message == null) {
            return "";
        }
        return ChatColor.stripColor(colorize(message));
    }
}
