package com.dzgems;

import com.dzgems.command.GemsCommand;
import com.dzgems.config.ConfigManager;
import com.dzgems.config.MessageManager;
import com.dzgems.database.DatabaseManager;
import com.dzgems.database.HikariConnectionPool;
import com.dzgems.database.impl.MariaDBDatabase;
import com.dzgems.database.impl.MySQLDatabase;
import com.dzgems.database.impl.PostgreSQLDatabase;
import com.dzgems.database.impl.SQLiteDatabase;
import com.dzgems.listener.PlayerJoinListener;
import com.dzgems.listener.PlayerQuitListener;
import com.dzgems.manager.GemsManager;
import com.dzgems.manager.PlayerDataCache;

import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.logging.Level;

/**
 * DzGems &mdash; A virtual gems/currency system for Minecraft servers.
 * <p>
 * This is the main plugin entry-point.  It initializes all subsystems
 * (configuration, database, cache, command handler, event listeners) on
 * {@link #onEnable()} and tears everything down cleanly on {@link #onDisable()}.
 * </p>
 *
 * @author DzGems Team
 */
public class DzGemsPlugin extends JavaPlugin {

    private static DzGemsPlugin instance;

    private ConfigManager configManager;
    private MessageManager messageManager;
    private HikariConnectionPool connectionPool;
    private DatabaseManager databaseManager;
    private PlayerDataCache playerDataCache;
    private GemsManager gemsManager;

    // =========================================================================
    // Lifecycle
    // =========================================================================

