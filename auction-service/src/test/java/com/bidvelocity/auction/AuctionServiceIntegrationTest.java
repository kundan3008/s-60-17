package com.bidvelocity.auction;

import com.bidvelocity.auction.client.PaymentClient;
import com.bidvelocity.auction.dto.AuctionRequest;
import com.bidvelocity.auction.dto.HighestBidUpdateRequest;
import com.bidvelocity.auction.repository.AuctionRepository;
import com.fasterxml.jackson.databind.JsonNode;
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
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuctionServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AuctionRepository auctionRepository;

    @MockBean
    private PaymentClient paymentClient;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Value("${internal.service.secret}")
    private String internalSecret;

    @BeforeEach
    void setup() {
        auctionRepository.deleteAll();
        when(paymentClient.initiateWinnerPayment(any(), any())).thenReturn(Map.of("paymentStatus", "PENDING"));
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
    void createBidUpdateAndFairCloseAuction() throws Exception {
        String sellerToken = tokenFor(10L, "seller@bidvelocity.com", "SELLER");
        String bidderToken = tokenFor(20L, "bidder@bidvelocity.com", "BIDDER");

        AuctionRequest req = new AuctionRequest();
        req.setItemName("MacBook Pro M3");
        req.setDescription("16-inch Space Black");
        req.setStartingPrice(new BigDecimal("1000.00"));
        req.setMinIncrement(new BigDecimal("50.00"));
        req.setStartTime(LocalDateTime.now().minusMinutes(5));
        req.setEndTime(LocalDateTime.now().plusHours(1));

        // BIDDER cannot create auction -> 403
        mockMvc.perform(post("/api/auctions")
                        .header("Authorization", "Bearer " + bidderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isForbidden());

        // SELLER creates auction -> 201
        MvcResult createResult = mockMvc.perform(post("/api/auctions")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andReturn();

        JsonNode created = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long auctionId = created.get("auctionId").asLong();

        // Sub-threshold bid must fail -> 400
        HighestBidUpdateRequest lowBid = new HighestBidUpdateRequest();
        lowBid.setBidderId(20L);
        lowBid.setBidAmount(new BigDecimal("900.00"));

        mockMvc.perform(put("/internal/auctions/" + auctionId + "/highest-bid")
                        .header("X-Internal-Secret", internalSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lowBid)))
                .andExpect(status().isBadRequest());

        // Valid bid succeeds -> 200
        HighestBidUpdateRequest validBid = new HighestBidUpdateRequest();
        validBid.setBidderId(20L);
        validBid.setBidAmount(new BigDecimal("1200.00"));

        mockMvc.perform(put("/internal/auctions/" + auctionId + "/highest-bid")
                        .header("X-Internal-Secret", internalSecret)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validBid)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentHighestBid").value(1200.00))
                .andExpect(jsonPath("$.highestBidderId").value(20));

        // Seller closes auction -> triggers PaymentClient
        mockMvc.perform(post("/api/auctions/" + auctionId + "/close")
                        .header("Authorization", "Bearer " + sellerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CLOSED"));

        verify(paymentClient).initiateWinnerPayment(eq(internalSecret), any());
    }
}
