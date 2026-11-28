package com.bidvelocity.auth;

import com.bidvelocity.auth.config.AdminAccountInitializer;
import com.bidvelocity.auth.dto.LoginRequest;
import com.bidvelocity.auth.dto.RegisterRequest;
import com.bidvelocity.auth.entity.Role;
import com.bidvelocity.auth.repository.UserRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {"admin.email=Root@BidVelocity.com", "admin.password=admin-pass-123", "admin.name=Ops Admin"})
@AutoConfigureMockMvc
class AuthControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AdminAccountInitializer adminAccountInitializer;

    @BeforeEach
    void setup() {
        userRepository.deleteAll();
    }

    @Test
    void registerLoginAndEnforceRbac() throws Exception {
        RegisterRequest bidder = new RegisterRequest();
        bidder.setName("Alice Bidder");
        bidder.setEmail("alice@bidvelocity.com");
        bidder.setPassword("secret123");
        bidder.setRole(Role.BIDDER);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bidder)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("alice@bidvelocity.com"))
                .andExpect(jsonPath("$.role").value("BIDDER"));

        // Duplicate registration must fail
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(bidder)))
                .andExpect(status().isBadRequest());

        // Login returns JWT
        LoginRequest login = new LoginRequest();
        login.setEmail("alice@bidvelocity.com");
        login.setPassword("secret123");

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        JsonNode json = objectMapper.readTree(loginResult.getResponse().getContentAsString());
        String bidderToken = json.get("token").asText();
        assertThat(bidderToken).isNotBlank();

        // Protected route without token -> 401
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        // Bidder accessing /me -> 200
        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + bidderToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@bidvelocity.com"));

        // Bidder accessing ADMIN-only /users -> 403
        mockMvc.perform(get("/api/auth/users")
                        .header("Authorization", "Bearer " + bidderToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminRoleCannotBeSelfRegistered() throws Exception {
        RegisterRequest admin = new RegisterRequest();
        admin.setName("Mallory");
        admin.setEmail("mallory@bidvelocity.com");
        admin.setPassword("secret123");
        admin.setRole(Role.ADMIN);

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(admin)))
                .andExpect(status().isBadRequest());
        assertThat(userRepository.existsByEmail("mallory@bidvelocity.com")).isFalse();
    }

    @Test
    void adminAccountComesFromEnvironment() throws Exception {
        adminAccountInitializer.run(null);
        // Running again must not create a duplicate
        adminAccountInitializer.run(null);
        assertThat(userRepository.findAll()).hasSize(1);

        LoginRequest login = new LoginRequest();
        login.setEmail("root@bidvelocity.com");
        login.setPassword("admin-pass-123");

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(login)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andExpect(jsonPath("$.name").value("Ops Admin"));
    }
}
