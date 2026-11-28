package com.bidvelocity.payment.controller;

import com.bidvelocity.payment.dto.PaymentInitiationRequest;
import com.bidvelocity.payment.dto.PaymentResponse;
import com.bidvelocity.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/internal/payments")
public class InternalPaymentController {

    private final PaymentService paymentService;

    @Value("${internal.service.secret}")
    private String expectedSecret;

    public InternalPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/initiate")
    public ResponseEntity<PaymentResponse> initiateWinnerPayment(
            @RequestHeader(value = "X-Internal-Secret", required = false) String secret,
            @Valid @RequestBody PaymentInitiationRequest request) {
        if (!expectedSecret.equals(secret)) {
            throw new SecurityException("Invalid internal service secret");
        }
        return ResponseEntity.ok(paymentService.initiatePayment(request));
    }
}