    @Override
    public void onEnable() {
        instance = this;
        long startTime = System.currentTimeMillis();

        // --- Configuration ---
        configManager = new ConfigManager(this);
        messageManager = new MessageManager(this, configManager);
        messageManager.loadMessages();

        // --- Startup banner (phase 1) ---
        printBannerTop();

        // --- Database ---
        boolean dbSuccess = initializeDatabase();
        if (!dbSuccess) {
            printBannerBottom(false, 0);
            getLogger().severe("Disabling DzGems due to database initialization failure.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        // --- Cache & Manager ---
        playerDataCache = new PlayerDataCache();
        gemsManager = new GemsManager(this, databaseManager, playerDataCache, configManager);

        // --- Commands ---
        registerCommands();

        // --- Listeners ---
        registerListeners();

        // --- PlaceholderAPI Expansion ---
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") != null) {
            new com.dzgems.expansion.DzGemsExpansion(this).register();
            getLogger().info("PlaceholderAPI expansion registered successfully.");
        } else {
            getLogger().warning("PlaceholderAPI not found. Placeholder expansion will not be registered.");
        }

        long elapsed = System.currentTimeMillis() - startTime;
        printBannerBottom(true, elapsed);
    }

    @Override
    public void onDisable() {
        // Flush all cached online player data to the database
        if (gemsManager != null) {
            getLogger().info("Saving all online player data...");
            gemsManager.saveAllPlayers();
            getLogger().info("All player data saved successfully.");
        }

        // Close the database connection pool
        if (connectionPool != null) {
            connectionPool.close();
        }

        instance = null;
        getLogger().info("DzGems has been disabled. Goodbye!");
    }

    // =========================================================================
    // Initialization helpers
    // =========================================================================

    /**
     * Initializes the database connection pool and database manager based on
     * the configured database type.
     *
     * @return {@code true} if initialization succeeded, {@code false} otherwise
     */
    private boolean initializeDatabase() {
        try {
            if (!getDataFolder().exists()) {
                getDataFolder().mkdirs();
            }
            connectionPool = new HikariConnectionPool(getDataFolder(), configManager);

            String dbType = configManager.getDatabaseType().toUpperCase();
            String tablePrefix = configManager.getTablePrefix();

            switch (dbType) {
                case "MYSQL":
                    databaseManager = new MySQLDatabase(connectionPool, tablePrefix);
                    break;
                case "MARIADB":
                    databaseManager = new MariaDBDatabase(connectionPool, tablePrefix);
                    break;
                case "POSTGRESQL":
                    databaseManager = new PostgreSQLDatabase(connectionPool, tablePrefix);
                    break;
                case "SQLITE":
                    databaseManager = new SQLiteDatabase(connectionPool, tablePrefix);
                    break;
                default:
                    getLogger().severe("Unsupported database type: " + dbType);
                    return false;
            }

            databaseManager.initialize();
            return true;
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Failed to initialize database!", e);
            return false;
        }
    }

    /**
     * Registers the main /gems command and its tab completer.
     */
    private void registerCommands() {
        GemsCommand gemsCommand = new GemsCommand(this, gemsManager, playerDataCache, configManager, messageManager);

        PluginCommand cmd = getCommand("gems");
        if (cmd != null) {
            cmd.setExecutor(gemsCommand);
            cmd.setTabCompleter(gemsCommand);
        } else {
            getLogger().warning("Could not register 'gems' command. Is it defined in plugin.yml?");
        }
    }

    /**
     * Registers all event listeners.
     */
    private void registerListeners() {
        getServer().getPluginManager().registerEvents(
                new PlayerJoinListener(this, gemsManager, playerDataCache, configManager, messageManager),
                this
        );
        getServer().getPluginManager().registerEvents(
                new PlayerQuitListener(gemsManager, playerDataCache),
                this
        );
        getServer().getPluginManager().registerEvents(
                new com.dzgems.gui.LeaderboardGUIListener(this),
                this
        );
    }

    // =========================================================================
    // Startup banner
    // =========================================================================

    /**
     * Prints the top portion of the startup banner to the console.
     */
    private void printBannerTop() {
        getLogger().info("");
        getLogger().info("  ____       ____                     ");
        getLogger().info(" |  _ \\ ____/ ___| ___ _ __ ___  ___ ");
        getLogger().info(" | | | |_  / |  _ / _ \\ '_ ` _ \\/ __|");
        getLogger().info(" | |_| |/ /| |_| |  __/ | | | | \\__ \\");
        getLogger().info(" |____//___|\\____|\\___|\\_| |_| |_|___/");
        getLogger().info("");
        getLogger().info("  Version: " + getDescription().getVersion());
        getLogger().info("  Author:  " + String.join(", ", getDescription().getAuthors()));
        getLogger().info("");
    }

    /**
     * Prints the bottom portion of the startup banner, including connection status.
     *
     * @param dbConnected whether the database connected successfully
     * @param elapsedMs   the time in milliseconds taken to initialize
     */
    private void printBannerBottom(boolean dbConnected, long elapsedMs) {
        String dbType = configManager.getDatabaseType().toUpperCase();

        if (dbConnected) {
            getLogger().info("  Database: " + dbType + " - Connected ✓");
            getLogger().info("  Table Prefix: " + configManager.getTablePrefix());
            getLogger().info("  Startup completed in " + elapsedMs + "ms");
        } else {
            getLogger().severe("  Database: " + dbType + " - Failed ✗");
            getLogger().severe("  Please check your database configuration in config.yml");
        }

        getLogger().info("");
        getLogger().info("  ─────────────────────────────────────");
        getLogger().info("");
    }

    // =========================================================================
    // Accessors (for other components that need plugin references)
    // =========================================================================

    /**
     * Returns the singleton plugin instance.
     *
     * @return the {@link DzGemsPlugin} instance
     */
    public static DzGemsPlugin getInstance() {
        return instance;
    }

    /**
     * Returns the configuration manager.
     *
     * @return the {@link ConfigManager}
     */
    public ConfigManager getConfigManager() {
        return configManager;
    }

    /**
     * Returns the message manager.
     *
     * @return the {@link MessageManager}
     */
    public MessageManager getMessageManager() {
        return messageManager;
    }

    /**
     * Returns the database manager.
     *
     * @return the {@link DatabaseManager}
     */
    public DatabaseManager getDatabaseManager() {
        return databaseManager;
    }

    /**
     * Returns the gems manager.
     *
     * @return the {@link GemsManager}
     */
    public GemsManager getGemsManager() {
        return gemsManager;
    }

    /**
     * Returns the player data cache.
     *
     * @return the {@link PlayerDataCache}
     */
    public PlayerDataCache getPlayerDataCache() {
        return playerDataCache;
    }

    /**
     * Returns the HikariCP connection pool.
     *
     * @return the {@link HikariConnectionPool}
     */
    public HikariConnectionPool getConnectionPool() {
        return connectionPool;
    }
}
