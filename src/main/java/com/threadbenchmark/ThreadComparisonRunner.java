package com.threadbenchmark;

import com.threadbenchmark.service.TradeCSVProcessor;
import com.threadbenchmark.service.TradeMetadataService;
import com.threadbenchmark.util.CSVDataGenerator;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Slf4j
public class ThreadComparisonRunner {
    
    public static void main(String[] args) throws IOException, InterruptedException {
        log.info("=== Thread Comparison Runner ===");
        
        // Generate test data
        generateTestData();
        
        // Run CSV processing comparison
        log.info("=== CSV Processing Comparison ===");
        runCSVProcessingComparison();
        
        // Run database query comparison
        log.info("=== Database Query Comparison ===");
        runDatabaseQueryComparison();
        
        // Run mixed workload comparison
        log.info("=== Mixed Workload Comparison ===");
        runMixedWorkloadComparison();
        
        log.info("=== Comparison Complete ===");
    }
    
    private static void generateTestData() throws IOException {
        String dataDir = "trade-data";
        if (!Files.exists(Paths.get(dataDir))) {
            log.info("Generating test CSV files...");
            CSVDataGenerator.generateCSVFiles(dataDir, 10, 1000);
            log.info("Generated 10 CSV files with 1000 trades each");
        } else {
            log.info("Using existing test data");
        }
        
        log.info("Database contains {} trade metadata records", TradeMetadataService.getDatabaseSize());
    }
    
    private static void runCSVProcessingComparison() throws IOException, InterruptedException {
        List<Path> csvFiles = Files.list(Paths.get("trade-data"))
                .filter(path -> path.toString().endsWith(".csv"))
                .limit(10)
                .collect(Collectors.toList());
        
        Map<String, BigDecimal> marketPrices = TradeCSVProcessor.getMarketPrices();
        
        // Test with platform threads
        long platformTime = testCSVProcessing("Platform Threads", 
                Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()), 
                csvFiles, marketPrices);
        
        // Test with virtual threads
        long virtualTime = testCSVProcessing("Virtual Threads", 
                Executors.newVirtualThreadPerTaskExecutor(), 
                csvFiles, marketPrices);
        
