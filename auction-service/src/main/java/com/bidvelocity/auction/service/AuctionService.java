package com.bidvelocity.auction.service;

import com.bidvelocity.auction.client.PaymentClient;
import com.bidvelocity.auction.dto.AuctionRequest;
import com.bidvelocity.auction.dto.AuctionResponse;
import com.bidvelocity.auction.dto.HighestBidUpdateRequest;
import com.bidvelocity.auction.dto.PaymentInitiationRequest;
import com.bidvelocity.auction.entity.Auction;
import com.bidvelocity.auction.entity.AuctionStatus;
import com.bidvelocity.auction.repository.AuctionRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class AuctionService {

    private static final Logger log = LoggerFactory.getLogger(AuctionService.class);

    private final AuctionRepository auctionRepository;
    private final PaymentClient paymentClient;

    @Value("${internal.service.secret}")
    private String internalSecret;

    public AuctionService(AuctionRepository auctionRepository, PaymentClient paymentClient) {
        this.auctionRepository = auctionRepository;
        this.paymentClient = paymentClient;
    }

    @Transactional
    public AuctionResponse createAuction(AuctionRequest req, Long sellerId) {
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new IllegalArgumentException("endTime must be strictly after startTime");
        }
        LocalDateTime now = LocalDateTime.now();
        if (!req.getEndTime().isAfter(now)) {
            throw new IllegalArgumentException("endTime must be in the future");
        }

        Auction auction = new Auction();
        auction.setItemName(req.getItemName().trim());
        auction.setDescription(req.getDescription());
        auction.setStartingPrice(req.getStartingPrice());
        auction.setMinIncrement(req.getMinIncrement() != null ? req.getMinIncrement() : BigDecimal.ONE);
        auction.setSellerId(sellerId);
        auction.setStartTime(req.getStartTime());
        auction.setEndTime(req.getEndTime());
        auction.setStatus(req.getStartTime().isAfter(now) ? AuctionStatus.UPCOMING : AuctionStatus.ACTIVE);

        return AuctionResponse.from(auctionRepository.save(auction));
    }

    public List<AuctionResponse> getAllAuctions() {
        return auctionRepository.findAll().stream().map(AuctionResponse::from).toList();
    }

    public List<AuctionResponse> getActiveAuctions() {
        return auctionRepository.findByStatus(AuctionStatus.ACTIVE).stream().map(AuctionResponse::from).toList();
    }

    public List<AuctionResponse> getMyAuctions(Long sellerId) {
        return auctionRepository.findBySellerId(sellerId).stream().map(AuctionResponse::from).toList();
    }

    public AuctionResponse getAuctionById(Long id) {
        Auction auction = auctionRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + id));
        return AuctionResponse.from(auction);
    }

    @Transactional
    public AuctionResponse updateAuction(Long id, AuctionRequest req, Long requesterId, String requesterRole) {
        Auction auction = auctionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + id));

        if (!"ADMIN".equals(requesterRole) && !auction.getSellerId().equals(requesterId)) {
            throw new AccessDeniedException("Only the auction owner or ADMIN can update this auction");
        }
        if (auction.getStatus() == AuctionStatus.CLOSED || auction.getStatus() == AuctionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot update a CLOSED or CANCELLED auction");
        }
        if (auction.getHighestBidderId() != null) {
            throw new IllegalStateException("Cannot modify auction terms after bids have been placed");
        }
        if (!req.getEndTime().isAfter(req.getStartTime())) {
            throw new IllegalArgumentException("endTime must be strictly after startTime");
        }

        auction.setItemName(req.getItemName().trim());
        auction.setDescription(req.getDescription());
        auction.setStartingPrice(req.getStartingPrice());
        auction.setMinIncrement(req.getMinIncrement() != null ? req.getMinIncrement() : BigDecimal.ONE);
        auction.setStartTime(req.getStartTime());
        auction.setEndTime(req.getEndTime());

        LocalDateTime now = LocalDateTime.now();
        auction.setStatus(req.getStartTime().isAfter(now) ? AuctionStatus.UPCOMING : AuctionStatus.ACTIVE);

        return AuctionResponse.from(auctionRepository.save(auction));
    }

    @Transactional
    public void deleteAuction(Long id, Long requesterId, String requesterRole) {
        Auction auction = auctionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + id));

        if (!"ADMIN".equals(requesterRole) && !auction.getSellerId().equals(requesterId)) {
            throw new AccessDeniedException("Only the auction owner or ADMIN can delete/cancel this auction");
        }
        if (auction.getStatus() == AuctionStatus.CLOSED) {
            throw new IllegalStateException("Cannot delete an already CLOSED auction");
        }
        auction.setStatus(AuctionStatus.CANCELLED);
        auctionRepository.save(auction);
    }

    @Transactional
    public AuctionResponse closeAuction(Long id, Long requesterId, String requesterRole) {
        Auction auction = auctionRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + id));

        if (requesterRole != null && !"ADMIN".equals(requesterRole) && !auction.getSellerId().equals(requesterId)) {
            throw new AccessDeniedException("Only the auction owner or ADMIN can close this auction");
        }
        return finalizeAuctionClosure(auction);
    }

    @Transactional
    public AuctionResponse applyHighestBid(Long auctionId, HighestBidUpdateRequest req) {
        Auction auction = auctionRepository.findByIdForUpdate(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Auction not found: " + auctionId));

        LocalDateTime now = LocalDateTime.now();
        if (auction.getStatus() == AuctionStatus.UPCOMING && !now.isBefore(auction.getStartTime()) && now.isBefore(auction.getEndTime())) {
            auction.setStatus(AuctionStatus.ACTIVE);
        }

        if (auction.getStatus() != AuctionStatus.ACTIVE) {
            throw new IllegalStateException("Auction is not ACTIVE (current status: " + auction.getStatus() + ")");
        }
        if (now.isBefore(auction.getStartTime())) {
            throw new IllegalStateException("Bidding has not started yet for auction " + auctionId);
        }
        if (!now.isBefore(auction.getEndTime())) {
            finalizeAuctionClosure(auction);
            throw new IllegalStateException("Auction has ended and is now CLOSED");
        }
        if (auction.getSellerId().equals(req.getBidderId())) {
            throw new IllegalArgumentException("Seller cannot bid on their own auction");
        }

        BigDecimal minRequired;
        if (auction.getCurrentHighestBid() == null) {
            minRequired = auction.getStartingPrice();
        } else {
            minRequired = auction.getCurrentHighestBid().add(auction.getMinIncrement());
        }

        if (req.getBidAmount().compareTo(minRequired) < 0) {
            throw new IllegalArgumentException("Bid amount " + req.getBidAmount() +
                    " is below the minimum required bid of " + minRequired);
        }

        auction.setCurrentHighestBid(req.getBidAmount());
        auction.setHighestBidderId(req.getBidderId());
        return AuctionResponse.from(auctionRepository.save(auction));
    }

    @Transactional
    public void processLifecycleTransitions() {
        LocalDateTime now = LocalDateTime.now();

        List<Auction> toActivate = auctionRepository.findByStatusAndStartTimeLessThanEqual(AuctionStatus.UPCOMING, now);
        for (Auction auction : toActivate) {
            if (now.isBefore(auction.getEndTime())) {
                auction.setStatus(AuctionStatus.ACTIVE);
                auctionRepository.save(auction);
            }
        }

        List<Auction> toClose = auctionRepository.findByStatusInAndEndTimeLessThanEqual(
                List.of(AuctionStatus.UPCOMING, AuctionStatus.ACTIVE), now);
        for (Auction auction : toClose) {
            finalizeAuctionClosure(auction);
        }
    }

    private AuctionResponse finalizeAuctionClosure(Auction auction) {
        if (auction.getStatus() == AuctionStatus.CLOSED) {
            return AuctionResponse.from(auction);
        }
        if (auction.getStatus() == AuctionStatus.CANCELLED) {
            throw new IllegalStateException("Cannot close a CANCELLED auction");
        }
        auction.setStatus(AuctionStatus.CLOSED);
        Auction saved = auctionRepository.save(auction);

        if (saved.getHighestBidderId() != null && saved.getCurrentHighestBid() != null) {
            try {
                paymentClient.initiateWinnerPayment(
                        internalSecret,
                        new PaymentInitiationRequest(saved.getAuctionId(), saved.getHighestBidderId(), saved.getCurrentHighestBid())
                );
                log.info("Initiated winner payment for auctionId={}, winnerId={}, amount={}",
                        saved.getAuctionId(), saved.getHighestBidderId(), saved.getCurrentHighestBid());
            } catch (Exception ex) {
                log.warn("Auction {} closed cleanly, but payment-service call failed: {}", saved.getAuctionId(), ex.getMessage());
            }
        }
        return AuctionResponse.from(saved);
    }
}
