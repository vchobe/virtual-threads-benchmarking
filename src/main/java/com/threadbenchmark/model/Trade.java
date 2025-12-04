package com.threadbenchmark.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Trade {
    private String tradeId;
    private String symbol;
    private String side; // BUY or SELL
    private BigDecimal quantity;
    private BigDecimal price;
    private LocalDateTime timestamp;
    private String trader;
    private String portfolio;

    public Trade() {}

    public Trade(String tradeId, String symbol, String side, BigDecimal quantity, 
                 BigDecimal price, LocalDateTime timestamp, String trader, String portfolio) {
        this.tradeId = tradeId;
        this.symbol = symbol;
        this.side = side;
        this.quantity = quantity;
        this.price = price;
        this.timestamp = timestamp;
        this.trader = trader;
        this.portfolio = portfolio;
    }

    // Getters and setters
    public String getTradeId() { return tradeId; }
    public void setTradeId(String tradeId) { this.tradeId = tradeId; }

    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }

    public String getSide() { return side; }
    public void setSide(String side) { this.side = side; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public BigDecimal getPrice() { return price; }
    public void setPrice(BigDecimal price) { this.price = price; }

    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }

    public String getTrader() { return trader; }
    public void setTrader(String trader) { this.trader = trader; }

    public String getPortfolio() { return portfolio; }
    public void setPortfolio(String portfolio) { this.portfolio = portfolio; }

    @Override
    public String toString() {
        return String.format("Trade{id='%s', symbol='%s', side='%s', qty=%s, price=%s, trader='%s'}", 
                           tradeId, symbol, side, quantity, price, trader);
    }
}
