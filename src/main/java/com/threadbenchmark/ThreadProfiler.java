package com.threadbenchmark;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

import com.threadbenchmark.workload.ComplexCalculation;
import com.threadbenchmark.workload.ContentionSimulator;
import com.threadbenchmark.workload.DataGenerator;

@Slf4j
public class ThreadProfiler {

    private static final ThreadMXBean THREAD_MX_BEAN = ManagementFactory.getThreadMXBean();
    
    // Enable CPU time measurement if supported
    static {
        if (THREAD_MX_BEAN.isThreadCpuTimeSupported()) {
            THREAD_MX_BEAN.setThreadCpuTimeEnabled(true);
        }
        if (THREAD_MX_BEAN.isThreadContentionMonitoringSupported()) {
            THREAD_MX_BEAN.setThreadContentionMonitoringEnabled(true);
        }
    }

    // Configuration
    private static final int DATA_SIZE_GB = 2;  // Total data size (larger for longer run)
    private static final int FILE_COUNT = 8;     // Number of data files
    private static final int CONTENTION_ITERATIONS = 5000;  // More iterations
    private static final int THREAD_COUNT = Runtime.getRuntime().availableProcessors() * 2;
    private static final int THREAD_DUMP_INTERVAL_SECONDS = 60;  // Dump every minute
    
    // Runtime configuration (can be overridden by args)
    private static int runDurationMinutes = 15;
    private static boolean runPlatform = true;
    private static boolean runVirtual = true;

    // Thread mode enum
    enum ThreadMode { BOTH, PLATFORM, VIRTUAL }

    public static void main(String[] args) throws Exception {
        // Parse command line arguments
        ThreadMode mode = parseArgs(args);
        runPlatform = (mode == ThreadMode.BOTH || mode == ThreadMode.PLATFORM);
        runVirtual = (mode == ThreadMode.BOTH || mode == ThreadMode.VIRTUAL);
        
        String modeStr = switch (mode) {
            case PLATFORM -> "PLATFORM THREADS ONLY";
            case VIRTUAL -> "VIRTUAL THREADS ONLY";
            case BOTH -> "PLATFORM vs VIRTUAL (comparison)";
        };
        
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.println("║     THREAD PROFILER - Extended Run with Thread Dumps                 ║");
        System.out.printf("║     Mode: %-58s ║%n", modeStr);
        System.out.printf("║     Duration: %d minutes | Thread dumps every %ds                        ║%n", 
                runDurationMinutes, THREAD_DUMP_INTERVAL_SECONDS);
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
        
        // Check/generate data files
        ensureDataFilesExist();
        
        List<Path> dataFiles = getDataFiles();
        System.out.printf("%n📁 Data files: %d files (%.2f GB total)%n", 
                dataFiles.size(), DataGenerator.getTotalDataSizeGB());
        System.out.printf("🔧 Thread count: %d (platform) vs unlimited (virtual)%n", THREAD_COUNT);
        System.out.printf("🔒 Contention iterations: %d per thread%n", CONTENTION_ITERATIONS);
        System.out.printf("⏱️  Target duration: %d minutes%n", runDurationMinutes);
        System.out.printf("🎯 Mode: %s%n%n", modeStr);

        // Start thread dump scheduler
        startThreadDumpScheduler();
        
        // Capture initial thread dump
        captureThreadDump();
        
        Instant globalStart = Instant.now();
        int iteration = 0;
        
        // Run continuous workload for the specified duration
        while (Duration.between(globalStart, Instant.now()).toMinutes() < runDurationMinutes) {
            iteration++;
            long elapsedMinutes = Duration.between(globalStart, Instant.now()).toMinutes();
            long remainingMinutes = runDurationMinutes - elapsedMinutes;
            
            System.out.println();
            System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
            System.out.printf("║  ITERATION %d | Elapsed: %d min | Remaining: %d min                   ║%n", 
                    iteration, elapsedMinutes, remainingMinutes);
            System.out.println("╚══════════════════════════════════════════════════════════════════════╝");

            // ═══════════════════════════════════════════════════════════════
            // BENCHMARK 1: Complex Calculation with Large I/O
            // ═══════════════════════════════════════════════════════════════
            System.out.println();
            System.out.println("═══════════════════════════════════════════════════════════════════════");
            System.out.println("  BENCHMARK 1: Complex Calculation + Large File I/O");
            System.out.println("═══════════════════════════════════════════════════════════════════════");
            
            ProfileResult platformCalc = null;
            ProfileResult virtualCalc = null;
            
            if (runPlatform) {
                ComplexCalculation.clearSharedState();
                platformCalc = profileComplexCalculation(
                        Executors.newFixedThreadPool(THREAD_COUNT), "Platform", dataFiles);
                Thread.sleep(2000);
            }
            
            if (runVirtual) {
                ComplexCalculation.clearSharedState();
                virtualCalc = profileComplexCalculation(
                        Executors.newVirtualThreadPerTaskExecutor(), "Virtual", dataFiles);
            }
            
            if (runPlatform && runVirtual) {
                printComparisonTable("Complex Calculation + I/O", platformCalc, virtualCalc);
            }

            // ═══════════════════════════════════════════════════════════════
            // BENCHMARK 2: Lock Contention Scenarios
            // ═══════════════════════════════════════════════════════════════
            System.out.println();
            System.out.println("═══════════════════════════════════════════════════════════════════════");
            System.out.println("  BENCHMARK 2: Lock Contention & Thread Synchronization");
            System.out.println("═══════════════════════════════════════════════════════════════════════");
            
            Thread.sleep(2000);
            
            ProfileResult platformContention = null;
            ProfileResult virtualContention = null;
            
            if (runPlatform) {
                platformContention = profileContention(
                        Executors.newFixedThreadPool(THREAD_COUNT), "Platform");
                Thread.sleep(2000);
            }
            
            if (runVirtual) {
                virtualContention = profileContention(
                        Executors.newVirtualThreadPerTaskExecutor(), "Virtual");
            }
            
            if (runPlatform && runVirtual) {
                printComparisonTable("Lock Contention", platformContention, virtualContention);
                printFinalSummary(platformCalc, virtualCalc, platformContention, virtualContention);
            } else {
                // Single mode summary
                printSingleModeSummary(mode, platformCalc, virtualCalc, platformContention, virtualContention);
            }
        }
        
        // Stop thread dump scheduler
        stopThreadDumpScheduler();
        
        // Final thread dump
        captureThreadDump();
        
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.printf("║                    %d-MINUTE RUN COMPLETE                            ║%n", runDurationMinutes);
        System.out.printf("║  Mode: %-60s ║%n", modeStr);
        System.out.printf("║  Total iterations: %-48d ║%n", iteration);
        System.out.printf("║  Total time: %-52.1f ║%n", 
                Duration.between(globalStart, Instant.now()).toSeconds() / 60.0);
        System.out.printf("║  Thread dumps captured: %-43d ║%n", threadDumpCounter.get());
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
    }
    
