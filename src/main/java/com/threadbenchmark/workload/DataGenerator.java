package com.threadbenchmark.workload;

import lombok.extern.slf4j.Slf4j;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Generates large binary data files for I/O-intensive benchmarks.
 * Creates files with random numerical data that can be processed.
 */
@Slf4j
public class DataGenerator {

    private static final Path DATA_DIR = Paths.get("benchmark-data");
    private static final int BUFFER_SIZE = 8 * 1024 * 1024; // 8MB buffer

    /**
     * Generate data files totaling the specified size in GB.
     * Each file is ~256MB for manageable chunks.
     */
    public static void generateDataFiles(int totalGB, int filesCount) throws IOException {
        Files.createDirectories(DATA_DIR);
        
        long bytesPerFile = (totalGB * 1024L * 1024L * 1024L) / filesCount;
        
        log.info("Generating {} files, ~{} MB each ({} GB total)", 
                filesCount, bytesPerFile / (1024 * 1024), totalGB);

        for (int i = 0; i < filesCount; i++) {
            Path filePath = DATA_DIR.resolve(String.format("data_%03d.bin", i));
            
            if (Files.exists(filePath) && Files.size(filePath) >= bytesPerFile * 0.9) {
                log.info("File {} already exists, skipping", filePath.getFileName());
                continue;
            }
            
            generateSingleFile(filePath, bytesPerFile, i + 1, filesCount);
        }
        
        log.info("Data generation complete. Total size: {} GB", getTotalDataSizeGB());
    }

    private static void generateSingleFile(Path filePath, long targetBytes, int fileNum, int total) 
            throws IOException {
        log.info("Generating file {}/{}: {}", fileNum, total, filePath.getFileName());
        
        Random random = ThreadLocalRandom.current();
        byte[] buffer = new byte[BUFFER_SIZE];
        long written = 0;
        
        try (BufferedOutputStream out = new BufferedOutputStream(
                Files.newOutputStream(filePath), BUFFER_SIZE)) {
            
            while (written < targetBytes) {
                // Generate random doubles (8 bytes each) - simulates numerical data
                for (int i = 0; i < buffer.length; i += 8) {
                    long bits = Double.doubleToLongBits(random.nextDouble() * 1000000);
                    buffer[i] = (byte) (bits >>> 56);
                    buffer[i + 1] = (byte) (bits >>> 48);
                    buffer[i + 2] = (byte) (bits >>> 40);
                    buffer[i + 3] = (byte) (bits >>> 32);
                    buffer[i + 4] = (byte) (bits >>> 24);
                    buffer[i + 5] = (byte) (bits >>> 16);
                    buffer[i + 6] = (byte) (bits >>> 8);
                    buffer[i + 7] = (byte) bits;
                }
                
                int toWrite = (int) Math.min(buffer.length, targetBytes - written);
                out.write(buffer, 0, toWrite);
                written += toWrite;
                
                if (written % (256 * 1024 * 1024) == 0) {
                    log.info("  Progress: {} MB written", written / (1024 * 1024));
                }
            }
        }
        
        log.info("Completed: {} ({} MB)", filePath.getFileName(), written / (1024 * 1024));
    }

    public static Path getDataDir() {
        return DATA_DIR;
    }

    public static double getTotalDataSizeGB() throws IOException {
        if (!Files.exists(DATA_DIR)) return 0;
        
        long totalBytes = Files.list(DATA_DIR)
                .filter(p -> p.toString().endsWith(".bin"))
                .mapToLong(p -> {
                    try {
                        return Files.size(p);
                    } catch (IOException e) {
                        return 0;
                    }
                })
                .sum();
        
        return totalBytes / (1024.0 * 1024.0 * 1024.0);
    }

    public static void cleanup() throws IOException {
        if (Files.exists(DATA_DIR)) {
            Files.list(DATA_DIR)
                    .filter(p -> p.toString().endsWith(".bin"))
                    .forEach(p -> {
                        try {
                            Files.delete(p);
                        } catch (IOException e) {
                            log.error("Failed to delete {}", p);
                        }
                    });
            log.info("Cleaned up benchmark data files");
        }
    }

    public static void main(String[] args) throws IOException {
        // Generate 2GB of data split into 8 files (256MB each)
        generateDataFiles(2, 8);
    }
}
