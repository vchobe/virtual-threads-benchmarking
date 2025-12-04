package com.threadbenchmark;

import lombok.extern.slf4j.Slf4j;

import java.io.FileWriter;
import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
public class ThreadDumpAnalyzer {
    
    private static final DateTimeFormatter TIMESTAMP_FORMAT = 
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    private static final String DUMP_DIR = "thread-dumps";
    
    private final Map<String, Integer> threadStats = new ConcurrentHashMap<>();
    
    public void analyzeThreadDump() {
        try {
            Files.createDirectories(Paths.get(DUMP_DIR));
            String timestamp = LocalDateTime.now().format(TIMESTAMP_FORMAT);
            String fileName = String.format("%s/thread_dump_%s.txt", DUMP_DIR, timestamp);
            
            try (FileWriter writer = new FileWriter(fileName)) {
                ThreadMXBean threadMxBean = ManagementFactory.getThreadMXBean();
                ThreadInfo[] threadInfos = threadMxBean.dumpAllThreads(true, true);
                
                writer.write("=== Thread Dump Analysis ===\n");
                writer.write("Timestamp: " + LocalDateTime.now() + "\n");
                writer.write("Total threads: " + threadInfos.length + "\n\n");
                
                for (ThreadInfo threadInfo : threadInfos) {
                    String threadState = threadInfo.getThreadState().toString();
                    threadStats.merge(threadState, 1, Integer::sum);
                    
                    writer.write(String.format("Thread: %s (ID: %d, State: %s)%n",
                            threadInfo.getThreadName(),
                            threadInfo.getThreadId(),
                            threadState));
                    
                    for (StackTraceElement ste : threadInfo.getStackTrace()) {
                        writer.write("    at " + ste.toString() + "\n");
                    }
                    writer.write("\n");
                }
                
                // Write summary
                writer.write("\n=== Thread State Summary ===\n");
                for (Map.Entry<String, Integer> entry : threadStats.entrySet()) {
                    writer.write(String.format("%-15s: %d%n", entry.getKey(), entry.getValue()));
                }
            }
            
            log.info("Thread dump written to: {}", fileName);
            
        } catch (IOException e) {
            log.error("Failed to write thread dump: {}", e.getMessage(), e);
        }
    }
    
    public static void printMemoryStats() {
        Runtime runtime = Runtime.getRuntime();
        long maxMemory = runtime.maxMemory();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        
        log.info("=== Memory Usage ===");
        log.info("Max Memory: {} MB", maxMemory / (1024 * 1024));
        log.info("Total Memory: {} MB", totalMemory / (1024 * 1024));
        log.info("Used Memory: {} MB", usedMemory / (1024 * 1024));
        log.info("Free Memory: {} MB", freeMemory / (1024 * 1024));
    }
}
