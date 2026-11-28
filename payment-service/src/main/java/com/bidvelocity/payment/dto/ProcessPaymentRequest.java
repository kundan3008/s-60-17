package com.bidvelocity.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public class ProcessPaymentRequest {

    @NotNull(message = "Auction ID is required")
    private Long auctionId;

    @NotBlank(message = "Payment method is required (e.g. CARD, UPI, NET_BANKING)")
    private String paymentMethod = "CARD";

    public Long getAuctionId() { return auctionId; }
    public void setAuctionId(Long auctionId) { this.auctionId = auctionId; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }
}
