package com.bidvelocity.auction.dto;

import com.bidvelocity.auction.entity.Auction;
import com.bidvelocity.auction.entity.AuctionStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class AuctionResponse {
    private Long auctionId;
    private String itemName;
    private String description;
    private BigDecimal startingPrice;
    private BigDecimal minIncrement;
    private BigDecimal currentHighestBid;
    private Long highestBidderId;
    private Long sellerId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private AuctionStatus status;
    private LocalDateTime createdAt;

    public static AuctionResponse from(Auction a) {
        AuctionResponse r = new AuctionResponse();
        r.auctionId = a.getAuctionId();
        r.itemName = a.getItemName();
        r.description = a.getDescription();
        r.startingPrice = a.getStartingPrice();
        r.minIncrement = a.getMinIncrement();
        r.currentHighestBid = a.getCurrentHighestBid();
        r.highestBidderId = a.getHighestBidderId();
        r.sellerId = a.getSellerId();
        r.startTime = a.getStartTime();
        r.endTime = a.getEndTime();
        r.status = a.getStatus();
        r.createdAt = a.getCreatedAt();
        return r;
    }

    public Long getAuctionId() { return auctionId; }
    public String getItemName() { return itemName; }
    public String getDescription() { return description; }
    public BigDecimal getStartingPrice() { return startingPrice; }
    public BigDecimal getMinIncrement() { return minIncrement; }
    public BigDecimal getCurrentHighestBid() { return currentHighestBid; }
    public Long getHighestBidderId() { return highestBidderId; }
    public Long getSellerId() { return sellerId; }
    public LocalDateTime getStartTime() { return startTime; }
    public LocalDateTime getEndTime() { return endTime; }
    public AuctionStatus getStatus() { return status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
