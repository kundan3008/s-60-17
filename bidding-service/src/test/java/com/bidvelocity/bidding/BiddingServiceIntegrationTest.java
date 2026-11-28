package com.bidvelocity.bidding;

import com.bidvelocity.bidding.client.AuctionClient;
import com.bidvelocity.bidding.dto.PlaceBidRequest;
import com.bidvelocity.bidding.repository.BidRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import feign.FeignException;
import feign.Request;
import feign.Response;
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
import java.util.Collections;
import java.util.Date;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class BiddingServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private BidRepository bidRepository;

    @MockBean
    private AuctionClient auctionClient;

    @Value("${jwt.secret}")
    private String jwtSecret;

    @BeforeEach
    void setup() {
        bidRepository.deleteAll();
    }

    private String tokenFor(Long userId, String email, String name, String role) {
        return Jwts.builder()
                .subject(email)
                .claim("userId", userId)
                .claim("name", name)
                .claim("role", role)
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 3600000))
                .signWith(Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8)))
                .compact();
    }

    @Test
    void placeValidAndInvalidBids() throws Exception {
        String bidderToken = tokenFor(20L, "alice@bidvelocity.com", "Alice", "BIDDER");
        String sellerToken = tokenFor(10L, "bob@bidvelocity.com", "Bob", "SELLER");

        when(auctionClient.updateHighestBid(any(), eq(1L), any()))
                .thenReturn(Map.of("auctionId", 1L, "currentHighestBid", 500.00));

        PlaceBidRequest validReq = new PlaceBidRequest();
        validReq.setAuctionId(1L);
        validReq.setBidAmount(new BigDecimal("500.00"));

        // SELLER cannot place a bid -> 403
        mockMvc.perform(post("/api/bids")
                        .header("Authorization", "Bearer " + sellerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isForbidden());

        // BIDDER places valid bid -> 201
        mockMvc.perform(post("/api/bids")
                        .header("Authorization", "Bearer " + bidderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(validReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.auctionId").value(1))
                .andExpect(jsonPath("$.bidAmount").value(500.00))
                .andExpect(jsonPath("$.status").value("ACCEPTED"));

        assertThat(bidRepository.count()).isEqualTo(1);

        // Auction Service rejects sub-threshold bid -> 400 and no new bid saved
        Request dummyReq = Request.create(Request.HttpMethod.PUT, "/internal/auctions/1/highest-bid",
                Collections.emptyMap(), null, StandardCharsets.UTF_8, null);
        FeignException badBidEx = FeignException.errorStatus("updateHighestBid",
                Response.builder()
                        .status(400)
                        .reason("Bad Request")
                        .request(dummyReq)
                        .headers(Collections.emptyMap())
                        .body("{\"message\":\"Bid amount 200.00 is below the minimum required bid of 501.00\"}", StandardCharsets.UTF_8)
                        .build());

        when(auctionClient.updateHighestBid(any(), eq(1L), any())).thenThrow(badBidEx);

        PlaceBidRequest lowReq = new PlaceBidRequest();
        lowReq.setAuctionId(1L);
        lowReq.setBidAmount(new BigDecimal("200.00"));

        mockMvc.perform(post("/api/bids")
                        .header("Authorization", "Bearer " + bidderToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(lowReq)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Bid amount 200.00 is below the minimum required bid of 501.00"));

        assertThat(bidRepository.count()).isEqualTo(1);

        // Instance info works for load balancing verification
        mockMvc.perform(get("/api/bids/instance-info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.service").value("bidding-service"));
    }
}
