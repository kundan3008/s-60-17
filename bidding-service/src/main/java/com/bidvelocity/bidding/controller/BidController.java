package com.bidvelocity.bidding.controller;

import com.bidvelocity.bidding.dto.BidResponse;
import com.bidvelocity.bidding.dto.PlaceBidRequest;
import com.bidvelocity.bidding.security.AuthPrincipal;
import com.bidvelocity.bidding.service.BiddingService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/bids")
public class BidController {

    private final BiddingService biddingService;

    @Value("${server.port}")
    private String serverPort;

    public BidController(BiddingService biddingService) {
        this.biddingService = biddingService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('BIDDER','ADMIN')")
    public ResponseEntity<BidResponse> placeBid(@Valid @RequestBody PlaceBidRequest request,
                                                @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("X-Instance-Port", serverPort)
                .body(biddingService.placeBid(request, principal.getUserId(), principal.getName()));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<BidResponse>> getAllBids() {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(biddingService.getAllBids());
    }

    @GetMapping("/{id}")
    public ResponseEntity<BidResponse> getBidById(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(biddingService.getBidById(id));
    }

    @GetMapping("/auction/{auctionId}")
    public ResponseEntity<List<BidResponse>> getBidsByAuction(@PathVariable Long auctionId) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(biddingService.getBidsByAuction(auctionId));
    }

    @GetMapping("/my")
    public ResponseEntity<List<BidResponse>> getMyBids(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(biddingService.getMyBids(principal.getUserId()));
    }

    @PutMapping("/{id}/withdraw")
    @PreAuthorize("hasAnyRole('BIDDER','ADMIN')")
    public ResponseEntity<BidResponse> withdrawBid(@PathVariable Long id,
                                                   @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(biddingService.withdrawBid(id, principal.getUserId(), principal.getRole()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deleteBid(@PathVariable Long id) {
        biddingService.deleteBid(id);
        return ResponseEntity.ok(Map.of("message", "Bid deleted successfully", "bidId", String.valueOf(id)));
    }

    @GetMapping("/instance-info")
    public ResponseEntity<Map<String, String>> instanceInfo() {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(Map.of("service", "bidding-service", "port", serverPort));
    }
}
