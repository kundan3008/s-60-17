package com.bidvelocity.payment.service;

import com.bidvelocity.payment.client.AuctionClient;
import com.bidvelocity.payment.dto.PaymentInitiationRequest;
import com.bidvelocity.payment.dto.PaymentResponse;
import com.bidvelocity.payment.dto.ProcessPaymentRequest;
import com.bidvelocity.payment.entity.Payment;
import com.bidvelocity.payment.entity.PaymentStatus;
import com.bidvelocity.payment.repository.PaymentRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final AuctionClient auctionClient;

    @Value("${internal.service.secret}")
    private String internalSecret;

    public PaymentService(PaymentRepository paymentRepository, AuctionClient auctionClient) {
        this.paymentRepository = paymentRepository;
        this.auctionClient = auctionClient;
    }

    @Transactional
    public PaymentResponse initiatePayment(PaymentInitiationRequest req) {
        return paymentRepository.findByAuctionId(req.getAuctionId())
                .map(PaymentResponse::from)
                .orElseGet(() -> {
                    Payment p = new Payment();
                    p.setAuctionId(req.getAuctionId());
                    p.setWinnerId(req.getWinnerId());
                    p.setAmount(req.getAmount());
                    p.setPaymentStatus(PaymentStatus.PENDING);
                    return PaymentResponse.from(paymentRepository.save(p));
                });
    }

    @Transactional
    public PaymentResponse processPayment(ProcessPaymentRequest req, Long requesterId, String requesterRole) {
        Payment payment = paymentRepository.findByAuctionId(req.getAuctionId())
                .orElseGet(() -> createFromClosedAuction(req.getAuctionId()));

        if (!"ADMIN".equals(requesterRole) && !payment.getWinnerId().equals(requesterId)) {
            throw new AccessDeniedException("Only the auction winner (userId=" + payment.getWinnerId() + ") or ADMIN can clear this payment");
        }
        if (payment.getPaymentStatus() == PaymentStatus.COMPLETED) {
            throw new IllegalStateException("Payment for auction " + req.getAuctionId() + " is already COMPLETED");
        }

        payment.setPaymentMethod(req.getPaymentMethod().trim().toUpperCase());
        payment.setPaymentStatus(PaymentStatus.COMPLETED);
        payment.setTransactionRef("BV-TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        payment.setPaidAt(LocalDateTime.now());

        return PaymentResponse.from(paymentRepository.save(payment));
    }

    private Payment createFromClosedAuction(Long auctionId) {
        Map<String, Object> auction = auctionClient.getAuction(internalSecret, auctionId);
        String status = String.valueOf(auction.get("status"));
        if (!"CLOSED".equalsIgnoreCase(status)) {
            throw new IllegalStateException("Auction " + auctionId + " is not CLOSED yet (status: " + status + ")");
        }
        Object winnerObj = auction.get("highestBidderId");
        Object amountObj = auction.get("currentHighestBid");
        if (winnerObj == null || amountObj == null) {
            throw new IllegalStateException("Auction " + auctionId + " closed with no winning bids");
        }
        Payment p = new Payment();
        p.setAuctionId(auctionId);
        p.setWinnerId(Long.valueOf(String.valueOf(winnerObj)));
        p.setAmount(new BigDecimal(String.valueOf(amountObj)));
        p.setPaymentStatus(PaymentStatus.PENDING);
        return paymentRepository.save(p);
    }

    public List<PaymentResponse> getAllPayments() {
        return paymentRepository.findAll().stream().map(PaymentResponse::from).toList();
    }

    public List<PaymentResponse> getMyPayments(Long winnerId) {
        return paymentRepository.findByWinnerIdOrderByCreatedAtDesc(winnerId)
                .stream()
                .map(PaymentResponse::from)
                .toList();
    }

    public PaymentResponse getPaymentById(Long id, Long requesterId, String requesterRole) {
        Payment p = paymentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + id));
        if (!"ADMIN".equals(requesterRole) && !p.getWinnerId().equals(requesterId)) {
            throw new AccessDeniedException("You can only view your own payments");
        }
        return PaymentResponse.from(p);
    }

    public PaymentResponse getPaymentByAuctionId(Long auctionId, Long requesterId, String requesterRole) {
        Payment p = paymentRepository.findByAuctionId(auctionId)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found for auction: " + auctionId));
        if (!"ADMIN".equals(requesterRole) && !p.getWinnerId().equals(requesterId)) {
            throw new AccessDeniedException("You can only view your own auction payment");
        }
        return PaymentResponse.from(p);
    }

    @Transactional
    public PaymentResponse updatePaymentStatus(Long id, PaymentStatus status) {
        Payment p = paymentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + id));
        p.setPaymentStatus(status);
        return PaymentResponse.from(paymentRepository.save(p));
    }

    @Transactional
    public void deletePayment(Long id) {
        Payment p = paymentRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Payment not found: " + id));
        paymentRepository.delete(p);
    }
}
