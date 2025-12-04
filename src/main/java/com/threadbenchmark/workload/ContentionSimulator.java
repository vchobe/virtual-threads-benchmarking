package com.threadbenchmark.workload;

import lombok.extern.slf4j.Slf4j;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.*;

/**
 * Simulates various thread contention scenarios to stress-test
 * platform vs virtual threads under lock pressure.
 */
@Slf4j
public class ContentionSimulator {

    // Different lock types for various contention patterns
    private final ReentrantLock exclusiveLock = new ReentrantLock(true); // fair lock
    private final ReentrantReadWriteLock rwLock = new ReentrantReadWriteLock(true);
    private final Semaphore semaphore;
    private final CyclicBarrier barrier;
    private final CountDownLatch phaseLatch;
    
    // Shared mutable state
    private final AtomicLong sharedCounter = new AtomicLong(0);
    private final AtomicInteger activeWorkers = new AtomicInteger(0);
    private volatile double sharedValue = 0;
    private final double[] sharedArray;
    
    // Metrics
    private final AtomicLong totalLockWaitNanos = new AtomicLong(0);
    private final AtomicLong totalLockHoldNanos = new AtomicLong(0);
    private final AtomicInteger lockAcquisitions = new AtomicInteger(0);
    private final AtomicInteger contentionEvents = new AtomicInteger(0);

    public ContentionSimulator(int concurrency) {
        this.semaphore = new Semaphore(concurrency / 2, true); // Half permits = contention
        this.barrier = new CyclicBarrier(concurrency);
        this.phaseLatch = new CountDownLatch(concurrency);
        this.sharedArray = new double[10000];
    }

    /**
     * Scenario 1: Heavy exclusive lock contention
     * All threads compete for a single lock, do work, release.
     */
    public ContentionResult runExclusiveLockContention(int iterations) {
        long startTime = System.nanoTime();
        long lockWaitTime = 0;
        long lockHoldTime = 0;
        int acquired = 0;
        int contended = 0;

        for (int i = 0; i < iterations; i++) {
            long waitStart = System.nanoTime();
            
            // Try to acquire - track if we had to wait
            boolean wasContended = !exclusiveLock.tryLock();
            if (wasContended) {
                exclusiveLock.lock();
                contended++;
            }
            
            lockWaitTime += System.nanoTime() - waitStart;
            acquired++;
            
            try {
                long holdStart = System.nanoTime();
                
                // Critical section: modify shared state
                sharedCounter.incrementAndGet();
                sharedValue = Math.sin(sharedValue + i) * Math.cos(i);
                
                // Some computation while holding lock
                double sum = 0;
                for (int j = 0; j < 100; j++) {
                    sharedArray[j % sharedArray.length] += Math.random();
                    sum += sharedArray[j % sharedArray.length];
                }
                sharedValue += sum / 100;
                
                lockHoldTime += System.nanoTime() - holdStart;
            } finally {
                exclusiveLock.unlock();
            }
            
            // Brief work outside lock
            doNonCriticalWork(10);
        }

        updateMetrics(lockWaitTime, lockHoldTime, acquired, contended);
        
        return new ContentionResult(
                "ExclusiveLock",
                Thread.currentThread().getName(),
                Thread.currentThread().isVirtual(),
                System.nanoTime() - startTime,
                lockWaitTime,
                lockHoldTime,
                acquired,
                contended,
                iterations
        );
    }

