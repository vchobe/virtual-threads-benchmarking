package com.threadbenchmark.service;

import com.threadbenchmark.config.DatabaseConfig;
import lombok.extern.slf4j.Slf4j;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
public class PostgreSQLQueryService {
    
    private static final Random RANDOM = new Random();
    private static final AtomicLong queryCounter = new AtomicLong(0);
    
    // PostgreSQL equivalent of Oracle's "SELECT * FROM dual"
    private static final String DUAL_QUERY = "SELECT 1 as result";
    
    // Additional test queries
    private static final String CURRENT_TIME_QUERY = "SELECT NOW() as current_time";
    private static final String RANDOM_QUERY = "SELECT RANDOM() as random_value";
    private static final String VERSION_QUERY = "SELECT VERSION() as db_version";
    
    public static class QueryResult {
        private final long queryId;
        private final String queryType;
        private final Object result;
        private final long executionTimeMs;
        private final LocalDateTime timestamp;
        private final String threadName;
        
        public QueryResult(long queryId, String queryType, Object result, 
                          long executionTimeMs, String threadName) {
            this.queryId = queryId;
            this.queryType = queryType;
            this.result = result;
            this.executionTimeMs = executionTimeMs;
            this.timestamp = LocalDateTime.now();
            this.threadName = threadName;
        }
        
        // Getters
        public long getQueryId() { return queryId; }
        public String getQueryType() { return queryType; }
        public Object getResult() { return result; }
        public long getExecutionTimeMs() { return executionTimeMs; }
        public LocalDateTime getTimestamp() { return timestamp; }
        public String getThreadName() { return threadName; }
        
        @Override
        public String toString() {
            return String.format("QueryResult{id=%d, type='%s', result=%s, time=%dms, thread='%s'}",
                               queryId, queryType, result, executionTimeMs, threadName);
        }
    }
    
    public static QueryResult executeDualQuery() {
        return executeQuery(DUAL_QUERY, "DUAL");
    }
    
    public static QueryResult executeCurrentTimeQuery() {
        return executeQuery(CURRENT_TIME_QUERY, "CURRENT_TIME");
    }
    
    public static QueryResult executeRandomQuery() {
        return executeQuery(RANDOM_QUERY, "RANDOM");
    }
    
    public static QueryResult executeVersionQuery() {
        return executeQuery(VERSION_QUERY, "VERSION");
    }
    
    public static QueryResult executeRandomQueryType() {
        String[] queries = {DUAL_QUERY, CURRENT_TIME_QUERY, RANDOM_QUERY, VERSION_QUERY};
        String[] types = {"DUAL", "CURRENT_TIME", "RANDOM", "VERSION"};
        
        int index = RANDOM.nextInt(queries.length);
        return executeQuery(queries[index], types[index]);
    }
    
    private static QueryResult executeQuery(String sql, String queryType) {
        long queryId = queryCounter.incrementAndGet();
        String threadName = Thread.currentThread().getName();
        long startTime = System.currentTimeMillis();
        
        try (Connection connection = DatabaseConfig.getDataSource().getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            
            // Set query timeout
            statement.setQueryTimeout(DatabaseConfig.getQueryTimeout() / 1000);
            
            try (ResultSet resultSet = statement.executeQuery()) {
                Object result = null;
                if (resultSet.next()) {
                    // Get the first column value
                    result = resultSet.getObject(1);
                }
                
                long endTime = System.currentTimeMillis();
                return new QueryResult(queryId, queryType, result, 
                                     endTime - startTime, threadName);
            }
            
        } catch (SQLException e) {
            long endTime = System.currentTimeMillis();
            log.error("Query failed [ID: {}, Type: {}, Thread: {}]: {}", 
                            queryId, queryType, threadName, e.getMessage(), e);
            
            return new QueryResult(queryId, queryType, "ERROR: " + e.getMessage(), 
                                 endTime - startTime, threadName);
        }
    }
    
    public static List<QueryResult> executeBatchQueries(int batchSize) {
        List<QueryResult> results = new ArrayList<>();
        
        for (int i = 0; i < batchSize; i++) {
            results.add(executeRandomQueryType());
        }
        
        return results;
    }
    
    public static List<QueryResult> executeBatchDualQueries(int batchSize) {
        List<QueryResult> results = new ArrayList<>();
        
        for (int i = 0; i < batchSize; i++) {
            results.add(executeDualQuery());
        }
        
        return results;
    }
    
    public static boolean testConnection() {
        try {
            QueryResult result = executeDualQuery();
            log.info("Database connection test successful: {}", result);
            return true;
        } catch (Exception e) {
            log.error("Database connection test failed: {}", e.getMessage(), e);
            return false;
        }
    }
    
    public static void printQueryStats() {
        log.info("=== Query Statistics ===");
        log.info("Total queries executed: {}", queryCounter.get());
        DatabaseConfig.printPoolStats();
    }
    
    public static long getQueryCount() {
        return queryCounter.get();
    }
    
    public static void resetQueryCount() {
        queryCounter.set(0);
    }
}
