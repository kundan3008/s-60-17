package com.bidvelocity.bidding.dto;

import com.bidvelocity.bidding.entity.Bid;
import com.bidvelocity.bidding.entity.BidStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class BidResponse {
    private Long bidId;
    private Long auctionId;
    private Long userId;
    private String bidderName;
    private BigDecimal bidAmount;
    private BidStatus status;
    private LocalDateTime bidTime;
    private String handledByPort;

    public static BidResponse from(Bid bid, String port) {
        BidResponse r = new BidResponse();
        r.bidId = bid.getBidId();
        r.auctionId = bid.getAuctionId();
        r.userId = bid.getUserId();
        r.bidderName = bid.getBidderName();
        r.bidAmount = bid.getBidAmount();
        r.status = bid.getStatus();
        r.bidTime = bid.getBidTime();
        r.handledByPort = port;
        return r;
    }

    public Long getBidId() { return bidId; }
    public Long getAuctionId() { return auctionId; }
    public Long getUserId() { return userId; }
    public String getBidderName() { return bidderName; }
    public BigDecimal getBidAmount() { return bidAmount; }
    public BidStatus getStatus() { return status; }
    public LocalDateTime getBidTime() { return bidTime; }
    public String getHandledByPort() { return handledByPort; }
}
