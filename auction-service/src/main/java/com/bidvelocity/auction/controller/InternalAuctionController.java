package com.bidvelocity.auction.controller;

import com.bidvelocity.auction.dto.AuctionResponse;
import com.bidvelocity.auction.dto.HighestBidUpdateRequest;
import com.bidvelocity.auction.service.AuctionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/auctions")
public class InternalAuctionController {

    private final AuctionService auctionService;

    @Value("${internal.service.secret}")
    private String expectedSecret;

    public InternalAuctionController(AuctionService auctionService) {
        this.auctionService = auctionService;
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuctionResponse> getAuctionInternal(
            @RequestHeader(value = "X-Internal-Secret", required = false) String secret,
            @PathVariable Long id) {
        validateSecret(secret);
        return ResponseEntity.ok(auctionService.getAuctionById(id));
    }

    @PutMapping("/{id}/highest-bid")
    public ResponseEntity<AuctionResponse> updateHighestBid(
            @RequestHeader(value = "X-Internal-Secret", required = false) String secret,
            @PathVariable Long id,
            @Valid @RequestBody HighestBidUpdateRequest request) {
        validateSecret(secret);
        return ResponseEntity.ok(auctionService.applyHighestBid(id, request));
    }

    private void validateSecret(String secret) {
        if (!expectedSecret.equals(secret)) {
            throw new SecurityException("Invalid internal service secret");
        }
    }
}
