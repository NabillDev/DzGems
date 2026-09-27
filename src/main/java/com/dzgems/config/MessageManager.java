package com.dzgems.config;

import com.dzgems.util.ColorUtils;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

/**
 * Manages the plugin's {@code messages.yml} message file.
 * Provides methods to retrieve messages with placeholder replacement
 * and automatic color code translation.
 *
 * <p>Messages support the following built-in placeholders:</p>
 * <ul>
 *   <li>{@code {prefix}} – replaced with the value of the {@code prefix} message key</li>
 *   <li>{@code {currency}} – replaced with the currency name from config</li>
 * </ul>
 */
public class MessageManager {

    private final JavaPlugin plugin;
    private final ConfigManager configManager;
    private FileConfiguration messagesConfig;
    private File messagesFile;

    /**
     * Constructs a new MessageManager.
     *
     * @param plugin        the owning plugin instance
     * @param configManager the config manager (used to resolve {currency} placeholder)
     */
    public MessageManager(JavaPlugin plugin, ConfigManager configManager) {
        this.plugin = plugin;
        this.configManager = configManager;
    }

    /**
     * Saves the default {@code messages.yml} from the plugin JAR (if not present)
     * and loads the message configuration into memory.
     */
    public void loadMessages() {
        messagesFile = new File(plugin.getDataFolder(), "messages.yml");

        if (!messagesFile.exists()) {
            plugin.saveResource("messages.yml", false);
        }

        messagesConfig = YamlConfiguration.loadConfiguration(messagesFile);

        // Merge defaults from JAR to ensure new keys are available after updates
        InputStream defaultStream = plugin.getResource("messages.yml");
        if (defaultStream != null) {
            YamlConfiguration defaultConfig = YamlConfiguration.loadConfiguration(
                    new InputStreamReader(defaultStream, StandardCharsets.UTF_8)
            );
            messagesConfig.setDefaults(defaultConfig);
        }
    }

    /**
     * Retrieves a message by key with placeholder replacements.
     *
     * <p>Processing order:</p>
     * <ol>
     *   <li>The raw message is fetched from {@code messages.yml}</li>
     *   <li>{@code {prefix}} is replaced with the prefix message value (colorized)</li>
     *   <li>{@code {currency}} is replaced with the currency name from config</li>
     *   <li>All provided placeholders are applied ({@code {key}} → value)</li>
     *   <li>Color codes ({@code &}) are translated</li>
     * </ol>
     *
     * @param key          the message key in messages.yml
     * @param placeholders a map of placeholder names (without braces) to their replacement values
     * @return the fully processed, colorized message
     */
    public String getMessage(String key, Map<String, String> placeholders) {
        return format(key, placeholders);
    }

    /**
     * Formats a message with the specified key and replaces all placeholders.
     * Always translates color codes using '&' after all placeholder replacements.
     *
     * @param messageKey   the key of the message in messages.yml
     * @param placeholders a map of placeholders to replacement values
     * @return the formatted, colorized message
     */
    public String format(String messageKey, Map<String, String> placeholders) {
        String message = messagesConfig.getString(messageKey);

        if (message == null) {
            plugin.getLogger().warning("Missing message key in messages.yml: " + messageKey);
            return org.bukkit.ChatColor.translateAlternateColorCodes('&', "&cMissing message: " + messageKey);
        }

        // Replace {prefix} first (allows prefix to contain color codes)
        String prefix = messagesConfig.getString("prefix", "");
        message = message.replace("{prefix}", prefix);

        // Replace {currency} and {currency_plural} if they are not explicitly overridden
        if (configManager != null) {
            message = message.replace("{currency}", configManager.getCurrencyName());
            message = message.replace("{currency_plural}", configManager.getCurrencyNamePlural());
        }

        // Apply provided placeholders
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                String key = entry.getKey();
                String value = entry.getValue() != null ? entry.getValue() : "";

                // Support both "{placeholder}" and "placeholder" keys in the map
                if (key.startsWith("{") && key.endsWith("}")) {
                    message = message.replace(key, value);
                } else {
                    message = message.replace("{" + key + "}", value);
                }
            }
        }

        // Check if {reason} placeholder remains unreplaced and replace it with "N/A"
        if (message.contains("{reason}")) {
            message = message.replace("{reason}", "N/A");
        }

        // Apply colorization (including modern Hex codes) AFTER all placeholder replacements are done.
        return ColorUtils.colorize(message);
    }

    /**
     * Retrieves a message by key without any additional placeholders.
     * Built-in placeholders ({@code {prefix}}, {@code {currency}}) are still replaced.
     *
     * @param key the message key in messages.yml
     * @return the fully processed, colorized message
     */
    public String getMessage(String key) {
        return getMessage(key, Collections.emptyMap());
    }

    /**
     * Retrieves a list of formatted message strings from messages.yml.
     *
     * @param key          the message key in messages.yml
     * @param placeholders a map of placeholders to replacement values
     * @return the list of formatted, colorized messages
     */
    public java.util.List<String> getMessageList(String key, Map<String, String> placeholders) {
        java.util.List<String> list = messagesConfig.getStringList(key);
        if (list == null || list.isEmpty()) {
            return Collections.emptyList();
        }

        String prefix = messagesConfig.getString("prefix", "");
        java.util.List<String> formatted = new java.util.ArrayList<>();

        for (String line : list) {
            line = line.replace("{prefix}", prefix);
            if (configManager != null) {
                line = line.replace("{currency}", configManager.getCurrencyName());
                line = line.replace("{currency_plural}", configManager.getCurrencyNamePlural());
            }
            if (placeholders != null) {
                for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                    String k = entry.getKey();
                    String v = entry.getValue() != null ? entry.getValue() : "";
                    if (k.startsWith("{") && k.endsWith("}")) {
                        line = line.replace(k, v);
                    } else {
                        line = line.replace("{" + k + "}", v);
                    }
                }
            }
            formatted.add(ColorUtils.colorize(line));
        }
        return formatted;
    }

    /**
     * Reloads the messages configuration from disk.
     */
    public void reload() {
        loadMessages();
    }

    /**
     * @return the raw YAML configuration for messages
     */
    public FileConfiguration getMessagesConfig() {
        return messagesConfig;
    }
}