        log.info("CSV Processing Results:");
        log.info("Platform Threads: {} ms", platformTime);
        log.info("Virtual Threads:  {} ms", virtualTime);
        log.info("Virtual threads are {}x {}", 
                         (double) platformTime / virtualTime,
                         virtualTime < platformTime ? "faster" : "slower");
    }
    
    private static long testCSVProcessing(String testName, ExecutorService executor, 
                                        List<Path> csvFiles, Map<String, BigDecimal> marketPrices) 
            throws InterruptedException {
        
        log.info("Running {} CSV processing...", testName);
        long startTime = System.currentTimeMillis();
        
        CountDownLatch latch = new CountDownLatch(csvFiles.size());
        AtomicInteger processedFiles = new AtomicInteger(0);
        AtomicInteger totalTrades = new AtomicInteger(0);
        
        for (Path csvFile : csvFiles) {
            executor.submit(() -> {
                try {
                    TradeCSVProcessor.ProcessingResult result = 
                        TradeCSVProcessor.processTradeFile(csvFile, marketPrices);
                    
                    processedFiles.incrementAndGet();
                    totalTrades.addAndGet(result.getTradesProcessed());
                    
                } catch (Exception e) {
                    log.error("Error processing {}: {}", csvFile, e.getMessage(), e);
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await();
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        log.info("{} completed: {} files, {} trades in {} ms", 
                         testName, processedFiles.get(), totalTrades.get(), duration);
        
        return duration;
    }
    
    private static void runDatabaseQueryComparison() throws InterruptedException {
        int queriesPerBatch = 100;
        int batchCount = 10;
        
        // Test with platform threads
        long platformTime = testDatabaseQueries("Platform Threads", 
                Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()), 
                queriesPerBatch, batchCount);
        
        // Test with virtual threads
        long virtualTime = testDatabaseQueries("Virtual Threads", 
                Executors.newVirtualThreadPerTaskExecutor(), 
                queriesPerBatch, batchCount);
        
        log.info("Database Query Results:");
        log.info("Platform Threads: {} ms", platformTime);
        log.info("Virtual Threads:  {} ms", virtualTime);
        log.info("Virtual threads are {}x {}", 
                         (double) platformTime / virtualTime,
                         virtualTime < platformTime ? "faster" : "slower");
    }
    
    private static long testDatabaseQueries(String testName, ExecutorService executor, 
                                          int queriesPerBatch, int batchCount) 
            throws InterruptedException {
        
        log.info("Running {} database queries...", testName);
        long startTime = System.currentTimeMillis();
        
        CountDownLatch latch = new CountDownLatch(batchCount);
        AtomicInteger totalQueries = new AtomicInteger(0);
        AtomicLong totalQueryTime = new AtomicLong(0);
        
        for (int i = 0; i < batchCount; i++) {
            executor.submit(() -> {
                try {
                    List<String> tradeIds = TradeMetadataService.getRandomTradeIds(queriesPerBatch);
                    List<TradeMetadataService.QueryResult> results = 
                        TradeMetadataService.queryMultipleTradeMetadata(tradeIds);
                    
                    totalQueries.addAndGet(results.size());
                    totalQueryTime.addAndGet(results.stream()
                            .mapToLong(TradeMetadataService.QueryResult::getQueryTimeMs)
                            .sum());
                    
                } catch (Exception e) {
                    log.error("Error in database queries: {}", e.getMessage(), e);
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await();
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        log.info("{} completed: {} queries in {} ms (avg query time: {} ms)", 
                         testName, totalQueries.get(), duration, 
                         (double) totalQueryTime.get() / totalQueries.get());
        
        return duration;
    }
    
    private static void runMixedWorkloadComparison() throws IOException, InterruptedException {
        List<Path> csvFiles = Files.list(Paths.get("trade-data"))
                .filter(path -> path.toString().endsWith(".csv"))
                .limit(5)
                .collect(Collectors.toList());
        
        Map<String, BigDecimal> marketPrices = TradeCSVProcessor.getMarketPrices();
        
        // Test with platform threads
        long platformTime = testMixedWorkload("Platform Threads", 
                Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors()), 
                csvFiles, marketPrices);
        
        // Test with virtual threads
        long virtualTime = testMixedWorkload("Virtual Threads", 
                Executors.newVirtualThreadPerTaskExecutor(), 
                csvFiles, marketPrices);
        
        log.info("Mixed Workload Results:");
        log.info("Platform Threads: {} ms", platformTime);
        log.info("Virtual Threads:  {} ms", virtualTime);
        log.info("Virtual threads are {}x {}", 
                         (double) platformTime / virtualTime,
                         virtualTime < platformTime ? "faster" : "slower");
    }
    
    private static long testMixedWorkload(String testName, ExecutorService executor, 
                                        List<Path> csvFiles, Map<String, BigDecimal> marketPrices) 
            throws InterruptedException {
        
        log.info("Running {} mixed workload...", testName);
        long startTime = System.currentTimeMillis();
        
        int totalTasks = csvFiles.size() + 5; // CSV files + DB query batches
        CountDownLatch latch = new CountDownLatch(totalTasks);
        AtomicInteger completedTasks = new AtomicInteger(0);
        
        // Submit CSV processing tasks
        for (Path csvFile : csvFiles) {
            executor.submit(() -> {
                try {
                    TradeCSVProcessor.processTradeFile(csvFile, marketPrices);
                    completedTasks.incrementAndGet();
                } catch (Exception e) {
                    log.error("Error processing {}: {}", csvFile, e.getMessage(), e);
                } finally {
                    latch.countDown();
                }
            });
        }
        
        // Submit database query tasks
        for (int i = 0; i < 5; i++) {
            executor.submit(() -> {
                try {
                    List<String> tradeIds = TradeMetadataService.getRandomTradeIds(50);
                    TradeMetadataService.queryMultipleTradeMetadata(tradeIds);
                    completedTasks.incrementAndGet();
                } catch (Exception e) {
                    log.error("Error in database queries: {}", e.getMessage(), e);
                } finally {
                    latch.countDown();
                }
            });
        }
        
        latch.await();
        executor.shutdown();
        executor.awaitTermination(30, TimeUnit.SECONDS);
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        log.info("{} completed: {} tasks in {} ms", 
                         testName, completedTasks.get(), duration);
        
        return duration;
    }
}