    private static ThreadMode parseArgs(String[] args) {
        ThreadMode mode = ThreadMode.BOTH;
        
        for (int i = 0; i < args.length; i++) {
            String arg = args[i].toLowerCase();
            
            switch (arg) {
                case "--platform", "-p" -> mode = ThreadMode.PLATFORM;
                case "--virtual", "-v" -> mode = ThreadMode.VIRTUAL;
                case "--both", "-b" -> mode = ThreadMode.BOTH;
                case "--duration", "-d" -> {
                    if (i + 1 < args.length) {
                        try {
                            runDurationMinutes = Integer.parseInt(args[++i]);
                        } catch (NumberFormatException e) {
                            System.err.println("Invalid duration: " + args[i] + ", using default: 15 minutes");
                        }
                    }
                }
                case "--help", "-h" -> {
                    printUsage();
                    System.exit(0);
                }
                default -> {
                    if (arg.startsWith("-")) {
                        System.err.println("Unknown option: " + arg);
                        printUsage();
                        System.exit(1);
                    }
                }
            }
        }
        
        return mode;
    }
    
    private static void printUsage() {
        System.out.println();
        System.out.println("Usage: java -jar thread-benchmark.jar [OPTIONS]");
        System.out.println();
        System.out.println("Options:");
        System.out.println("  --platform, -p     Run only with PLATFORM threads");
        System.out.println("  --virtual, -v      Run only with VIRTUAL threads");
        System.out.println("  --both, -b         Run both and compare (default)");
        System.out.println("  --duration, -d N   Set run duration to N minutes (default: 15)");
        System.out.println("  --help, -h         Show this help message");
        System.out.println();
        System.out.println("Examples:");
        System.out.println("  java -Xmx4g -jar thread-benchmark.jar --platform");
        System.out.println("  java -Xmx4g -jar thread-benchmark.jar --virtual -d 5");
        System.out.println("  java -Xmx4g -jar thread-benchmark.jar --both --duration 30");
        System.out.println();
    }
    
