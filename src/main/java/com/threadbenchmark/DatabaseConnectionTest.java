package com.threadbenchmark;

import com.threadbenchmark.config.DatabaseConfig;
import com.threadbenchmark.service.PostgreSQLQueryService;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
public class DatabaseConnectionTest {
    
    public static void main(String[] args) throws InterruptedException {
        log.info("=== PostgreSQL Database Connection Test ===\n");
        
        // Test basic connection
        testBasicConnection();
        
        // Test concurrent queries with platform threads
        log.info("\n=== Platform Threads Test ===");
        testConcurrentQueries("Platform Threads", 
                Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()),
                10, 50);
        
        // Test concurrent queries with virtual threads
        log.info("\n=== Virtual Threads Test ===");
        testConcurrentQueries("Virtual Threads", 
                Executors.newVirtualThreadPerTaskExecutor(),
                10, 50);
        
        // Close connection pool
        DatabaseConfig.closeDataSource();
        log.info("\n=== Test Complete ===");
    }
    
    private static void testBasicConnection() {
        log.info("Testing basic database connection...");
        
        try {
            // Test different query types
            PostgreSQLQueryService.QueryResult dualResult = PostgreSQLQueryService.executeDualQuery();
            log.info("DUAL query: {}", dualResult);
            
            PostgreSQLQueryService.QueryResult timeResult = PostgreSQLQueryService.executeCurrentTimeQuery();
            log.info("TIME query: {}", timeResult);
            
            PostgreSQLQueryService.QueryResult randomResult = PostgreSQLQueryService.executeRandomQuery();
            log.info("RANDOM query: {}", randomResult);
            
            PostgreSQLQueryService.QueryResult versionResult = PostgreSQLQueryService.executeVersionQuery();
            log.info("VERSION query: {}", versionResult);
            
            log.info("✅ Basic connection test passed!");
            
        } catch (Exception e) {
            log.error("❌ Basic connection test failed: {}", e.getMessage(), e);
            System.exit(1);
        }
    }
    
    private static void testConcurrentQueries(String testName, ExecutorService executor, 
                                            int batchCount, int queriesPerBatch) 
            throws InterruptedException {
        
        log.info("Running {} concurrent query test...", testName);
        log.info("Batches: {}, Queries per batch: {}", batchCount, queriesPerBatch);
        
        long startTime = System.currentTimeMillis();
        CountDownLatch latch = new CountDownLatch(batchCount);
        AtomicInteger completedBatches = new AtomicInteger(0);
        AtomicInteger totalQueries = new AtomicInteger(0);
        AtomicLong totalQueryTime = new AtomicLong(0);
        
        // Reset query counter
        PostgreSQLQueryService.resetQueryCount();
        
        for (int i = 0; i < batchCount; i++) {
            final int batchId = i + 1;
            executor.submit(() -> {
                try {
                    log.info("[{}] Starting batch {} on thread: {}", 
                                    testName, batchId, Thread.currentThread().getName());
                    
                    List<PostgreSQLQueryService.QueryResult> results = 
                        PostgreSQLQueryService.executeBatchDualQueries(queriesPerBatch);
                    
                    // Accumulate statistics
                    totalQueries.addAndGet(results.size());
                    long batchQueryTime = results.stream()
                            .mapToLong(PostgreSQLQueryService.QueryResult::getExecutionTimeMs)
                            .sum();
                    totalQueryTime.addAndGet(batchQueryTime);
                    
                    completedBatches.incrementAndGet();
                    
                    log.info("[{}] Completed batch {}: {} queries in {} ms", 
                                    testName, batchId, results.size(), batchQueryTime);
                    
                } catch (Exception e) {
                    log.error("[{}] Error in batch {}: {}", testName, batchId, e.getMessage(), e);
                } finally {
                    latch.countDown();
                }
            });
        }
        
        // Wait for all batches to complete
        latch.await();
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        
        long endTime = System.currentTimeMillis();
        long totalTime = endTime - startTime;
        
        // Print results
        log.info("\n{} Results:", testName);
        log.info("  Completed batches: {}/{}", completedBatches.get(), batchCount);
        log.info("  Total queries: {}", totalQueries.get());
        log.info("  Total time: {} ms", totalTime);
        log.info("  Average query time: {} ms", 
                         (double) totalQueryTime.get() / totalQueries.get());
        log.info("  Queries per second: {}", 
                         (double) totalQueries.get() / (totalTime / 1000.0));
        
        // Print connection pool stats
        DatabaseConfig.printPoolStats();
        PostgreSQLQueryService.printQueryStats();
    }
}