    /**
     * Scenario 2: Read-write lock with mixed access patterns
     * Simulates cache-like access: many reads, occasional writes.
     */
    public ContentionResult runReadWriteContention(int iterations) {
        long startTime = System.nanoTime();
        long lockWaitTime = 0;
        long lockHoldTime = 0;
        int acquired = 0;
        int contended = 0;

        for (int i = 0; i < iterations; i++) {
            boolean isWrite = (i % 10 == 0); // 10% writes
            
            long waitStart = System.nanoTime();
            Lock lock = isWrite ? rwLock.writeLock() : rwLock.readLock();
            
            boolean wasContended = !lock.tryLock();
            if (wasContended) {
                lock.lock();
                contended++;
            }
            
            lockWaitTime += System.nanoTime() - waitStart;
            acquired++;
            
            try {
                long holdStart = System.nanoTime();
                
                if (isWrite) {
                    // Write: modify shared array
                    for (int j = 0; j < 1000; j++) {
                        sharedArray[(i + j) % sharedArray.length] = Math.random() * i;
                    }
                    sharedCounter.incrementAndGet();
                } else {
                    // Read: compute over shared array
                    double sum = 0;
                    for (int j = 0; j < 1000; j++) {
                        sum += sharedArray[(i + j) % sharedArray.length];
                    }
                    // Use result to prevent optimization
                    if (sum == Double.NEGATIVE_INFINITY) {
                        log.debug("Impossible");
                    }
                }
                
                lockHoldTime += System.nanoTime() - holdStart;
            } finally {
                lock.unlock();
            }
        }

        updateMetrics(lockWaitTime, lockHoldTime, acquired, contended);
        
        return new ContentionResult(
                "ReadWriteLock",
                Thread.currentThread().getName(),
                Thread.currentThread().isVirtual(),
                System.nanoTime() - startTime,
                lockWaitTime,
                lockHoldTime,
                acquired,
                contended,
                iterations
        );
    }