    private static void printSingleModeSummary(ThreadMode mode, 
            ProfileResult platformCalc, ProfileResult virtualCalc,
            ProfileResult platformContention, ProfileResult virtualContention) {
        
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.printf("║  %s THREADS - ITERATION SUMMARY                          ║%n", 
                mode == ThreadMode.PLATFORM ? "PLATFORM" : "VIRTUAL");
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
        
        ProfileResult calc = (mode == ThreadMode.PLATFORM) ? platformCalc : virtualCalc;
        ProfileResult cont = (mode == ThreadMode.PLATFORM) ? platformContention : virtualContention;
        
        if (calc != null) {
            System.out.println();
            System.out.println("📊 COMPLEX CALCULATION + I/O:");
            System.out.printf("   • Wall time: %d ms%n", calc.totalWallTimeMs);
            System.out.printf("   • CPU utilization: %.1f%%%n", calc.cpuUtilization);
            System.out.printf("   • Lock wait time: %d ms%n", calc.totalLockWaitTimeMs);
            if (calc.totalBytesProcessed > 0) {
                double mb = calc.totalBytesProcessed / (1024.0 * 1024.0);
                double throughput = mb / (calc.totalWallTimeMs / 1000.0);
                System.out.printf("   • Throughput: %.1f MB/s%n", throughput);
            }
        }
        
        if (cont != null) {
            System.out.println();
            System.out.println("🔒 LOCK CONTENTION:");
            System.out.printf("   • Wall time: %d ms%n", cont.totalWallTimeMs);
            System.out.printf("   • Avg blocked time: %.1f ms%n", cont.avgBlockedTimeMs);
            System.out.printf("   • Contention events: %d%n", cont.totalContentionEvents);
        }
        
        System.out.println();
    }

    private static void ensureDataFilesExist() throws IOException {
        double existingSize = DataGenerator.getTotalDataSizeGB();
        if (existingSize < DATA_SIZE_GB * 0.9) {
            System.out.println("\n⏳ Generating test data files...");
            DataGenerator.generateDataFiles(DATA_SIZE_GB, FILE_COUNT);
        } else {
            System.out.printf("✓ Using existing data files (%.2f GB)%n", existingSize);
        }
    }

    private static List<Path> getDataFiles() throws IOException {
        Path dataDir = DataGenerator.getDataDir();
        if (!Files.exists(dataDir)) return List.of();
        
        try (Stream<Path> paths = Files.list(dataDir)) {
            return paths.filter(p -> p.toString().endsWith(".bin")).toList();
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // THREAD DUMP FUNCTIONALITY
    // ═══════════════════════════════════════════════════════════════════════
    private static final AtomicLong threadDumpCounter = new AtomicLong(0);
    private static ScheduledExecutorService threadDumpScheduler;
    
    private static void startThreadDumpScheduler() {
        threadDumpScheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "ThreadDumpScheduler");
            t.setDaemon(true);
            return t;
        });
        
        threadDumpScheduler.scheduleAtFixedRate(() -> {
            try {
                captureThreadDump();
            } catch (Exception e) {
                log.error("Failed to capture thread dump: {}", e.getMessage());
            }
        }, THREAD_DUMP_INTERVAL_SECONDS, THREAD_DUMP_INTERVAL_SECONDS, TimeUnit.SECONDS);
        
