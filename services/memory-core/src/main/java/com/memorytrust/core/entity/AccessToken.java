package com.memorytrust.core.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "access_tokens", indexes = {
    @Index(name = "idx_at_token_hash", columnList = "token_hash"),
    @Index(name = "idx_at_user", columnList = "user_id"),
    @Index(name = "idx_at_expires_at", columnList = "expires_at")
})
@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@EqualsAndHashCode(exclude = {"user"})
@ToString(exclude = {"user"})
public class AccessToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 500)
    private String tokenHash;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TokenType type = TokenType.PERSONAL;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    private TokenStatus status = TokenStatus.ACTIVE;

    @Column
    private LocalDateTime lastUsedAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column
    private LocalDateTime revokedAt;

    public enum TokenType {
        PERSONAL, API, TEMPORARY, INTEGRATION
    }

    public enum TokenStatus {
        ACTIVE, REVOKED, EXPIRED
    }

    public boolean isValid() {
        return status == TokenStatus.ACTIVE &&
               expiresAt.isAfter(LocalDateTime.now()) &&
               revokedAt == null;
    }

    public void revoke() {
        this.status = TokenStatus.REVOKED;
        this.revokedAt = LocalDateTime.now();
    }

    public void recordUsage() {
        this.lastUsedAt = LocalDateTime.now();
    }
}
