package com.bidvelocity.payment;

import com.bidvelocity.payment.client.AuctionClient;
import com.bidvelocity.payment.dto.PaymentInitiationRequest;
import com.bidvelocity.payment.dto.ProcessPaymentRequest;
import com.bidvelocity.payment.repository.PaymentRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Date;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class PaymentServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @MockBean
    private AuctionClient auctionClient;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${internal.service.secret}")
    private String internalSecret;

    @BeforeEach
    void setup() {
        paymentRepository.deleteAll();
    }

    private String tokenFor(Long userId, String email, String role) {
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("name", email)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    void initiateWinnerPaymentAndPreventNonWinnerOrDuplicatePayment() throws Exception {
        PaymentInitiationRequest init = new PaymentInitiationRequest();
        init.setAuctionId(101L);
        init.setWinnerId(20L);
        init.setAmount(new BigDecimal("1500.00"));

        // Internal initiation creates PENDING payment
        mockMvc.perform(post("/internal/payments/initiate")
                        .header("X-Internal-Secret", internalSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(init)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"));

        // Calling initiate again is idempotent
        mockMvc.perform(post("/internal/payments/initiate")
                        .header("X-Internal-Secret", internalSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(init)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("PENDING"));

        assertThat(paymentRepository.count()).isEqualTo(1);

        String otherBidderToken = tokenFor(99L, "other@bidvelocity.com", "BIDDER");
        String winnerToken = tokenFor(20L, "winner@bidvelocity.com", "BIDDER");

        ProcessPaymentRequest payReq = new ProcessPaymentRequest();
        payReq.setAuctionId(101L);
        payReq.setPaymentMethod("UPI");

        // Non-winner cannot clear payment -> 403
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + otherBidderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isForbidden());

        // Winner clears payment -> 200 COMPLETED
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + winnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paymentStatus").value("COMPLETED"))
                .andExpect(jsonPath("$.transactionRef").isNotEmpty());

        // Duplicate payment by winner -> 409 Conflict
        mockMvc.perform(post("/api/payments/process")
                        .header("Authorization", "Bearer " + winnerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(payReq)))
                .andExpect(status().isConflict());
    }
}
