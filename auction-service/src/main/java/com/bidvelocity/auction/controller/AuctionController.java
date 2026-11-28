package com.bidvelocity.auction.controller;

import com.bidvelocity.auction.dto.AuctionRequest;
import com.bidvelocity.auction.dto.AuctionResponse;
import com.bidvelocity.auction.security.AuthPrincipal;
import com.bidvelocity.auction.service.AuctionService;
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
@RequestMapping("/api/auctions")
public class AuctionController {

    private final AuctionService auctionService;

    @Value("${server.port}")
    private String serverPort;

    public AuctionController(AuctionService auctionService) {
        this.auctionService = auctionService;
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public ResponseEntity<AuctionResponse> createAuction(@Valid @RequestBody AuctionRequest request,
                                                         @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .header("X-Instance-Port", serverPort)
                .body(auctionService.createAuction(request, principal.getUserId()));
    }

    @GetMapping
    public ResponseEntity<List<AuctionResponse>> getAllAuctions() {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(auctionService.getAllAuctions());
    }

    @GetMapping("/active")
    public ResponseEntity<List<AuctionResponse>> getActiveAuctions() {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(auctionService.getActiveAuctions());
    }

    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public ResponseEntity<List<AuctionResponse>> getMyAuctions(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(auctionService.getMyAuctions(principal.getUserId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<AuctionResponse> getAuctionById(@PathVariable Long id) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(auctionService.getAuctionById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public ResponseEntity<AuctionResponse> updateAuction(@PathVariable Long id,
                                                         @Valid @RequestBody AuctionRequest request,
                                                         @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(auctionService.updateAuction(id, request, principal.getUserId(), principal.getRole()));
    }

    @PostMapping("/{id}/close")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public ResponseEntity<AuctionResponse> closeAuction(@PathVariable Long id,
                                                        @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(auctionService.closeAuction(id, principal.getUserId(), principal.getRole()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SELLER','ADMIN')")
    public ResponseEntity<Map<String, String>> deleteAuction(@PathVariable Long id,
                                                             @AuthenticationPrincipal AuthPrincipal principal) {
        auctionService.deleteAuction(id, principal.getUserId(), principal.getRole());
        return ResponseEntity.ok(Map.of("message", "Auction cancelled successfully", "auctionId", String.valueOf(id)));
    }

    @GetMapping("/instance-info")
    public ResponseEntity<Map<String, String>> instanceInfo() {
        return ResponseEntity.ok(Map.of("service", "auction-service", "port", serverPort));
    }
}
