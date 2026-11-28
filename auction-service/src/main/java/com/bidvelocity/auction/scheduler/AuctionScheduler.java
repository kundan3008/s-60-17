package com.bidvelocity.auction.scheduler;

import com.bidvelocity.auction.service.AuctionService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class AuctionScheduler {

    private final AuctionService auctionService;

    public AuctionScheduler(AuctionService auctionService) {
        this.auctionService = auctionService;
    }

    @Scheduled(fixedRate = 10000)
    public void updateAuctionLifecycles() {
        auctionService.processLifecycleTransitions();
    }
}
