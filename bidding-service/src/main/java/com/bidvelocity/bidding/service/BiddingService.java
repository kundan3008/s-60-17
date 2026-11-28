package com.bidvelocity.bidding.service;

import com.bidvelocity.bidding.client.AuctionClient;
import com.bidvelocity.bidding.dto.BidResponse;
import com.bidvelocity.bidding.dto.HighestBidUpdateRequest;
import com.bidvelocity.bidding.dto.PlaceBidRequest;
import com.bidvelocity.bidding.entity.Bid;
import com.bidvelocity.bidding.entity.BidStatus;
import com.bidvelocity.bidding.repository.BidRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class BiddingService {

    private final BidRepository bidRepository;
    private final AuctionClient auctionClient;

    @Value("${internal.service.secret}")
    private String internalSecret;

    @Value("${server.port}")
    private String serverPort;

    public BiddingService(BidRepository bidRepository, AuctionClient auctionClient) {
        this.bidRepository = bidRepository;
        this.auctionClient = auctionClient;
    }

    @Transactional
    public BidResponse placeBid(PlaceBidRequest req, Long userId, String bidderName) {
        // Delegates atomic validation & pessimistic lock check to Auction Service via load-balanced Feign
        auctionClient.updateHighestBid(
                internalSecret,
                req.getAuctionId(),
                new HighestBidUpdateRequest(userId, req.getBidAmount())
        );

        Bid bid = new Bid();
        bid.setAuctionId(req.getAuctionId());
        bid.setUserId(userId);
        bid.setBidderName(bidderName != null && !bidderName.isBlank() ? bidderName : "User-" + userId);
        bid.setBidAmount(req.getBidAmount());
        bid.setStatus(BidStatus.ACCEPTED);

        return BidResponse.from(bidRepository.save(bid), serverPort);
    }

    public List<BidResponse> getAllBids() {
        return bidRepository.findAll().stream().map(b -> BidResponse.from(b, serverPort)).toList();
    }

    public BidResponse getBidById(Long id) {
        Bid bid = bidRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Bid not found: " + id));
        return BidResponse.from(bid, serverPort);
    }

    public List<BidResponse> getBidsByAuction(Long auctionId) {
        return bidRepository.findByAuctionIdOrderByBidAmountDescBidTimeAsc(auctionId)
                .stream()
                .map(b -> BidResponse.from(b, serverPort))
                .toList();
    }

    public List<BidResponse> getMyBids(Long userId) {
        return bidRepository.findByUserIdOrderByBidTimeDesc(userId)
                .stream()
                .map(b -> BidResponse.from(b, serverPort))
                .toList();
    }

    @Transactional
    public BidResponse withdrawBid(Long bidId, Long requesterId, String requesterRole) {
        Bid bid = bidRepository.findById(bidId)
                .orElseThrow(() -> new IllegalArgumentException("Bid not found: " + bidId));
        if (!"ADMIN".equals(requesterRole) && !bid.getUserId().equals(requesterId)) {
            throw new AccessDeniedException("Only the bidder or ADMIN can withdraw this bid");
        }
        bid.setStatus(BidStatus.WITHDRAWN);
        return BidResponse.from(bidRepository.save(bid), serverPort);
    }

    @Transactional
    public void deleteBid(Long bidId) {
        Bid bid = bidRepository.findById(bidId)
                .orElseThrow(() -> new IllegalArgumentException("Bid not found: " + bidId));
        bidRepository.delete(bid);
    }
}
