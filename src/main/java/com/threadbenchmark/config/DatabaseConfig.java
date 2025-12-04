package com.threadbenchmark.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import lombok.extern.slf4j.Slf4j;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

@Slf4j
public class DatabaseConfig {
    
    private static final Properties properties = new Properties();
    private static HikariDataSource dataSource;
    
    static {
        loadProperties();
        initializeDataSource();
    }
    
    private static void loadProperties() {
        try (InputStream input = DatabaseConfig.class.getClassLoader()
                .getResourceAsStream("application.properties")) {
            
            if (input == null) {
                throw new RuntimeException("Unable to find application.properties");
            }
            
            properties.load(input);
            log.info("Database configuration loaded successfully");
            
        } catch (IOException e) {
            throw new RuntimeException("Failed to load database configuration", e);
        }
    }
    
    private static void initializeDataSource() {
        try {
            HikariConfig config = new HikariConfig();
            
            // Basic connection settings
            config.setJdbcUrl(properties.getProperty("db.url"));
            config.setUsername(properties.getProperty("db.username"));
            config.setPassword(properties.getProperty("db.password"));
            config.setDriverClassName(properties.getProperty("db.driver"));
            
            // Connection pool settings
            config.setMaximumPoolSize(Integer.parseInt(
                properties.getProperty("db.pool.maximumPoolSize", "20")));
            config.setMinimumIdle(Integer.parseInt(
                properties.getProperty("db.pool.minimumIdle", "5")));
            config.setConnectionTimeout(Long.parseLong(
                properties.getProperty("db.pool.connectionTimeout", "30000")));
            config.setIdleTimeout(Long.parseLong(
                properties.getProperty("db.pool.idleTimeout", "600000")));
            config.setMaxLifetime(Long.parseLong(
                properties.getProperty("db.pool.maxLifetime", "1800000")));
            config.setLeakDetectionThreshold(Long.parseLong(
                properties.getProperty("db.pool.leakDetectionThreshold", "60000")));
            
            // Pool name for monitoring
            config.setPoolName("ThreadBenchmarkPool");
            
            // Additional settings for better performance
            config.addDataSourceProperty("cachePrepStmts", "true");
            config.addDataSourceProperty("prepStmtCacheSize", "250");
            config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
            config.addDataSourceProperty("useServerPrepStmts", "true");
            
            dataSource = new HikariDataSource(config);
            
            log.info("Database connection pool initialized successfully");
            log.info("Pool configuration:");
            log.info("  URL: {}", config.getJdbcUrl());
            log.info("  Max Pool Size: {}", config.getMaximumPoolSize());
            log.info("  Min Idle: {}", config.getMinimumIdle());
            
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize database connection pool", e);
        }
    }
    
    public static DataSource getDataSource() {
        return dataSource;
    }
    
    public static String getProperty(String key) {
        return properties.getProperty(key);
    }
    
    public static String getProperty(String key, String defaultValue) {
        return properties.getProperty(key, defaultValue);
    }
    
    public static int getQueryTimeout() {
        return Integer.parseInt(properties.getProperty("db.query.timeout", "5000"));
    }
    
    public static int getBatchSize() {
        return Integer.parseInt(properties.getProperty("db.query.batch.size", "100"));
    }
    
    public static void closeDataSource() {
        if (dataSource != null && !dataSource.isClosed()) {
            dataSource.close();
            log.info("Database connection pool closed");
        }
    }
    
    public static void close() {
        closeDataSource();
    }
    
    public static void resetPool() {
        closeDataSource();
        dataSource = null;
        log.info("Connection pool reset - will reinitialize on next use");
    }
    
    public static void printPoolStats() {
        if (dataSource != null) {
            log.info("=== Connection Pool Statistics ===");
            log.info("Active connections: {}", dataSource.getHikariPoolMXBean().getActiveConnections());
            log.info("Idle connections: {}", dataSource.getHikariPoolMXBean().getIdleConnections());
            log.info("Total connections: {}", dataSource.getHikariPoolMXBean().getTotalConnections());
            log.info("Threads awaiting connection: {}", dataSource.getHikariPoolMXBean().getThreadsAwaitingConnection());
            log.info("===================================");
        }
    }
}
