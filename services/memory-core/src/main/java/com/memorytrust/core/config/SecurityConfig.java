package com.memorytrust.core.config;

import com.memorytrust.core.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        // Use BCrypt with strength 12 for strong password hashing
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())  // Disabled for stateless API

            // Phase 20: Hardened CORS configuration
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))

            // Phase 20: Stateless session management for API security
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                .sessionFixation(fixation -> fixation.changeSessionId()))

            // Phase 20: Security headers for defense in depth
            .headers(headers -> headers
                .contentSecurityPolicy(csp -> csp.policyDirectives("default-src 'self'"))
                .xssProtection(xss -> xss.headerValue(org.springframework.security.web.header.writers.XXssProtectionHeaderWriter.HeaderValue.ENABLED_MODE_BLOCK))
                .frameOptions(frame -> frame.deny())
                .contentTypeOptions(org.springframework.security.config.Customizer.withDefaults()))

            // Phase 20: Authorization with strict enforcement
            .authorizeHttpRequests(authz -> authz
                .requestMatchers("/v1/auth/register", "/v1/auth/login", "/v1/auth/refresh-token").permitAll()
                .requestMatchers("/api/v1/health/**", "/v1/health/**").permitAll()
                .requestMatchers("/api/actuator/health", "/actuator/health").permitAll()
                .requestMatchers("/api/actuator/prometheus").permitAll()
                .requestMatchers("/api/v1/security/scan/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/audit/**").hasRole("ADMIN")
                .requestMatchers("/api/v1/intrusion/**").hasRole("ADMIN")
                .anyRequest().authenticated())

            // Phase 20: Exception handling
            .exceptionHandling(ex -> ex
                .accessDeniedPage("/api/v1/error/403"));

        // Phase 20: Add JWT filter with security context persistence
        http.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();

        // Phase 20: Restrict CORS origins to prevent cross-origin attacks
        List<String> allowedOrigins = List.of(
            "http://localhost:3000",
            "http://localhost:8080"
        );
        configuration.setAllowedOrigins(allowedOrigins);
        configuration.setAllowedMethods(Arrays.asList("GET", "POST", "PUT", "DELETE", "OPTIONS", "PATCH"));

        // Phase 20: Explicitly list allowed headers instead of wildcard
        configuration.setAllowedHeaders(Arrays.asList(
            "Content-Type",
            "Authorization",
            "X-Correlation-ID",
            "X-Requested-With",
            "X-CSRF-Token"
        ));

        // Phase 20: Restrict headers exposed to client
        configuration.setExposedHeaders(Arrays.asList(
            "X-Correlation-ID",
            "X-Request-ID"
        ));

        // Phase 20: Don't send credentials over CORS
        configuration.setAllowCredentials(false);

        // Phase 20: Reasonable cache time for preflight requests
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);

        return source;
    }
}
