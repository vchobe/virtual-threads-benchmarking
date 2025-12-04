package com.threadbenchmark.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class PnLCalculation {
    
    public static class PositionPnL {
        private String symbol;
        private BigDecimal totalQuantity = BigDecimal.ZERO;
        private BigDecimal averagePrice = BigDecimal.ZERO;
        private BigDecimal realizedPnL = BigDecimal.ZERO;
        private BigDecimal unrealizedPnL = BigDecimal.ZERO;
        private int tradeCount = 0;

        public PositionPnL(String symbol) {
            this.symbol = symbol;
        }

        // Getters
        public String getSymbol() { return symbol; }
        public BigDecimal getTotalQuantity() { return totalQuantity; }
        public BigDecimal getAveragePrice() { return averagePrice; }
        public BigDecimal getRealizedPnL() { return realizedPnL; }
        public BigDecimal getUnrealizedPnL() { return unrealizedPnL; }
        public int getTradeCount() { return tradeCount; }

        public void addTrade(Trade trade, BigDecimal currentMarketPrice) {
            BigDecimal tradeQuantity = "BUY".equals(trade.getSide()) ? 
                trade.getQuantity() : trade.getQuantity().negate();
            
            if (totalQuantity.signum() == 0) {
                // First trade
                totalQuantity = tradeQuantity;
                averagePrice = trade.getPrice();
            } else if (totalQuantity.signum() == tradeQuantity.signum()) {
                // Same direction - update average price
                BigDecimal totalValue = totalQuantity.multiply(averagePrice)
                    .add(tradeQuantity.multiply(trade.getPrice()));
                totalQuantity = totalQuantity.add(tradeQuantity);
                if (totalQuantity.signum() != 0) {
                    averagePrice = totalValue.divide(totalQuantity, 4, RoundingMode.HALF_UP);
                }
            } else {
                // Opposite direction - realize some PnL
                BigDecimal closeQuantity = tradeQuantity.abs().min(totalQuantity.abs());
                BigDecimal pnlPerUnit = trade.getPrice().subtract(averagePrice);
                if (totalQuantity.signum() < 0) {
                    pnlPerUnit = pnlPerUnit.negate();
                }
                realizedPnL = realizedPnL.add(closeQuantity.multiply(pnlPerUnit));
                totalQuantity = totalQuantity.add(tradeQuantity);
            }
            
            // Calculate unrealized PnL
            if (totalQuantity.signum() != 0 && currentMarketPrice != null) {
                BigDecimal pnlPerUnit = currentMarketPrice.subtract(averagePrice);
                unrealizedPnL = totalQuantity.multiply(pnlPerUnit);
            }
            
            tradeCount++;
        }

        @Override
        public String toString() {
            return String.format("PnL{symbol='%s', qty=%s, avgPrice=%s, realizedPnL=%s, unrealizedPnL=%s, trades=%d}",
                               symbol, totalQuantity, averagePrice, realizedPnL, unrealizedPnL, tradeCount);
        }
    }

    public static Map<String, PositionPnL> calculatePnL(List<Trade> trades, Map<String, BigDecimal> marketPrices) {
        Map<String, PositionPnL> positions = new HashMap<>();
        
        for (Trade trade : trades) {
            PositionPnL position = positions.computeIfAbsent(trade.getSymbol(), PositionPnL::new);
            BigDecimal marketPrice = marketPrices.get(trade.getSymbol());
            position.addTrade(trade, marketPrice);
        }
        
        return positions;
    }
}
