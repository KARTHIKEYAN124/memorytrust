package com.memorytrust.core.service;

import com.memorytrust.core.dto.AuthDTO;
import com.memorytrust.core.entity.User;
import com.memorytrust.core.repository.UserRepository;
import com.memorytrust.core.security.JwtTokenProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private JwtTokenProvider jwtTokenProvider;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private AuthenticationService authenticationService;

    private User testUser;

    @BeforeEach
    void setUp() {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setEmail("test@example.com");
        testUser.setPasswordHash("hashedPassword");
        testUser.setStatus(User.UserStatus.ACTIVE);
        testUser.setRole(User.UserRole.USER);
        testUser.setEmailVerified(true);
    }

    @Test
    void testRegister_Success() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("newuser");
        request.setEmail("new@example.com");
        request.setPassword("password123");
        request.setFirstName("John");
        request.setLastName("Doe");

        when(userRepository.existsByUsername("newuser")).thenReturn(false);
        when(userRepository.existsByEmail("new@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenReturn(testUser);
        when(jwtTokenProvider.generateToken(anyString(), anyLong(), anyString())).thenReturn("accessToken");
        when(jwtTokenProvider.generateRefreshToken(anyString(), anyLong())).thenReturn("refreshToken");

        AuthDTO.AuthResponse response = authenticationService.register(request);

        assertThat(response).isNotNull();
        assertThat(response.getUsername()).isEqualTo(testUser.getUsername());
        assertThat(response.getAccessToken()).isEqualTo("accessToken");
        assertThat(response.getRefreshToken()).isEqualTo("refreshToken");
        verify(userRepository, times(1)).save(any(User.class));
    }

    @Test
    void testRegister_DuplicateUsername() {
        AuthDTO.RegisterRequest request = new AuthDTO.RegisterRequest();
        request.setUsername("testuser");
        request.setEmail("test@example.com");
        request.setPassword("password123");

        when(userRepository.existsByUsername("testuser")).thenReturn(true);

        assertThatThrownBy(() -> authenticationService.register(request))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Username already exists");
    }

    @Test
    void testLogin_Success() {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsernameOrEmail("testuser");
        request.setPassword("password123");

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("password123", testUser.getPasswordHash())).thenReturn(true);
        when(jwtTokenProvider.generateToken(anyString(), anyLong(), anyString())).thenReturn("accessToken");
        when(jwtTokenProvider.generateRefreshToken(anyString(), anyLong())).thenReturn("refreshToken");

        AuthDTO.AuthResponse response = authenticationService.login(request);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("accessToken");
        verify(userRepository, times(1)).save(testUser);
    }

    @Test
    void testLogin_InvalidPassword() {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsernameOrEmail("testuser");
        request.setPassword("wrongpassword");

        when(userRepository.findByUsername("testuser")).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrongpassword", testUser.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authenticationService.login(request))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Invalid password");
    }

    @Test
    void testLogin_UserNotFound() {
        AuthDTO.LoginRequest request = new AuthDTO.LoginRequest();
        request.setUsernameOrEmail("nonexistent");
        request.setPassword("password123");

        when(userRepository.findByUsername("nonexistent")).thenReturn(Optional.empty());
        when(userRepository.findByEmail("nonexistent")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authenticationService.login(request))
            .isInstanceOf(Exception.class);
    }

    @Test
    void testRefreshToken_Success() {
        String refreshToken = "validRefreshToken";

        when(jwtTokenProvider.validateToken(refreshToken)).thenReturn(true);
        when(jwtTokenProvider.extractUsername(refreshToken)).thenReturn("testuser");
        when(jwtTokenProvider.extractUserId(refreshToken)).thenReturn(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(jwtTokenProvider.generateToken(anyString(), anyLong(), anyString())).thenReturn("newAccessToken");
        when(jwtTokenProvider.generateRefreshToken(anyString(), anyLong())).thenReturn("newRefreshToken");

        AuthDTO.AuthResponse response = authenticationService.refreshToken(refreshToken);

        assertThat(response).isNotNull();
        assertThat(response.getAccessToken()).isEqualTo("newAccessToken");
    }

    @Test
    void testRefreshToken_InvalidToken() {
        String invalidToken = "invalidToken";

        when(jwtTokenProvider.validateToken(invalidToken)).thenReturn(false);

        assertThatThrownBy(() -> authenticationService.refreshToken(invalidToken))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Invalid or expired refresh token");
    }

    @Test
    void testChangePassword_Success() {
        AuthDTO.ChangePasswordRequest request = new AuthDTO.ChangePasswordRequest();
        request.setCurrentPassword("password123");
        request.setNewPassword("newPassword123");

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("password123", testUser.getPasswordHash())).thenReturn(true);

        authenticationService.changePassword(1L, request);

        verify(passwordEncoder, times(1)).encode("newPassword123");
        verify(userRepository, times(1)).save(testUser);
    }

    @Test
    void testChangePassword_WrongCurrentPassword() {
        AuthDTO.ChangePasswordRequest request = new AuthDTO.ChangePasswordRequest();
        request.setCurrentPassword("wrongPassword");
        request.setNewPassword("newPassword123");

        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));
        when(passwordEncoder.matches("wrongPassword", testUser.getPasswordHash())).thenReturn(false);

        assertThatThrownBy(() -> authenticationService.changePassword(1L, request))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("Current password is incorrect");
    }

    @Test
    void testGetUserProfile() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(testUser));

        AuthDTO.UserProfileResponse profile = authenticationService.getUserProfile(1L);

        assertThat(profile).isNotNull();
        assertThat(profile.getId()).isEqualTo(1L);
        assertThat(profile.getUsername()).isEqualTo("testuser");
        assertThat(profile.getEmail()).isEqualTo("test@example.com");
        assertThat(profile.getEmailVerified()).isTrue();
    }
}
