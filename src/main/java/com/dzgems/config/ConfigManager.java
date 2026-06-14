package com.dzgems.config;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Manages the plugin's {@code config.yml} configuration file.
 * Provides typed getter methods for all configuration values including
 * database connection details, connection pool settings, and plugin behavior settings.
 */
public class ConfigManager {

    private final JavaPlugin plugin;
    private FileConfiguration config;

    // Database settings
    private String databaseType;
    private String host;
    private int port;
    private String databaseName;
    private String username;
    private String password;
    private String tablePrefix;

    // Connection pool settings
    private int maxPoolSize;
    private int minIdle;
    private long connectionTimeout;
    private long idleTimeout;
    private long maxLifetime;

    // Plugin settings
    private String currencyName;
    private String currencySymbol;
    private boolean notifyOfflineGems;
    private boolean allowNegativeBalance;
    private boolean logTransactions;
    private String dateFormat;

    /**
     * Constructs a new ConfigManager for the given plugin and immediately
     * loads the configuration.
     *
     * @param plugin the owning plugin instance
     */
    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        loadConfig();
    }

    /**
     * Saves the default config.yml from the plugin JAR (if it doesn't exist)
     * and loads all configuration values into memory.
     */
    public void loadConfig() {
        plugin.saveDefaultConfig();
        plugin.reloadConfig();
        config = plugin.getConfig();

        // Database settings
        databaseType = config.getString("database.type", "MYSQL").toUpperCase();
        host = config.getString("database.host", "localhost");
        port = config.getInt("database.port", 3306);
        databaseName = config.getString("database.name", "minecraft");
        username = config.getString("database.username", "root");
        password = config.getString("database.password", "");
        tablePrefix = config.getString("database.table-prefix", "dzgems_");

        // Connection pool settings
        maxPoolSize = config.getInt("database.pool.maximum-pool-size", 10);
        minIdle = config.getInt("database.pool.minimum-idle", 2);
        connectionTimeout = config.getLong("database.pool.connection-timeout", 30000L);
        idleTimeout = config.getLong("database.pool.idle-timeout", 600000L);
        maxLifetime = config.getLong("database.pool.max-lifetime", 1800000L);

        // Plugin settings
        currencyName = config.getString("settings.currency-name", "Gems");
        currencySymbol = config.getString("settings.currency-symbol", "\u2666");
        notifyOfflineGems = config.getBoolean("settings.notify-offline-gems", true);
        allowNegativeBalance = config.getBoolean("settings.allow-negative-balance", false);
        logTransactions = config.getBoolean("settings.log-transactions", true);
        dateFormat = config.getString("settings.date-format", "yyyy-MM-dd HH:mm:ss");
    }

    /**
     * Reloads the configuration from disk.
     */
    public void reload() {
        loadConfig();
    }

    // -------------------------------------------------------------------------
    // Database Getters
    // -------------------------------------------------------------------------

    /**
     * @return the database type (MYSQL, MARIADB, POSTGRESQL, or SQLITE)
     */
    public String getDatabaseType() {
        return databaseType;
    }

    /**
     * @return the database host address
     */
    public String getHost() {
        return host;
    }

    /**
     * @return the database port number
     */
    public int getPort() {
        return port;
    }

    /**
     * @return the database name
     */
    public String getDatabaseName() {
        return databaseName;
    }

    /**
     * @return the database username
     */
    public String getUsername() {
        return username;
    }

    /**
     * @return the database password
     */
    public String getPassword() {
        return password;
    }

    /**
     * @return the table name prefix (e.g., "dzgems_")
     */
    public String getTablePrefix() {
        return tablePrefix;
    }

    // -------------------------------------------------------------------------
    // Pool Getters (matching HikariConnectionPool expectations)
    // -------------------------------------------------------------------------

    /**
     * @return the maximum connection pool size
     */
    public int getMaxPoolSize() {
        return maxPoolSize;
    }

    /**
     * @return the minimum number of idle connections in the pool
     */
    public int getMinIdle() {
        return minIdle;
    }

    /**
     * @return the connection timeout in milliseconds
     */
    public long getConnectionTimeout() {
        return connectionTimeout;
    }

    /**
     * @return the idle timeout in milliseconds
     */
    public long getIdleTimeout() {
        return idleTimeout;
    }

    /**
     * @return the maximum lifetime of a connection in milliseconds
     */
    public long getMaxLifetime() {
        return maxLifetime;
    }

    // -------------------------------------------------------------------------
    // Plugin Settings Getters
    // -------------------------------------------------------------------------

    /**
     * @return the currency display name (e.g., "Gems")
     */
    public String getCurrencyName() {
        return currencyName;
    }

    /**
     * Alias for {@link #getCurrencyName()} to satisfy plural references.
     *
     * @return the plural currency name
     */
    public String getCurrencyNamePlural() {
        return currencyName;
    }

    /**
     * @return the currency symbol (e.g., "💎" or "♦")
     */
    public String getCurrencySymbol() {
        return currencySymbol;
    }

    /**
     * @return {@code true} if players should be notified of gems received while offline
     */
    public boolean isNotifyOfflineGems() {
        return notifyOfflineGems;
    }

    /**
     * Alias for {@link #isNotifyOfflineGems()}.
     *
     * @return {@code true} if offline notifications are enabled
     */
    public boolean isNotifyOnOfflineReceive() {
        return notifyOfflineGems;
    }

    /**
     * @return {@code true} if player balances are allowed to go below zero
     */
    public boolean isAllowNegativeBalance() {
        return allowNegativeBalance;
    }

    /**
     * @return {@code true} if transactions should be logged to the database
     */
    public boolean isLogTransactions() {
        return logTransactions;
    }

    /**
     * @return the date format string for display (Java SimpleDateFormat pattern)
     */
    public String getDateFormat() {
        return dateFormat;
    }

    /**
     * @return the raw Bukkit FileConfiguration instance
     */
    public FileConfiguration getConfig() {
        return config;
    }
}
