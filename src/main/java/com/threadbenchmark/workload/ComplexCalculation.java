package com.threadbenchmark.workload;

import lombok.extern.slf4j.Slf4j;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

/**
 * CPU-intensive calculations with I/O and synchronization.
 * Simulates real-world scenarios with:
 * - Heavy computation (matrix operations, statistical analysis)
 * - Large data reads from disk
 * - Thread contention via locks
 */
@Slf4j
public class ComplexCalculation {

    private static final int BUFFER_SIZE = 4 * 1024 * 1024; // 4MB read buffer
    
    // Shared resources that require synchronization
    private static final ReentrantReadWriteLock resultLock = new ReentrantReadWriteLock();
    private static final Lock globalLock = new ReentrantLock();
    private static final List<CalculationResult> sharedResults = new ArrayList<>();
    private static volatile double globalChecksum = 0;

    /**
     * Process a data file with complex calculations.
     * Includes: file I/O, matrix operations, statistical analysis, and lock contention.
     */
    public static CalculationResult processDataFile(Path dataFile) throws IOException {
        String threadName = Thread.currentThread().getName();
        long startTime = System.nanoTime();
        
        // Metrics tracking
        long bytesRead = 0;
        long computeTimeNanos = 0;
        long lockWaitTimeNanos = 0;
        int lockAcquisitions = 0;

        double sum = 0;
        double sumSquares = 0;
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;
        long count = 0;
        
        // Matrix for complex operations
        double[][] matrix = new double[64][64];
        int matrixOps = 0;

        byte[] buffer = new byte[BUFFER_SIZE];
        
        try (BufferedInputStream in = new BufferedInputStream(
                Files.newInputStream(dataFile), BUFFER_SIZE)) {
            
            int read;
            while ((read = in.read(buffer)) != -1) {
                bytesRead += read;
                
                long computeStart = System.nanoTime();
                
                // Parse doubles from binary data and compute statistics
                for (int i = 0; i + 8 <= read; i += 8) {
                    long bits = ((long) (buffer[i] & 0xFF) << 56)
                            | ((long) (buffer[i + 1] & 0xFF) << 48)
                            | ((long) (buffer[i + 2] & 0xFF) << 40)
                            | ((long) (buffer[i + 3] & 0xFF) << 32)
                            | ((long) (buffer[i + 4] & 0xFF) << 24)
                            | ((long) (buffer[i + 5] & 0xFF) << 16)
                            | ((long) (buffer[i + 6] & 0xFF) << 8)
                            | (buffer[i + 7] & 0xFF);
                    
                    double value = Double.longBitsToDouble(bits);
                    
                    // Statistical accumulation
                    sum += value;
                    sumSquares += value * value;
                    min = Math.min(min, value);
                    max = Math.max(max, value);
                    count++;
                    
                    // Fill matrix for complex operations
                    int row = (int) (count % 64);
                    int col = (int) ((count / 64) % 64);
                    matrix[row][col] = value;
                    
                    // Perform matrix operations periodically
                    if (count % 4096 == 0) {
                        performMatrixOperations(matrix);
                        matrixOps++;
                    }
                }
                
                computeTimeNanos += System.nanoTime() - computeStart;
                
                // Periodically update shared state (introduces lock contention)
                if (bytesRead % (32 * 1024 * 1024) == 0) {
                    long lockStart = System.nanoTime();
                    
                    globalLock.lock();
                    try {
                        lockAcquisitions++;
                        // Simulate work while holding lock
                        globalChecksum += sum / count;
                        Thread.sleep(1); // Small delay to increase contention
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    } finally {
                        globalLock.unlock();
                    }
                    
                    lockWaitTimeNanos += System.nanoTime() - lockStart;
                }
            }
        }

        // Final complex calculations
        long computeStart = System.nanoTime();
        double mean = sum / count;
        double variance = (sumSquares / count) - (mean * mean);
        double stdDev = Math.sqrt(variance);
        
        // Additional CPU-intensive work: eigenvalue approximation
        double eigenApprox = approximateMaxEigenvalue(matrix, 100);
        computeTimeNanos += System.nanoTime() - computeStart;

        // Store result with write lock
        CalculationResult result = new CalculationResult(
                dataFile.getFileName().toString(),
                threadName,
                Thread.currentThread().isVirtual(),
                bytesRead,
                count,
                mean,
                stdDev,
                min,
                max,
                eigenApprox,
                matrixOps,
                System.nanoTime() - startTime,
                computeTimeNanos,
                lockWaitTimeNanos,
                lockAcquisitions
        );

        // Write to shared results (contention point)
        long lockStart = System.nanoTime();
        resultLock.writeLock().lock();
        try {
            sharedResults.add(result);
        } finally {
            resultLock.writeLock().unlock();
        }
        result.lockWaitTimeNanos += System.nanoTime() - lockStart;
        result.lockAcquisitions++;

        return result;
    }

