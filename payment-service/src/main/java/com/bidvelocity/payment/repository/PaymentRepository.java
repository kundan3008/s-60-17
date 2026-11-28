package com.bidvelocity.payment.repository;

import com.bidvelocity.payment.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByAuctionId(Long auctionId);
    List<Payment> findByWinnerIdOrderByCreatedAtDesc(Long winnerId);
}
