package com.memorytrust.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.memorytrust.core.dto.AuthDTO;
import com.memorytrust.core.service.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.context.annotation.Import(com.memorytrust.core.TestConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private AuthenticationService authenticationService;

    private AuthDTO.RegisterRequest registerRequest;
    private AuthDTO.LoginRequest loginRequest;
    private AuthDTO.AuthResponse authResponse;

    @BeforeEach
    void setUp() {
        registerRequest = new AuthDTO.RegisterRequest();
        registerRequest.setUsername("testuser");
        registerRequest.setEmail("test@example.com");
        registerRequest.setPassword("password123");
        registerRequest.setFirstName("Test");
        registerRequest.setLastName("User");

        loginRequest = new AuthDTO.LoginRequest();
        loginRequest.setUsernameOrEmail("testuser");
        loginRequest.setPassword("password123");

        authResponse = new AuthDTO.AuthResponse();
        authResponse.setUserId(1L);
        authResponse.setUsername("testuser");
        authResponse.setEmail("test@example.com");
        authResponse.setAccessToken("access_token_123");
        authResponse.setRefreshToken("refresh_token_123");
        authResponse.setTokenType("Bearer");
        authResponse.setExpiresIn(86400L);
        authResponse.setRole("USER");
    }

    @Test
    void testRegister_Success() throws Exception {
        when(authenticationService.register(any(AuthDTO.RegisterRequest.class)))
            .thenReturn(authResponse);

        MvcResult result = mockMvc.perform(post("/v1/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(registerRequest)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.userId").value(1L))
            .andExpect(jsonPath("$.username").value("testuser"))
            .andExpect(jsonPath("$.accessToken").exists())
            .andReturn();

        String response = result.getResponse().getContentAsString();
        assertThat(response).isNotEmpty();
    }

    @Test
    void testRegister_DuplicateUsername() throws Exception {
        when(authenticationService.register(any(AuthDTO.RegisterRequest.class)))
            .thenThrow(new IllegalArgumentException("Username already exists"));

        mockMvc.perform(post("/v1/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(registerRequest)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void testLogin_Success() throws Exception {
        when(authenticationService.login(any(AuthDTO.LoginRequest.class)))
            .thenReturn(authResponse);

        mockMvc.perform(post("/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginRequest)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").value(1L))
            .andExpect(jsonPath("$.accessToken").exists());
    }

    @Test
    void testLogin_InvalidCredentials() throws Exception {
        when(authenticationService.login(any(AuthDTO.LoginRequest.class)))
            .thenThrow(new IllegalArgumentException("Invalid password"));

        mockMvc.perform(post("/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginRequest)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void testLogin_UserNotFound() throws Exception {
        when(authenticationService.login(any(AuthDTO.LoginRequest.class)))
            .thenThrow(new com.memorytrust.core.exception.ResourceNotFoundException("User not found"));

        mockMvc.perform(post("/v1/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginRequest)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void testRefreshToken_Success() throws Exception {
        AuthDTO.RefreshTokenRequest request = new AuthDTO.RefreshTokenRequest();
        request.setRefreshToken("refresh_token_123");

        when(authenticationService.refreshToken(request.getRefreshToken()))
            .thenReturn(authResponse);

        mockMvc.perform(post("/v1/auth/refresh-token")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").exists());
    }

    @Test
    void testRefreshToken_InvalidToken() throws Exception {
        AuthDTO.RefreshTokenRequest request = new AuthDTO.RefreshTokenRequest();
        request.setRefreshToken("invalid_token");

        when(authenticationService.refreshToken(request.getRefreshToken()))
            .thenThrow(new IllegalArgumentException("Invalid or expired refresh token"));

        mockMvc.perform(post("/v1/auth/refresh-token")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isUnauthorized());
    }
}
