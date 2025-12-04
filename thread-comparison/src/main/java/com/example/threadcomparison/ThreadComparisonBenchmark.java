package com.example.threadcomparison;

import org.openjdk.jmh.annotations.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.IntStream;

@State(Scope.Benchmark)
@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Fork(value = 2)
@Warmup(iterations = 2, time = 1)
@Measurement(iterations = 3, time = 5)
public class ThreadComparisonBenchmark {
    
    @Param({"1000", "10000", "100000"})
    private int taskCount;
    
    @Param({"100", "1000"})
    private int workPerTask;
    
    private ExecutorService virtualThreadExecutor;
    private ExecutorService platformThreadExecutor;
    
    @Setup
    public void setup() {
        virtualThreadExecutor = Executors.newVirtualThreadPerTaskExecutor();
        platformThreadExecutor = Executors.newFixedThreadPool(Runtime.getRuntime().availableProcessors());
    }
    
    @TearDown
    public void tearDown() throws InterruptedException {
        virtualThreadExecutor.shutdown();
        platformThreadExecutor.shutdown();
        virtualThreadExecutor.awaitTermination(1, TimeUnit.MINUTES);
        platformThreadExecutor.awaitTermination(1, TimeUnit.MINUTES);
    }
    
    private void doWork(int iterations) {
        long result = 0;
        for (int i = 0; i < iterations; i++) {
            result += Math.sqrt(i) * Math.sin(i) * Math.cos(i);
        }
        // Prevent optimization
        if (result < 0) {
            System.out.println("This should never happen");
        }
    }
    
    @Benchmark
    public void virtualThreads() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(taskCount);
        for (int i = 0; i < taskCount; i++) {
            virtualThreadExecutor.submit(() -> {
                try {
                    doWork(workPerTask);
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
    }
    
    @Benchmark
    public void platformThreads() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(taskCount);
        for (int i = 0; i < taskCount; i++) {
            platformThreadExecutor.submit(() -> {
                try {
                    doWork(workPerTask);
                } finally {
                    latch.countDown();
                }
            });
        }
        latch.await();
    }
    
    @Benchmark
    public void virtualThreadsStream() {
        IntStream.range(0, taskCount)
            .parallel()
            .forEach(i -> {
                try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                    executor.submit(() -> doWork(workPerTask)).get();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
    }
    
    @Benchmark
    public void platformThreadsStream() {
        IntStream.range(0, taskCount)
            .parallel()
            .forEach(i -> {
                try (var executor = Executors.newFixedThreadPool(1)) {
                    executor.submit(() -> doWork(workPerTask)).get();
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
    }
}
