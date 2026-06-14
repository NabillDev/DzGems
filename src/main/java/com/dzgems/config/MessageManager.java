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
        String message = messagesConfig.getString(key);

        if (message == null) {
            plugin.getLogger().warning("Missing message key in messages.yml: " + key);
            return ColorUtils.colorize("&cMissing message: " + key);
        }

        // Step 1: Replace {prefix} first (allows prefix to contain color codes)
        String prefix = messagesConfig.getString("prefix", "");
        message = message.replace("{prefix}", prefix);

        // Step 2: Replace {currency} with currency name from config
        if (configManager != null) {
            message = message.replace("{currency}", configManager.getCurrencyName());
            message = message.replace("{currency_plural}", configManager.getCurrencyNamePlural());
        }

        // Step 3: Apply user-provided placeholders
        if (placeholders != null) {
            for (Map.Entry<String, String> entry : placeholders.entrySet()) {
                message = message.replace("{" + entry.getKey() + "}", entry.getValue());
            }
        }

        // Step 4: Colorize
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
