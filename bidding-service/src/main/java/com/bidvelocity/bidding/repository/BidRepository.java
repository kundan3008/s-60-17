package com.bidvelocity.bidding.repository;

import com.bidvelocity.bidding.entity.Bid;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BidRepository extends JpaRepository<Bid, Long> {
    List<Bid> findByAuctionIdOrderByBidAmountDescBidTimeAsc(Long auctionId);
    List<Bid> findByUserIdOrderByBidTimeDesc(Long userId);
}
