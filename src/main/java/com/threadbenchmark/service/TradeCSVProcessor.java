package com.threadbenchmark.service;

import com.threadbenchmark.model.Trade;
import com.threadbenchmark.model.PnLCalculation;

import java.io.BufferedReader;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TradeCSVProcessor {
    
    private static final DateTimeFormatter TIMESTAMP_FORMAT = 
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    public static class ProcessingResult {
        private final String fileName;
        private final int tradesProcessed;
        private final Map<String, PnLCalculation.PositionPnL> pnlResults;
        private final long processingTimeMs;
        
        public ProcessingResult(String fileName, int tradesProcessed, 
                              Map<String, PnLCalculation.PositionPnL> pnlResults, 
                              long processingTimeMs) {
            this.fileName = fileName;
            this.tradesProcessed = tradesProcessed;
            this.pnlResults = pnlResults;
            this.processingTimeMs = processingTimeMs;
        }
        
        public String getFileName() { return fileName; }
        public int getTradesProcessed() { return tradesProcessed; }
        public Map<String, PnLCalculation.PositionPnL> getPnlResults() { return pnlResults; }
        public long getProcessingTimeMs() { return processingTimeMs; }
        
        @Override
        public String toString() {
            return String.format("ProcessingResult{file='%s', trades=%d, symbols=%d, time=%dms}",
                               fileName, tradesProcessed, pnlResults.size(), processingTimeMs);
        }
    }
    
    public static ProcessingResult processTradeFile(Path filePath, Map<String, BigDecimal> marketPrices) {
        long startTime = System.currentTimeMillis();
        List<Trade> trades = new ArrayList<>();
        
        try (BufferedReader reader = Files.newBufferedReader(filePath)) {
            String line = reader.readLine(); // Skip header
            
            while ((line = reader.readLine()) != null) {
                String[] parts = line.split(",");
                if (parts.length >= 8) {
                    Trade trade = new Trade(
                        parts[0].trim(), // tradeId
                        parts[1].trim(), // symbol
                        parts[2].trim(), // side
                        new BigDecimal(parts[3].trim()), // quantity
                        new BigDecimal(parts[4].trim()), // price
                        LocalDateTime.parse(parts[5].trim(), TIMESTAMP_FORMAT), // timestamp
                        parts[6].trim(), // trader
                        parts[7].trim()  // portfolio
                    );
                    trades.add(trade);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to process file: " + filePath, e);
        }
        
        // Calculate PnL
        Map<String, PnLCalculation.PositionPnL> pnlResults = 
            PnLCalculation.calculatePnL(trades, marketPrices);
        
        long endTime = System.currentTimeMillis();
        
        return new ProcessingResult(
            filePath.getFileName().toString(),
            trades.size(),
            pnlResults,
            endTime - startTime
        );
    }
    
    public static Map<String, BigDecimal> getMarketPrices() {
        // Simulate market prices for demo
        Map<String, BigDecimal> prices = new HashMap<>();
        prices.put("AAPL", new BigDecimal("150.25"));
        prices.put("GOOGL", new BigDecimal("2750.80"));
        prices.put("MSFT", new BigDecimal("330.15"));
        prices.put("TSLA", new BigDecimal("245.60"));
        prices.put("AMZN", new BigDecimal("3200.45"));
        prices.put("NVDA", new BigDecimal("420.75"));
        prices.put("META", new BigDecimal("310.90"));
        prices.put("NFLX", new BigDecimal("385.20"));
        return prices;
    }
}
