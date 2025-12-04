package com.threadbenchmark.util;

import lombok.extern.slf4j.Slf4j;

import java.io.FileWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

@Slf4j
public class CSVDataGenerator {
    
    private static final String[] SYMBOLS = {"AAPL", "GOOGL", "MSFT", "TSLA", "AMZN", "NVDA", "META", "NFLX"};
    private static final String[] SIDES = {"BUY", "SELL"};
    private static final String[] TRADERS = {"Alice", "Bob", "Charlie", "Diana", "Eve", "Frank", "Grace", "Henry"};
    private static final String[] PORTFOLIOS = {"EQUITY_FUND_1", "EQUITY_FUND_2", "HEDGE_FUND_A", "PENSION_FUND"};
    private static final DateTimeFormatter TIMESTAMP_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Random RANDOM = new Random();
    
    public static void generateCSVFiles(String directory, int fileCount, int tradesPerFile) {
        try {
            Path dir = Paths.get(directory);
            Files.createDirectories(dir);
            
            for (int fileIndex = 1; fileIndex <= fileCount; fileIndex++) {
                String fileName = String.format("trades_%03d.csv", fileIndex);
                Path filePath = dir.resolve(fileName);
                
                try (FileWriter writer = new FileWriter(filePath.toFile())) {
                    // Write header
                    writer.write("tradeId,symbol,side,quantity,price,timestamp,trader,portfolio\n");
                    
                    // Generate trades
                    for (int tradeIndex = 1; tradeIndex <= tradesPerFile; tradeIndex++) {
                        String tradeId = String.format("TRD%03d%06d", fileIndex, tradeIndex);
                        String symbol = SYMBOLS[RANDOM.nextInt(SYMBOLS.length)];
                        String side = SIDES[RANDOM.nextInt(SIDES.length)];
                        
                        // Generate realistic quantities and prices
                        int quantity = (RANDOM.nextInt(10) + 1) * 100; // 100-1000 shares
                        BigDecimal basePrice = getBasePrice(symbol);
                        BigDecimal price = basePrice.add(
                            BigDecimal.valueOf((RANDOM.nextDouble() - 0.5) * 20) // +/- $10 variation
                        ).setScale(2, BigDecimal.ROUND_HALF_UP);
                        
                        LocalDateTime timestamp = LocalDateTime.now()
                            .minusHours(RANDOM.nextInt(24))
                            .minusMinutes(RANDOM.nextInt(60));
                        
                        String trader = TRADERS[RANDOM.nextInt(TRADERS.length)];
                        String portfolio = PORTFOLIOS[RANDOM.nextInt(PORTFOLIOS.length)];
                        
                        writer.write(String.format("%s,%s,%s,%d,%s,%s,%s,%s\n",
                            tradeId, symbol, side, quantity, price, 
                            timestamp.format(TIMESTAMP_FORMAT), trader, portfolio));
                    }
                }
                
                log.info("Generated: {} with {} trades", fileName, tradesPerFile);
            }
            
        } catch (IOException e) {
            throw new RuntimeException("Failed to generate CSV files", e);
        }
    }
    
    private static BigDecimal getBasePrice(String symbol) {
        switch (symbol) {
            case "AAPL": return new BigDecimal("150.00");
            case "GOOGL": return new BigDecimal("2750.00");
            case "MSFT": return new BigDecimal("330.00");
            case "TSLA": return new BigDecimal("245.00");
            case "AMZN": return new BigDecimal("3200.00");
            case "NVDA": return new BigDecimal("420.00");
            case "META": return new BigDecimal("310.00");
            case "NFLX": return new BigDecimal("385.00");
            default: return new BigDecimal("100.00");
        }
    }
    
    public static void main(String[] args) {
        // Generate test data
        generateCSVFiles("trade-data", 10, 1000); // 10 files with 1000 trades each
        log.info("CSV generation completed!");
    }
}