    /**
     * Scenario 3: Semaphore-based resource pool contention
     * Simulates connection pool or resource pool access.
     */
    public ContentionResult runSemaphoreContention(int iterations) {
        long startTime = System.nanoTime();
        long lockWaitTime = 0;
        long lockHoldTime = 0;
        int acquired = 0;
        int contended = 0;

        for (int i = 0; i < iterations; i++) {
            long waitStart = System.nanoTime();
            
            boolean wasContended = !semaphore.tryAcquire();
            if (wasContended) {
                try {
                    semaphore.acquire();
                    contended++;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            
            lockWaitTime += System.nanoTime() - waitStart;
            acquired++;
            
            try {
                long holdStart = System.nanoTime();
                activeWorkers.incrementAndGet();
                
                // Simulate resource usage (like DB connection)
                Thread.sleep(1); // I/O simulation
                
                // Some computation
                double result = 0;
                for (int j = 0; j < 500; j++) {
                    result += Math.sqrt(j) * Math.log(j + 1);
                }
                sharedValue += result;
                
                activeWorkers.decrementAndGet();
                lockHoldTime += System.nanoTime() - holdStart;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            } finally {
                semaphore.release();
            }
        }

        updateMetrics(lockWaitTime, lockHoldTime, acquired, contended);
        
        return new ContentionResult(
                "Semaphore",
                Thread.currentThread().getName(),
                Thread.currentThread().isVirtual(),
                System.nanoTime() - startTime,
                lockWaitTime,
                lockHoldTime,
                acquired,
                contended,
                iterations
        );
    }

    /**
     * Scenario 4: Condition variable wait/signal pattern
     * Producer-consumer style synchronization.
     */
    public ContentionResult runConditionWaitContention(int iterations) {
        long startTime = System.nanoTime();
        long waitTime = 0;
        int waits = 0;

        Condition condition = exclusiveLock.newCondition();
        
        for (int i = 0; i < iterations; i++) {
            exclusiveLock.lock();
            try {
                long waitStart = System.nanoTime();
                
                // Wait with timeout (simulates waiting for condition)
                try {
                    condition.await(1, TimeUnit.MICROSECONDS);
                    waits++;
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                
                waitTime += System.nanoTime() - waitStart;
                
                // Signal others
                condition.signalAll();
                
                // Do some work
                sharedCounter.incrementAndGet();
            } finally {
                exclusiveLock.unlock();
            }
        }

        updateMetrics(waitTime, 0, waits, waits);
        
        return new ContentionResult(
                "ConditionWait",
                Thread.currentThread().getName(),
                Thread.currentThread().isVirtual(),
                System.nanoTime() - startTime,
                waitTime,
                0,
                waits,
                waits,
                iterations
        );
    }

    /**
     * Combined scenario: Mix of all contention types
     */
    public ContentionResult runMixedContention(int iterations) {
        long startTime = System.nanoTime();
        long totalWait = 0;
        long totalHold = 0;
        int totalAcquired = 0;
        int totalContended = 0;

        int perScenario = iterations / 4;
        
        ContentionResult r1 = runExclusiveLockContention(perScenario);
        ContentionResult r2 = runReadWriteContention(perScenario);
        ContentionResult r3 = runSemaphoreContention(perScenario);
        ContentionResult r4 = runConditionWaitContention(perScenario);

        totalWait = r1.lockWaitTimeNanos + r2.lockWaitTimeNanos + r3.lockWaitTimeNanos + r4.lockWaitTimeNanos;
        totalHold = r1.lockHoldTimeNanos + r2.lockHoldTimeNanos + r3.lockHoldTimeNanos + r4.lockHoldTimeNanos;
        totalAcquired = r1.lockAcquisitions + r2.lockAcquisitions + r3.lockAcquisitions + r4.lockAcquisitions;
        totalContended = r1.contentionEvents + r2.contentionEvents + r3.contentionEvents + r4.contentionEvents;

        return new ContentionResult(
                "Mixed",
                Thread.currentThread().getName(),
                Thread.currentThread().isVirtual(),
                System.nanoTime() - startTime,
                totalWait,
                totalHold,
                totalAcquired,
                totalContended,
                iterations
        );
    }

    private void doNonCriticalWork(int complexity) {
        double result = 0;
        for (int i = 0; i < complexity; i++) {
            result += Math.sin(i) * Math.cos(i);
        }
        // Prevent optimization
        if (result == Double.NEGATIVE_INFINITY) {
            log.debug("Impossible");
        }
    }

    private void updateMetrics(long waitNanos, long holdNanos, int acquired, int contended) {
        totalLockWaitNanos.addAndGet(waitNanos);
        totalLockHoldNanos.addAndGet(holdNanos);
        lockAcquisitions.addAndGet(acquired);
        contentionEvents.addAndGet(contended);
    }

    public void resetMetrics() {
        totalLockWaitNanos.set(0);
        totalLockHoldNanos.set(0);
        lockAcquisitions.set(0);
        contentionEvents.set(0);
        sharedCounter.set(0);
        sharedValue = 0;
    }

    public long getTotalLockWaitNanos() {
        return totalLockWaitNanos.get();
    }

    public long getTotalLockHoldNanos() {
        return totalLockHoldNanos.get();
    }

    public int getTotalLockAcquisitions() {
        return lockAcquisitions.get();
    }

    public int getTotalContentionEvents() {
        return contentionEvents.get();
    }

    /**
     * Result container for contention scenarios
     */
    public static class ContentionResult {
        public final String scenario;
        public final String threadName;
        public final boolean isVirtual;
        public final long totalTimeNanos;
        public final long lockWaitTimeNanos;
        public final long lockHoldTimeNanos;
        public final int lockAcquisitions;
        public final int contentionEvents;
        public final int iterations;

        public ContentionResult(String scenario, String threadName, boolean isVirtual,
                                 long totalTimeNanos, long lockWaitTimeNanos, long lockHoldTimeNanos,
                                 int lockAcquisitions, int contentionEvents, int iterations) {
            this.scenario = scenario;
            this.threadName = threadName;
            this.isVirtual = isVirtual;
            this.totalTimeNanos = totalTimeNanos;
            this.lockWaitTimeNanos = lockWaitTimeNanos;
            this.lockHoldTimeNanos = lockHoldTimeNanos;
            this.lockAcquisitions = lockAcquisitions;
            this.contentionEvents = contentionEvents;
            this.iterations = iterations;
        }

        public double getContentionRate() {
            return lockAcquisitions > 0 ? (contentionEvents * 100.0) / lockAcquisitions : 0;
        }

        public double getLockWaitMs() {
            return lockWaitTimeNanos / 1_000_000.0;
        }

        public double getLockHoldMs() {
            return lockHoldTimeNanos / 1_000_000.0;
        }

        public double getTotalTimeMs() {
            return totalTimeNanos / 1_000_000.0;
        }
    }
}