        log.info("Thread dump scheduler started - capturing every {} seconds", THREAD_DUMP_INTERVAL_SECONDS);
    }
    
    private static void stopThreadDumpScheduler() {
        if (threadDumpScheduler != null) {
            threadDumpScheduler.shutdown();
            try {
                threadDumpScheduler.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
    
    private static void captureThreadDump() {
        long dumpNumber = threadDumpCounter.incrementAndGet();
        
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.printf("║  THREAD DUMP #%d @ %s%n", dumpNumber, 
                java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")));
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        
        ThreadInfo[] threadInfos = THREAD_MX_BEAN.dumpAllThreads(true, true);
        
        // Count threads by state
        Map<Thread.State, List<ThreadInfo>> byState = new java.util.HashMap<>();
        for (Thread.State state : Thread.State.values()) {
            byState.put(state, new ArrayList<>());
        }
        
        int workerThreads = 0;
        for (ThreadInfo info : threadInfos) {
            String name = info.getThreadName();
            if (name.contains("pool") || name.contains("virtual") || 
                name.contains("ForkJoinPool") || name.contains("worker")) {
                byState.get(info.getThreadState()).add(info);
                workerThreads++;
            }
        }
        
        System.out.printf("║  Total JVM Threads: %d | Worker Threads: %d%n", threadInfos.length, workerThreads);
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        System.out.println("║  STATE DISTRIBUTION:                                                 ║");
        
        for (Thread.State state : Thread.State.values()) {
            List<ThreadInfo> threads = byState.get(state);
            if (!threads.isEmpty()) {
                double pct = (threads.size() * 100.0) / workerThreads;
                System.out.printf("║    %-15s: %4d threads (%5.1f%%)%n", state, threads.size(), pct);
            }
        }
        
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        System.out.println("║  BLOCKED THREADS (waiting for locks):                                ║");
        
        List<ThreadInfo> blockedThreads = byState.get(Thread.State.BLOCKED);
        if (blockedThreads.isEmpty()) {
            System.out.println("║    (none)                                                            ║");
        } else {
            for (ThreadInfo info : blockedThreads) {
                System.out.printf("║    • %s%n", truncate(info.getThreadName(), 60));
                if (info.getLockName() != null) {
                    System.out.printf("║      waiting for: %s%n", truncate(info.getLockName(), 50));
                }
                if (info.getLockOwnerName() != null) {
                    System.out.printf("║      held by: %s%n", truncate(info.getLockOwnerName(), 50));
                }
            }
        }
        
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        System.out.println("║  WAITING THREADS (top 5 with stack traces):                          ║");
        
        List<ThreadInfo> waitingThreads = new ArrayList<>();
        waitingThreads.addAll(byState.get(Thread.State.WAITING));
        waitingThreads.addAll(byState.get(Thread.State.TIMED_WAITING));
        
        int shown = 0;
        for (ThreadInfo info : waitingThreads) {
            if (shown >= 5) break;
            shown++;
            
            System.out.printf("║  [%d] %s (%s)%n", shown, 
                    truncate(info.getThreadName(), 45), info.getThreadState());
            
            StackTraceElement[] stack = info.getStackTrace();
            int depth = Math.min(3, stack.length);
            for (int i = 0; i < depth; i++) {
                System.out.printf("║      at %s%n", truncate(stack[i].toString(), 55));
            }
            if (stack.length > depth) {
                System.out.printf("║      ... %d more frames%n", stack.length - depth);
            }
        }
        
        if (waitingThreads.isEmpty()) {
            System.out.println("║    (none)                                                            ║");
        }
        
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        System.out.println("║  RUNNABLE THREADS (actively executing):                              ║");
        
        List<ThreadInfo> runnableThreads = byState.get(Thread.State.RUNNABLE);
        shown = 0;
        for (ThreadInfo info : runnableThreads) {
            if (shown >= 5) break;
            shown++;
            
            System.out.printf("║  [%d] %s%n", shown, truncate(info.getThreadName(), 55));
            
            StackTraceElement[] stack = info.getStackTrace();
            if (stack.length > 0) {
                System.out.printf("║      at %s%n", truncate(stack[0].toString(), 55));
            }
        }
        
        if (runnableThreads.size() > 5) {
            System.out.printf("║    ... and %d more runnable threads%n", runnableThreads.size() - 5);
        }
        
        if (runnableThreads.isEmpty()) {
            System.out.println("║    (none)                                                            ║");
        }
        
        // Memory stats
        Runtime runtime = Runtime.getRuntime();
        long usedMB = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
        long maxMB = runtime.maxMemory() / (1024 * 1024);
        
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        System.out.printf("║  MEMORY: %d MB used / %d MB max (%.1f%%)%n", 
                usedMB, maxMB, (usedMB * 100.0) / maxMB);
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
        System.out.println();
    }
    
    private static String truncate(String s, int maxLen) {
        if (s == null) return "";
        return s.length() <= maxLen ? s : s.substring(0, maxLen - 3) + "...";
    }

    // ═══════════════════════════════════════════════════════════════════════
    // BENCHMARK 1: Complex Calculation with File I/O
    // ═══════════════════════════════════════════════════════════════════════
    private static ProfileResult profileComplexCalculation(ExecutorService executor, 
            String threadType, List<Path> dataFiles) throws Exception {
        
        System.out.printf("%n▶ Running %s Threads...%n", threadType);
        
        List<ThreadMetrics> allMetrics = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(dataFiles.size());
        AtomicLong totalBytesProcessed = new AtomicLong(0);
        AtomicLong totalComputeTime = new AtomicLong(0);
        AtomicLong totalLockWaitTime = new AtomicLong(0);
        
        Map<Thread.State, AtomicLong> stateAccumulator = new ConcurrentHashMap<>();
        for (Thread.State state : Thread.State.values()) {
            stateAccumulator.put(state, new AtomicLong(0));
        }
        
        ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor();
        AtomicLong sampleCount = new AtomicLong(0);
        
        Instant start = Instant.now();
        long startCpu = getProcessCpuTime();
        
        sampler.scheduleAtFixedRate(() -> {
            sampleThreadStates(stateAccumulator, threadType);
            sampleCount.incrementAndGet();
        }, 0, 50, TimeUnit.MILLISECONDS);

        // Submit file processing tasks
        for (Path dataFile : dataFiles) {
            executor.submit(() -> {
                ThreadMetrics metrics = new ThreadMetrics();
                metrics.threadName = Thread.currentThread().toString();
                metrics.isVirtual = Thread.currentThread().isVirtual();
                metrics.startTime = Instant.now();
                
                long threadId = Thread.currentThread().threadId();
                long cpuStart = THREAD_MX_BEAN.getThreadCpuTime(threadId);
                
                try {
                    ComplexCalculation.CalculationResult calcResult = 
                            ComplexCalculation.processDataFile(dataFile);
                    
                    totalBytesProcessed.addAndGet(calcResult.bytesProcessed);
                    totalComputeTime.addAndGet(calcResult.computeTimeNanos);
                    totalLockWaitTime.addAndGet(calcResult.lockWaitTimeNanos);
                    
                    metrics.bytesProcessed = calcResult.bytesProcessed;
                    metrics.lockWaitTimeNanos = calcResult.lockWaitTimeNanos;
                    metrics.lockAcquisitions = calcResult.lockAcquisitions;
                    
                    System.out.printf("  ✓ %s: %.1f MB @ %.1f MB/s (thread: %s)%n",
                            dataFile.getFileName(),
                            calcResult.bytesProcessed / (1024.0 * 1024.0),
                            calcResult.getThroughputMBps(),
                            metrics.isVirtual ? "virtual" : "platform");
                    
                } catch (Exception e) {
                    log.error("Failed to process {}: {}", dataFile, e.getMessage());
                } finally {
                    metrics.endTime = Instant.now();
                    metrics.cpuTimeNanos = THREAD_MX_BEAN.getThreadCpuTime(threadId) - cpuStart;
                    
                    ThreadInfo info = THREAD_MX_BEAN.getThreadInfo(threadId);
                    if (info != null) {
                        metrics.blockedTimeMs = info.getBlockedTime();
                        metrics.waitedTimeMs = info.getWaitedTime();
                        metrics.blockedCount = info.getBlockedCount();
                        metrics.waitedCount = info.getWaitedCount();
                    }
                    
                    allMetrics.add(metrics);
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.MINUTES);
        
        Instant end = Instant.now();
        long endCpu = getProcessCpuTime();
        
        sampler.shutdown();
        sampler.awaitTermination(1, TimeUnit.SECONDS);
        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);

        ProfileResult result = new ProfileResult();
        result.threadType = threadType;
        result.totalWallTimeMs = Duration.between(start, end).toMillis();
        result.totalProcessCpuTimeMs = (endCpu - startCpu) / 1_000_000;
        result.totalBytesProcessed = totalBytesProcessed.get();
        result.totalComputeTimeMs = totalComputeTime.get() / 1_000_000;
        result.totalLockWaitTimeMs = totalLockWaitTime.get() / 1_000_000;
        result.threadMetrics = allMetrics;
        result.stateDistribution = stateAccumulator;
        result.sampleCount = sampleCount.get();
        result.calculateAggregates();
        
        printDetailedResults(result);
        return result;
    }

    // ═══════════════════════════════════════════════════════════════════════
    // BENCHMARK 2: Lock Contention
    // ═══════════════════════════════════════════════════════════════════════
    private static ProfileResult profileContention(ExecutorService executor, 
            String threadType) throws Exception {
        
        System.out.printf("%n▶ Running %s Threads...%n", threadType);
        
        ContentionSimulator simulator = new ContentionSimulator(THREAD_COUNT);
        List<ThreadMetrics> allMetrics = new CopyOnWriteArrayList<>();
        CountDownLatch latch = new CountDownLatch(THREAD_COUNT);
        
        Map<Thread.State, AtomicLong> stateAccumulator = new ConcurrentHashMap<>();
        for (Thread.State state : Thread.State.values()) {
            stateAccumulator.put(state, new AtomicLong(0));
        }
        
        ScheduledExecutorService sampler = Executors.newSingleThreadScheduledExecutor();
        AtomicLong sampleCount = new AtomicLong(0);
        
        Instant start = Instant.now();
        long startCpu = getProcessCpuTime();
        
        sampler.scheduleAtFixedRate(() -> {
            sampleThreadStates(stateAccumulator, threadType);
            sampleCount.incrementAndGet();
        }, 0, 10, TimeUnit.MILLISECONDS);

        // Submit contention tasks
        for (int i = 0; i < THREAD_COUNT; i++) {
            final int taskId = i;
            executor.submit(() -> {
                ThreadMetrics metrics = new ThreadMetrics();
                metrics.threadName = Thread.currentThread().toString();
                metrics.isVirtual = Thread.currentThread().isVirtual();
                metrics.startTime = Instant.now();
                
                long threadId = Thread.currentThread().threadId();
                long cpuStart = THREAD_MX_BEAN.getThreadCpuTime(threadId);
                
                try {
                    ContentionSimulator.ContentionResult contResult = 
                            simulator.runMixedContention(CONTENTION_ITERATIONS);
                    
                    metrics.lockWaitTimeNanos = contResult.lockWaitTimeNanos;
                    metrics.lockAcquisitions = contResult.lockAcquisitions;
                    metrics.contentionEvents = contResult.contentionEvents;
                    
                } catch (Exception e) {
                    log.error("Contention task {} failed: {}", taskId, e.getMessage());
                } finally {
                    metrics.endTime = Instant.now();
                    metrics.cpuTimeNanos = THREAD_MX_BEAN.getThreadCpuTime(threadId) - cpuStart;
                    
                    ThreadInfo info = THREAD_MX_BEAN.getThreadInfo(threadId);
                    if (info != null) {
                        metrics.blockedTimeMs = info.getBlockedTime();
                        metrics.waitedTimeMs = info.getWaitedTime();
                        metrics.blockedCount = info.getBlockedCount();
                        metrics.waitedCount = info.getWaitedCount();
                    }
                    
                    allMetrics.add(metrics);
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.MINUTES);
        
        Instant end = Instant.now();
        long endCpu = getProcessCpuTime();
        
        sampler.shutdown();
        sampler.awaitTermination(1, TimeUnit.SECONDS);
        executor.shutdown();
        executor.awaitTermination(1, TimeUnit.MINUTES);

        ProfileResult result = new ProfileResult();
        result.threadType = threadType;
        result.totalWallTimeMs = Duration.between(start, end).toMillis();
        result.totalProcessCpuTimeMs = (endCpu - startCpu) / 1_000_000;
        result.totalLockWaitTimeMs = simulator.getTotalLockWaitNanos() / 1_000_000;
        result.totalLockAcquisitions = simulator.getTotalLockAcquisitions();
        result.totalContentionEvents = simulator.getTotalContentionEvents();
        result.threadMetrics = allMetrics;
        result.stateDistribution = stateAccumulator;
        result.sampleCount = sampleCount.get();
        result.calculateAggregates();
        
        printDetailedResults(result);
        return result;
    }

    private static void sampleThreadStates(Map<Thread.State, AtomicLong> accumulator, String threadType) {
        ThreadInfo[] infos = THREAD_MX_BEAN.dumpAllThreads(false, false);
        for (ThreadInfo info : infos) {
            String name = info.getThreadName();
            // Filter to only our worker threads
            if (name.contains("pool") || name.contains("virtual") || 
                name.contains("ForkJoinPool") || name.contains("worker")) {
                accumulator.get(info.getThreadState()).incrementAndGet();
            }
        }
    }

    private static long getProcessCpuTime() {
        try {
            var osMXBean = ManagementFactory.getOperatingSystemMXBean();
            if (osMXBean instanceof com.sun.management.OperatingSystemMXBean sunBean) {
                return sunBean.getProcessCpuTime();
            }
        } catch (Exception e) {
            // Ignore
        }
        return 0;
    }

    private static void printDetailedResults(ProfileResult result) {
        System.out.println();
        System.out.println("┌───────────────────────────────────────────────────────────────────┐");
        System.out.printf("│ %s THREADS - DETAILED METRICS                                    │%n", result.threadType.toUpperCase());
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        System.out.printf("│ Total Wall Time:          %10d ms                              │%n", result.totalWallTimeMs);
        System.out.printf("│ Process CPU Time:         %10d ms                              │%n", result.totalProcessCpuTimeMs);
        System.out.printf("│ CPU Utilization:          %10.1f %%                              │%n", result.cpuUtilization);
        
        if (result.totalBytesProcessed > 0) {
            double mb = result.totalBytesProcessed / (1024.0 * 1024.0);
            double throughput = mb / (result.totalWallTimeMs / 1000.0);
            System.out.printf("│ Data Processed:           %10.1f MB                             │%n", mb);
            System.out.printf("│ I/O Throughput:           %10.1f MB/s                           │%n", throughput);
        }
        
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        System.out.println("│ THREAD TIME BREAKDOWN                                             │");
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        System.out.printf("│ Avg CPU Time/Thread:      %10.2f ms                              │%n", result.avgCpuTimeMs);
        System.out.printf("│ Avg Blocked Time:         %10.2f ms                              │%n", result.avgBlockedTimeMs);
        System.out.printf("│ Avg Waited Time:          %10.2f ms                              │%n", result.avgWaitedTimeMs);
        System.out.printf("│ Avg Active Time:          %10.2f ms                              │%n", result.avgActiveTimeMs);
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        System.out.println("│ SYNCHRONIZATION METRICS                                           │");
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        System.out.printf("│ Total Lock Wait Time:     %10d ms                              │%n", result.totalLockWaitTimeMs);
        System.out.printf("│ Total Blocked Count:      %10d                                 │%n", result.totalBlockedCount);
        System.out.printf("│ Total Waited Count:       %10d                                 │%n", result.totalWaitedCount);
        if (result.totalContentionEvents > 0) {
            System.out.printf("│ Contention Events:        %10d                                 │%n", result.totalContentionEvents);
        }
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        System.out.printf("│ THREAD STATE DISTRIBUTION (sampled %d times)                     │%n", result.sampleCount);
        System.out.println("├───────────────────────────────────────────────────────────────────┤");
        
        long totalSamples = result.stateDistribution.values().stream()
                .mapToLong(AtomicLong::get).sum();
        
        if (totalSamples > 0) {
            for (Thread.State state : Thread.State.values()) {
                long count = result.stateDistribution.get(state).get();
                double pct = (count * 100.0) / totalSamples;
                if (count > 0) {
                    System.out.printf("│   %-12s: %8d samples (%5.1f%%)                             │%n", 
                            state, count, pct);
                }
            }
        }
        System.out.println("└───────────────────────────────────────────────────────────────────┘");
    }

    private static void printComparisonTable(String title, ProfileResult platform, ProfileResult virtual) {
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.printf("║  %s - COMPARISON%n", title.toUpperCase());
        System.out.println("╠══════════════════════════════════════════════════════════════════════╣");
        System.out.println("║ Metric                    │   Platform   │    Virtual   │   Winner   ║");
        System.out.println("╠═══════════════════════════╪══════════════╪══════════════╪════════════╣");
        
        printComparisonRow("Wall Time (ms)", platform.totalWallTimeMs, virtual.totalWallTimeMs, true);
        printComparisonRow("CPU Time (ms)", platform.totalProcessCpuTimeMs, virtual.totalProcessCpuTimeMs, true);
        printComparisonRow("CPU Utilization (%)", platform.cpuUtilization, virtual.cpuUtilization, false);
        
        if (platform.totalBytesProcessed > 0) {
            double platformMB = platform.totalBytesProcessed / (1024.0 * 1024.0);
            double virtualMB = virtual.totalBytesProcessed / (1024.0 * 1024.0);
            double platformThroughput = platformMB / (platform.totalWallTimeMs / 1000.0);
            double virtualThroughput = virtualMB / (virtual.totalWallTimeMs / 1000.0);
            printComparisonRow("Throughput (MB/s)", platformThroughput, virtualThroughput, false);
        }
        
        printComparisonRow("Avg Blocked Time (ms)", platform.avgBlockedTimeMs, virtual.avgBlockedTimeMs, true);
        printComparisonRow("Avg Waited Time (ms)", platform.avgWaitedTimeMs, virtual.avgWaitedTimeMs, true);
        printComparisonRow("Total Lock Wait (ms)", platform.totalLockWaitTimeMs, virtual.totalLockWaitTimeMs, true);
        printComparisonRow("Blocked Count", platform.totalBlockedCount, virtual.totalBlockedCount, true);
        printComparisonRow("Waited Count", platform.totalWaitedCount, virtual.totalWaitedCount, true);
        
        if (platform.totalContentionEvents > 0) {
            printComparisonRow("Contention Events", platform.totalContentionEvents, virtual.totalContentionEvents, true);
        }
        
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
    }

    private static void printFinalSummary(ProfileResult platformCalc, ProfileResult virtualCalc,
                                           ProfileResult platformCont, ProfileResult virtualCont) {
        System.out.println();
        System.out.println("╔══════════════════════════════════════════════════════════════════════╗");
        System.out.println("║                         FINAL SUMMARY                                ║");
        System.out.println("╚══════════════════════════════════════════════════════════════════════╝");
        
        double calcSpeedup = (double) platformCalc.totalWallTimeMs / virtualCalc.totalWallTimeMs;
        double contSpeedup = (double) platformCont.totalWallTimeMs / virtualCont.totalWallTimeMs;
        
        System.out.println();
        System.out.println("📊 COMPLEX CALCULATION + I/O:");
        System.out.printf("   • Virtual threads: %.2fx %s%n", 
                calcSpeedup, calcSpeedup > 1 ? "FASTER ✓" : "slower");
        System.out.printf("   • CPU utilization: Platform %.1f%% vs Virtual %.1f%%%n",
                platformCalc.cpuUtilization, virtualCalc.cpuUtilization);
        System.out.printf("   • Lock wait time: Platform %d ms vs Virtual %d ms%n",
                platformCalc.totalLockWaitTimeMs, virtualCalc.totalLockWaitTimeMs);
        
        System.out.println();
        System.out.println("🔒 LOCK CONTENTION:");
        System.out.printf("   • Virtual threads: %.2fx %s%n", 
                contSpeedup, contSpeedup > 1 ? "FASTER ✓" : "slower");
        System.out.printf("   • Blocked time: Platform %.1f ms vs Virtual %.1f ms%n",
                platformCont.avgBlockedTimeMs, virtualCont.avgBlockedTimeMs);
        System.out.printf("   • Contention events: Platform %d vs Virtual %d%n",
                platformCont.totalContentionEvents, virtualCont.totalContentionEvents);
        
        System.out.println();
        System.out.println("═══════════════════════════════════════════════════════════════════════");
        String winner = (calcSpeedup + contSpeedup) / 2 > 1 ? "VIRTUAL THREADS" : "PLATFORM THREADS";
        System.out.printf("  OVERALL WINNER: %s%n", winner);
        System.out.println("═══════════════════════════════════════════════════════════════════════");
    }

    private static void printComparisonRow(String metric, double platform, double virtual, boolean lowerIsBetter) {
        String winner;
        if (Math.abs(platform - virtual) < 0.01) {
            winner = "TIE";
        } else if ((lowerIsBetter && platform < virtual) || (!lowerIsBetter && platform > virtual)) {
            winner = "Platform";
        } else {
            winner = "Virtual";
        }
        System.out.printf("║ %-23s │ %11.1f │ %11.1f │ %-6s ║%n", metric, platform, virtual, winner);
    }

    private static void printComparisonRow(String metric, long platform, long virtual, boolean lowerIsBetter) {
        printComparisonRow(metric, (double) platform, (double) virtual, lowerIsBetter);
    }

    // Data classes
    static class ThreadMetrics {
        String threadName;
        boolean isVirtual;
        Instant startTime;
        Instant endTime;
        long cpuTimeNanos;
        long userTimeNanos;
        long blockedTimeMs;
        long waitedTimeMs;
        long blockedCount;
        long waitedCount;
        long bytesProcessed;
        long lockWaitTimeNanos;
        int lockAcquisitions;
        int contentionEvents;
        
        long getWallTimeMs() {
            return Duration.between(startTime, endTime).toMillis();
        }
    }

    static class ProfileResult {
        String threadType;
        long totalWallTimeMs;
        long totalProcessCpuTimeMs;
        long totalBytesProcessed;
        long totalComputeTimeMs;
        long totalLockWaitTimeMs;
        int totalLockAcquisitions;
        int totalContentionEvents;
        List<ThreadMetrics> threadMetrics;
        Map<Thread.State, AtomicLong> stateDistribution;
        long sampleCount;
        
        // Calculated
        double cpuUtilization;
        double avgCpuTimeMs;
        double avgUserTimeMs;
        double avgBlockedTimeMs;
        double avgWaitedTimeMs;
        double avgActiveTimeMs;
        long totalBlockedCount;
        long totalWaitedCount;
        
        void calculateAggregates() {
            if (threadMetrics == null || threadMetrics.isEmpty()) return;
            
            cpuUtilization = totalWallTimeMs > 0 ? 
                    (totalProcessCpuTimeMs * 100.0) / totalWallTimeMs : 0;
            
            avgCpuTimeMs = threadMetrics.stream()
                    .mapToLong(m -> m.cpuTimeNanos).average().orElse(0) / 1_000_000.0;
            avgUserTimeMs = threadMetrics.stream()
                    .mapToLong(m -> m.userTimeNanos).average().orElse(0) / 1_000_000.0;
            avgBlockedTimeMs = threadMetrics.stream()
                    .mapToLong(m -> m.blockedTimeMs).average().orElse(0);
            avgWaitedTimeMs = threadMetrics.stream()
                    .mapToLong(m -> m.waitedTimeMs).average().orElse(0);
            avgActiveTimeMs = threadMetrics.stream()
                    .mapToLong(ThreadMetrics::getWallTimeMs).average().orElse(0);
            
            totalBlockedCount = threadMetrics.stream().mapToLong(m -> m.blockedCount).sum();
            totalWaitedCount = threadMetrics.stream().mapToLong(m -> m.waitedCount).sum();
        }
    }
}