    /**
     * Matrix multiplication - O(n³) complexity for CPU stress
     */
    private static void performMatrixOperations(double[][] matrix) {
        int n = matrix.length;
        double[][] result = new double[n][n];
        
        // Matrix multiply with self (squared)
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                double sum = 0;
                for (int k = 0; k < n; k++) {
                    sum += matrix[i][k] * matrix[k][j];
                }
                result[i][j] = sum;
            }
        }
        
        // Copy back (in-place would be incorrect for matrix multiply)
        for (int i = 0; i < n; i++) {
            System.arraycopy(result[i], 0, matrix[i], 0, n);
        }
    }

    /**
     * Power iteration method to approximate largest eigenvalue.
     * CPU-intensive iterative algorithm.
     */
    private static double approximateMaxEigenvalue(double[][] matrix, int iterations) {
        int n = matrix.length;
        double[] vector = new double[n];
        double[] newVector = new double[n];
        
        // Initialize with ones
        for (int i = 0; i < n; i++) {
            vector[i] = 1.0;
        }
        
        double eigenvalue = 0;
        
        for (int iter = 0; iter < iterations; iter++) {
            // Matrix-vector multiplication
            for (int i = 0; i < n; i++) {
                newVector[i] = 0;
                for (int j = 0; j < n; j++) {
                    newVector[i] += matrix[i][j] * vector[j];
                }
            }
            
            // Find max component for normalization
            double maxVal = 0;
            for (int i = 0; i < n; i++) {
                maxVal = Math.max(maxVal, Math.abs(newVector[i]));
            }
            
            if (maxVal > 0) {
                eigenvalue = maxVal;
                for (int i = 0; i < n; i++) {
                    vector[i] = newVector[i] / maxVal;
                }
            }
        }
        
        return eigenvalue;
    }

    public static List<CalculationResult> getSharedResults() {
        resultLock.readLock().lock();
        try {
            return new ArrayList<>(sharedResults);
        } finally {
            resultLock.readLock().unlock();
        }
    }

    public static void clearSharedState() {
        resultLock.writeLock().lock();
        try {
            sharedResults.clear();
            globalChecksum = 0;
        } finally {
            resultLock.writeLock().unlock();
        }
    }

    public static double getGlobalChecksum() {
        return globalChecksum;
    }

    /**
     * Result container with detailed metrics
     */
    public static class CalculationResult {
        public final String fileName;
        public final String threadName;
        public final boolean isVirtual;
        public final long bytesProcessed;
        public final long valuesProcessed;
        public final double mean;
        public final double stdDev;
        public final double min;
        public final double max;
        public final double eigenvalue;
        public final int matrixOperations;
        public final long totalTimeNanos;
        public final long computeTimeNanos;
        public long lockWaitTimeNanos;
        public int lockAcquisitions;

        public CalculationResult(String fileName, String threadName, boolean isVirtual,
                                  long bytesProcessed, long valuesProcessed,
                                  double mean, double stdDev, double min, double max,
                                  double eigenvalue, int matrixOperations,
                                  long totalTimeNanos, long computeTimeNanos,
                                  long lockWaitTimeNanos, int lockAcquisitions) {
            this.fileName = fileName;
            this.threadName = threadName;
            this.isVirtual = isVirtual;
            this.bytesProcessed = bytesProcessed;
            this.valuesProcessed = valuesProcessed;
            this.mean = mean;
            this.stdDev = stdDev;
            this.min = min;
            this.max = max;
            this.eigenvalue = eigenvalue;
            this.matrixOperations = matrixOperations;
            this.totalTimeNanos = totalTimeNanos;
            this.computeTimeNanos = computeTimeNanos;
            this.lockWaitTimeNanos = lockWaitTimeNanos;
            this.lockAcquisitions = lockAcquisitions;
        }

        public double getIoTimeNanos() {
            return totalTimeNanos - computeTimeNanos - lockWaitTimeNanos;
        }

        public double getThroughputMBps() {
            return (bytesProcessed / (1024.0 * 1024.0)) / (totalTimeNanos / 1_000_000_000.0);
        }
    }
}
