package com.dzgems.database;

import com.dzgems.config.ConfigManager;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Wrapper around HikariCP that provides a managed JDBC connection pool.
 * <p>
 * The pool is configured automatically from {@link ConfigManager} settings
 * and supports MySQL, MariaDB, PostgreSQL, and SQLite backends.
 * </p>
 *
 * @author DzGems
 */
public class HikariConnectionPool {

    private static final Logger LOGGER = Logger.getLogger("DzGems");

    private HikariDataSource dataSource;

    public HikariConnectionPool(ConfigManager config) {
        this(new java.io.File("plugins/DzGems"), config);
    }

    /**
     * Creates and initializes the HikariCP connection pool with a data folder.
     *
     * @param dataFolder the plugin's data folder (used for SQLite database file)
     * @param config     the plugin's configuration manager
     * @throws RuntimeException if the pool fails to initialize
     */
    public HikariConnectionPool(java.io.File dataFolder, ConfigManager config) {
        HikariConfig hikariConfig = new HikariConfig();

        String dbType = config.getDatabaseType().toUpperCase();

        switch (dbType) {
            case "MYSQL":
                hikariConfig.setJdbcUrl("jdbc:mysql://" + config.getHost() + ":" + config.getPort()
                        + "/" + config.getDatabaseName()
                        + "?useSSL=false&autoReconnect=true&useUnicode=true&characterEncoding=UTF-8");
                hikariConfig.setDriverClassName("com.mysql.cj.jdbc.Driver");
                hikariConfig.setUsername(config.getUsername());
                hikariConfig.setPassword(config.getPassword());
                break;

            case "MARIADB":
                hikariConfig.setJdbcUrl("jdbc:mariadb://" + config.getHost() + ":" + config.getPort()
                        + "/" + config.getDatabaseName());
                hikariConfig.setDriverClassName("org.mariadb.jdbc.Driver");
                hikariConfig.setUsername(config.getUsername());
                hikariConfig.setPassword(config.getPassword());
                break;

            case "POSTGRESQL":
                hikariConfig.setJdbcUrl("jdbc:postgresql://" + config.getHost() + ":" + config.getPort()
                        + "/" + config.getDatabaseName());
                hikariConfig.setDriverClassName("org.postgresql.Driver");
                hikariConfig.setUsername(config.getUsername());
                hikariConfig.setPassword(config.getPassword());
                break;

            case "SQLITE":
                java.io.File dbFile = new java.io.File(dataFolder != null ? dataFolder : new java.io.File("plugins/DzGems"), "dzgems.db");
                if (dbFile.getParentFile() != null && !dbFile.getParentFile().exists()) {
                    dbFile.getParentFile().mkdirs();
                }
                hikariConfig.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
                hikariConfig.setDriverClassName("org.sqlite.JDBC");
                hikariConfig.setMaximumPoolSize(1);
                break;

            default:
                throw new IllegalArgumentException("Unsupported database type: " + dbType);
        }

        // Pool configuration from config (only apply pool sizing for non-SQLite)
        if (!"SQLITE".equals(dbType)) {
            hikariConfig.setMaximumPoolSize(config.getMaxPoolSize());
            hikariConfig.setMinimumIdle(config.getMinIdle());
        }

        hikariConfig.setConnectionTimeout(config.getConnectionTimeout());
        hikariConfig.setIdleTimeout(config.getIdleTimeout());
        hikariConfig.setMaxLifetime(config.getMaxLifetime());

        // General pool settings
        hikariConfig.setPoolName("DzGems-HikariPool");
        hikariConfig.addDataSourceProperty("cachePrepStmts", "true");
        hikariConfig.addDataSourceProperty("prepStmtCacheSize", "250");
        hikariConfig.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");

        try {
            this.dataSource = new HikariDataSource(hikariConfig);
            LOGGER.info("[DzGems] HikariCP connection pool initialized (" + dbType + ")");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "[DzGems] Failed to initialize HikariCP connection pool!", e);
            throw new RuntimeException("Failed to initialize database connection pool", e);
        }
    }

    /**
     * Obtains a JDBC connection from the pool.
     * <p>
     * Callers <b>must</b> close the returned connection (preferably via try-with-resources)
     * to return it to the pool.
     * </p>
     *
     * @return a pooled {@link Connection}
     * @throws SQLException if a connection cannot be obtained
     */
    public Connection getConnection() throws SQLException {
        if (dataSource == null || dataSource.isClosed()) {
            throw new SQLException("HikariCP DataSource is not available or has been closed.");
        }
        return dataSource.getConnection();
    }

    /**
     * Closes the connection pool and releases all connections.
     */
    public void close() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            LOGGER.info("[DzGems] HikariCP connection pool closed.");
        }
    }

    /**
     * Checks whether the connection pool is active and not closed.
     *
     * @return {@code true} if the pool is running
     */
    public boolean isConnected() {
        return dataSource != null && !dataSource.isClosed();
    }
}
