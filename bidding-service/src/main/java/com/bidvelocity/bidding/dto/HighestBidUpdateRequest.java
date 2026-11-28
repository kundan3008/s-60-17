package com.bidvelocity.bidding.dto;

import java.math.BigDecimal;

public class HighestBidUpdateRequest {
    private Long bidderId;
    private BigDecimal bidAmount;

    public HighestBidUpdateRequest() {
    }

    public HighestBidUpdateRequest(Long bidderId, BigDecimal bidAmount) {
        this.bidderId = bidderId;
        this.bidAmount = bidAmount;
    }

    public Long getBidderId() { return bidderId; }
    public void setBidderId(Long bidderId) { this.bidderId = bidderId; }

    public BigDecimal getBidAmount() { return bidAmount; }
    public void setBidAmount(BigDecimal bidAmount) { this.bidAmount = bidAmount; }
}
