package com.dzgems.util;

import net.md_5.bungee.api.ChatColor;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utility class for handling Minecraft chat color codes.
 * Supports legacy color codes (&a, &b, etc.) and modern Hex colors (&#RRGGBB).
 */
public final class ColorUtils {

    private static final Pattern HEX_PATTERN = Pattern.compile("&#([A-Fa-f0-9]{6})");

    /**
     * Private constructor to prevent instantiation of this utility class.
     */
    private ColorUtils() {
        throw new UnsupportedOperationException("Utility class cannot be instantiated");
    }

    /**
     * Translates alternate color codes using {@code &} as the color code
     * character into Minecraft-compatible color codes, including hex colors (&#RRGGBB).
     *
     * <p>Examples:
     * <ul>
     *   <li>{@code "&aHello &bWorld"}</li>
     *   <li>{@code "&#00e5ffCyan Glow"}</li>
     * </ul>
     * </p>
     *
     * @param message the message containing color codes
     * @return the colorized message, or an empty string if message is {@code null}
     */
    public static String colorize(String message) {
        if (message == null) {
            return "";
        }

        // Translate Hex color codes &#RRGGBB
        Matcher matcher = HEX_PATTERN.matcher(message);
        StringBuffer buffer = new StringBuffer();
        while (matcher.find()) {
            String hex = matcher.group(1);
            try {
                matcher.appendReplacement(buffer, ChatColor.of("#" + hex).toString());
            } catch (Exception e) {
                matcher.appendReplacement(buffer, matcher.group(0));
            }
        }
        matcher.appendTail(buffer);

        // Translate standard Minecraft & color codes
        return ChatColor.translateAlternateColorCodes('&', buffer.toString());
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
