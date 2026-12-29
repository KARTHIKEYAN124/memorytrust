package com.memorytrust.core.service;

import com.memorytrust.core.dto.AuthDTO;
import com.memorytrust.core.entity.User;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.UserRepository;
import com.memorytrust.core.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class AuthenticationService {

    private final UserRepository userRepository;
    private final JwtTokenProvider jwtTokenProvider;
    private final PasswordEncoder passwordEncoder;

    @Value("${spring.security.jwt.expiration}")
    private long jwtExpirationMs;

    public AuthDTO.AuthResponse register(AuthDTO.RegisterRequest request) {
        log.info("Registering new user with username: {}", request.getUsername());

        if (userRepository.existsByUsername(request.getUsername())) {
            throw new IllegalArgumentException("Username already exists");
        }

        if (userRepository.existsByEmail(request.getEmail())) {
            throw new IllegalArgumentException("Email already exists");
        }

        User user = new User();
        user.setUsername(request.getUsername());
        user.setEmail(request.getEmail());
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setFirstName(request.getFirstName());
        user.setLastName(request.getLastName());
        user.setStatus(User.UserStatus.ACTIVE);
        user.setRole(User.UserRole.USER);
        user.setEmailVerified(false);

        user = userRepository.save(user);

        String accessToken = jwtTokenProvider.generateToken(user.getUsername(), user.getId(), user.getRole().toString());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getUsername(), user.getId());

        log.info("User registered successfully with id: {}", user.getId());

        return AuthDTO.AuthResponse.builder()
            .userId(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(jwtExpirationMs / 1000)
            .role(user.getRole().toString())
            .build();
    }

    public AuthDTO.AuthResponse login(AuthDTO.LoginRequest request) {
        log.info("User login attempt for: {}", request.getUsernameOrEmail());

        User user = userRepository.findByUsername(request.getUsernameOrEmail())
            .orElseGet(() -> userRepository.findByEmail(request.getUsernameOrEmail())
                .orElseThrow(() -> new ResourceNotFoundException("User not found")));

        if (user.getStatus() == User.UserStatus.SUSPENDED || user.getStatus() == User.UserStatus.DELETED) {
            throw new IllegalStateException("User account is not active");
        }

        if (!user.isAccountActive()) {
            throw new IllegalStateException("User account is not verified");
        }

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Invalid password");
        }

        user.setLastLoginAt(LocalDateTime.now());
        userRepository.save(user);

        String accessToken = jwtTokenProvider.generateToken(user.getUsername(), user.getId(), user.getRole().toString());
        String refreshToken = jwtTokenProvider.generateRefreshToken(user.getUsername(), user.getId());

        log.info("User logged in successfully: {}", user.getUsername());

        return AuthDTO.AuthResponse.builder()
            .userId(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .accessToken(accessToken)
            .refreshToken(refreshToken)
            .tokenType("Bearer")
            .expiresIn(jwtExpirationMs / 1000)
            .role(user.getRole().toString())
            .build();
    }

    public AuthDTO.AuthResponse refreshToken(String refreshToken) {
        if (!jwtTokenProvider.validateToken(refreshToken)) {
            throw new IllegalArgumentException("Invalid or expired refresh token");
        }

        String username = jwtTokenProvider.extractUsername(refreshToken);
        Long userId = jwtTokenProvider.extractUserId(refreshToken);

        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!user.getUsername().equals(username) || user.getStatus() != User.UserStatus.ACTIVE) {
            throw new IllegalStateException("Invalid token or user not active");
        }

        String newAccessToken = jwtTokenProvider.generateToken(user.getUsername(), user.getId(), user.getRole().toString());
        String newRefreshToken = jwtTokenProvider.generateRefreshToken(user.getUsername(), user.getId());

        log.info("Token refreshed for user: {}", user.getUsername());

        return AuthDTO.AuthResponse.builder()
            .userId(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .accessToken(newAccessToken)
            .refreshToken(newRefreshToken)
            .tokenType("Bearer")
            .expiresIn(jwtExpirationMs / 1000)
            .role(user.getRole().toString())
            .build();
    }

    public AuthDTO.UserProfileResponse getUserProfile(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        return AuthDTO.UserProfileResponse.builder()
            .id(user.getId())
            .username(user.getUsername())
            .email(user.getEmail())
            .firstName(user.getFirstName())
            .lastName(user.getLastName())
            .role(user.getRole().toString())
            .status(user.getStatus().toString())
            .emailVerified(user.getEmailVerified())
            .build();
    }

    public void changePassword(Long userId, AuthDTO.ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        log.info("Password changed for user: {}", user.getUsername());
    }

    public void logoutUser(Long userId) {
        User user = userRepository.findById(userId)
            .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        log.info("User logged out: {}", user.getUsername());
    }
}
