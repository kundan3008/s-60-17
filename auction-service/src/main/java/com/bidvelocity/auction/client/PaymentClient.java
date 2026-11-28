package com.bidvelocity.auction.client;

import com.bidvelocity.auction.dto.PaymentInitiationRequest;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;

import java.util.Map;

@FeignClient(name = "PAYMENT-SERVICE")
public interface PaymentClient {

    @PostMapping("/internal/payments/initiate")
    Map<String, Object> initiateWinnerPayment(
            @RequestHeader("X-Internal-Secret") String internalSecret,
            @RequestBody PaymentInitiationRequest request
    );
}
