package com.bidvelocity.payment.dto;

import com.bidvelocity.payment.entity.Payment;
import com.bidvelocity.payment.entity.PaymentStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PaymentResponse {
    private Long paymentId;
    private Long auctionId;
    private Long winnerId;
    private BigDecimal amount;
    private PaymentStatus paymentStatus;
    private String paymentMethod;
    private String transactionRef;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;

    public static PaymentResponse from(Payment p) {
        PaymentResponse r = new PaymentResponse();
        r.paymentId = p.getPaymentId();
        r.auctionId = p.getAuctionId();
        r.winnerId = p.getWinnerId();
        r.amount = p.getAmount();
        r.paymentStatus = p.getPaymentStatus();
        r.paymentMethod = p.getPaymentMethod();
        r.transactionRef = p.getTransactionRef();
        r.paidAt = p.getPaidAt();
        r.createdAt = p.getCreatedAt();
        return r;
    }

    public Long getPaymentId() { return paymentId; }
    public Long getAuctionId() { return auctionId; }
    public Long getWinnerId() { return winnerId; }
    public BigDecimal getAmount() { return amount; }
    public PaymentStatus getPaymentStatus() { return paymentStatus; }
    public String getPaymentMethod() { return paymentMethod; }
    public String getTransactionRef() { return transactionRef; }
    public LocalDateTime getPaidAt() { return paidAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
