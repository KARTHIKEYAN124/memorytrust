package com.memorytrust.core.repository;

import com.memorytrust.core.entity.Organization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OrganizationRepository extends JpaRepository<Organization, Long> {

    Optional<Organization> findBySlug(String slug);

    @Query("SELECT o FROM Organization o WHERE o.slug = :slug AND o.status = :status")
    Optional<Organization> findActiveBySlug(
        @Param("slug") String slug,
        @Param("status") Organization.OrgStatus status
    );
}
