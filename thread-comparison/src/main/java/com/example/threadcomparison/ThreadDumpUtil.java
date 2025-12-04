package com.example.threadcomparison;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class ThreadDumpUtil {
    
    private static final DateTimeFormatter TIMESTAMP_FORMAT = 
        DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    
    public static void createThreadDump(String prefix) {
        try {
            ThreadMXBean threadMxBean = ManagementFactory.getThreadMXBean();
            ThreadInfo[] threadInfos = threadMxBean.dumpAllThreads(true, true);
            
            String timestamp = LocalDateTime.now().format(TIMESTAMP_FORMAT);
            String fileName = String.format("thread-dump-%s-%s.txt", prefix, timestamp);
            
            StringBuilder sb = new StringBuilder();
            sb.append(String.format("Thread Dump %s at %s%n%n", prefix, LocalDateTime.now()));
            
            for (ThreadInfo threadInfo : threadInfos) {
                sb.append(threadInfo);
                sb.append("\n\n");
            }
            
            Files.writeString(
                Path.of(fileName),
                sb.toString(),
                StandardOpenOption.CREATE,
                StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING
            );
            
            System.out.println("Thread dump created: " + fileName);
            
        } catch (Exception e) {
            System.err.println("Failed to create thread dump: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    public static void printThreadStats() {
        ThreadMXBean threadMxBean = ManagementFactory.getThreadMXBean();
        System.out.println("\n=== Thread Statistics ===");
        System.out.println("Total threads: " + threadMxBean.getThreadCount());
        System.out.println("Peak threads: " + threadMxBean.getPeakThreadCount());
        System.out.println("Total started threads: " + threadMxBean.getTotalStartedThreadCount());
        System.out.println("Daemon threads: " + threadMxBean.getDaemonThreadCount());
        System.out.println("========================\n");
    }
}
