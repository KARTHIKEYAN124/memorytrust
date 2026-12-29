package com.memorytrust.core.repository;

import com.memorytrust.core.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByUsername(String username);

    Optional<User> findByEmail(String email);

    @Query("SELECT u FROM User u WHERE u.username = :username AND u.status = :status")
    Optional<User> findActiveByUsername(
        @Param("username") String username,
        @Param("status") User.UserStatus status
    );

    @Query("SELECT u FROM User u WHERE u.email = :email AND u.emailVerified = true")
    Optional<User> findVerifiedByEmail(@Param("email") String email);

    Boolean existsByEmail(String email);

    Boolean existsByUsername(String username);
}
