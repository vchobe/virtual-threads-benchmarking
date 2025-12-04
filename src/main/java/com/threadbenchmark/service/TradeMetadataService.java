package com.threadbenchmark.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

public class TradeMetadataService {
    
    private static final Map<String, TradeMetadata> DATABASE = new ConcurrentHashMap<>();
    private static final Random RANDOM = new Random();
    
    static {
        // Initialize demo data
        initializeDemoData();
    }
    
    public static class TradeMetadata {
        private String tradeId;
        private String counterparty;
        private String clearingHouse;
        private String settlementDate;
        private BigDecimal commission;
        private String riskCategory;
        private String tradingDesk;
        private LocalDateTime createdAt;
        
        public TradeMetadata(String tradeId, String counterparty, String clearingHouse,
                           String settlementDate, BigDecimal commission, String riskCategory,
                           String tradingDesk, LocalDateTime createdAt) {
            this.tradeId = tradeId;
            this.counterparty = counterparty;
            this.clearingHouse = clearingHouse;
            this.settlementDate = settlementDate;
            this.commission = commission;
            this.riskCategory = riskCategory;
            this.tradingDesk = tradingDesk;
            this.createdAt = createdAt;
        }
        
        // Getters
        public String getTradeId() { return tradeId; }
        public String getCounterparty() { return counterparty; }
        public String getClearingHouse() { return clearingHouse; }
        public String getSettlementDate() { return settlementDate; }
        public BigDecimal getCommission() { return commission; }
        public String getRiskCategory() { return riskCategory; }
        public String getTradingDesk() { return tradingDesk; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        
        @Override
        public String toString() {
            return String.format("TradeMetadata{id='%s', counterparty='%s', desk='%s', commission=%s}",
                               tradeId, counterparty, tradingDesk, commission);
        }
    }
    
    public static class QueryResult {
        private final String tradeId;
        private final TradeMetadata metadata;
        private final long queryTimeMs;
        
        public QueryResult(String tradeId, TradeMetadata metadata, long queryTimeMs) {
            this.tradeId = tradeId;
            this.metadata = metadata;
            this.queryTimeMs = queryTimeMs;
        }
        
        public String getTradeId() { return tradeId; }
        public TradeMetadata getMetadata() { return metadata; }
        public long getQueryTimeMs() { return queryTimeMs; }
        
        @Override
        public String toString() {
            return String.format("QueryResult{id='%s', found=%s, time=%dms}",
                               tradeId, metadata != null, queryTimeMs);
        }
    }
    
    private static void initializeDemoData() {
        String[] counterparties = {"Goldman Sachs", "JP Morgan", "Morgan Stanley", "Citadel", "Two Sigma"};
        String[] clearingHouses = {"DTCC", "LCH", "CME", "ICE", "Eurex"};
        String[] riskCategories = {"LOW", "MEDIUM", "HIGH", "CRITICAL"};
        String[] tradingDesks = {"Equity", "Fixed Income", "FX", "Commodities", "Derivatives"};
        
        // Generate 100,000 trade metadata records
        for (int i = 1; i <= 100000; i++) {
            String tradeId = String.format("TRD%06d", i);
            TradeMetadata metadata = new TradeMetadata(
                tradeId,
                counterparties[RANDOM.nextInt(counterparties.length)],
                clearingHouses[RANDOM.nextInt(clearingHouses.length)],
                "T+2",
                new BigDecimal(RANDOM.nextDouble() * 100).setScale(2, BigDecimal.ROUND_HALF_UP),
                riskCategories[RANDOM.nextInt(riskCategories.length)],
                tradingDesks[RANDOM.nextInt(tradingDesks.length)],
                LocalDateTime.now().minusDays(RANDOM.nextInt(30))
            );
            DATABASE.put(tradeId, metadata);
        }
    }
    
    public static QueryResult queryTradeMetadata(String tradeId) {
        long startTime = System.currentTimeMillis();
        
        // Simulate database query latency
        try {
            Thread.sleep(RANDOM.nextInt(5) + 1); // 1-5ms latency
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        TradeMetadata metadata = DATABASE.get(tradeId);
        long endTime = System.currentTimeMillis();
        
        return new QueryResult(tradeId, metadata, endTime - startTime);
    }
    
    public static List<QueryResult> queryMultipleTradeMetadata(List<String> tradeIds) {
        List<QueryResult> results = new ArrayList<>();
        for (String tradeId : tradeIds) {
            results.add(queryTradeMetadata(tradeId));
        }
        return results;
    }
    
    public static List<String> getRandomTradeIds(int count) {
        List<String> tradeIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int randomId = RANDOM.nextInt(100000) + 1;
            tradeIds.add(String.format("TRD%06d", randomId));
        }
        return tradeIds;
    }
    
    public static int getDatabaseSize() {
        return DATABASE.size();
    }
}
