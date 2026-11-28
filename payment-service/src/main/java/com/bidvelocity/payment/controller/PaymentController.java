package com.bidvelocity.payment.controller;

import com.bidvelocity.payment.dto.PaymentResponse;
import com.bidvelocity.payment.dto.ProcessPaymentRequest;
import com.bidvelocity.payment.dto.UpdatePaymentStatusRequest;
import com.bidvelocity.payment.security.AuthPrincipal;
import com.bidvelocity.payment.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    @Value("${server.port}")
    private String serverPort;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/process")
    @PreAuthorize("hasAnyRole('BIDDER','ADMIN')")
    public ResponseEntity<PaymentResponse> processPayment(@Valid @RequestBody ProcessPaymentRequest request,
                                                          @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(paymentService.processPayment(request, principal.getUserId(), principal.getRole()));
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<PaymentResponse>> getAllPayments() {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(paymentService.getAllPayments());
    }

    @GetMapping("/my")
    public ResponseEntity<List<PaymentResponse>> getMyPayments(@AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(paymentService.getMyPayments(principal.getUserId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PaymentResponse> getPaymentById(@PathVariable Long id,
                                                          @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(paymentService.getPaymentById(id, principal.getUserId(), principal.getRole()));
    }

    @GetMapping("/auction/{auctionId}")
    public ResponseEntity<PaymentResponse> getPaymentByAuction(@PathVariable Long auctionId,
                                                               @AuthenticationPrincipal AuthPrincipal principal) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(paymentService.getPaymentByAuctionId(auctionId, principal.getUserId(), principal.getRole()));
    }

    @PutMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PaymentResponse> updateStatus(@PathVariable Long id,
                                                        @Valid @RequestBody UpdatePaymentStatusRequest request) {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(paymentService.updatePaymentStatus(id, request.getPaymentStatus()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, String>> deletePayment(@PathVariable Long id) {
        paymentService.deletePayment(id);
        return ResponseEntity.ok(Map.of("message", "Payment deleted successfully", "paymentId", String.valueOf(id)));
    }

    @GetMapping("/instance-info")
    public ResponseEntity<Map<String, String>> instanceInfo() {
        return ResponseEntity.ok()
                .header("X-Instance-Port", serverPort)
                .body(Map.of("service", "payment-service", "port", serverPort));
    }
}
