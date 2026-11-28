package com.bidvelocity.bidding.client;

import com.bidvelocity.bidding.dto.HighestBidUpdateRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@FeignClient(name = "AUCTION-SERVICE")
public interface AuctionClient {

    @GetMapping("/internal/auctions/{id}")
    Map<String, Object> getAuction(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @PathVariable("id") Long auctionId
    );

    @PutMapping("/internal/auctions/{id}/highest-bid")
    Map<String, Object> updateHighestBid(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @PathVariable("id") Long auctionId,
            @RequestBody HighestBidUpdateRequest request
    );
}
