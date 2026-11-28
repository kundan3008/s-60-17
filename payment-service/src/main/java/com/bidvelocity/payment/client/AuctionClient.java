package com.bidvelocity.payment.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

@FeignClient(name = "AUCTION-SERVICE")
public interface AuctionClient {

    @GetMapping("/internal/auctions/{id}")
    Map<String, Object> getAuction(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @PathVariable("id") Long auctionId
    );
}
