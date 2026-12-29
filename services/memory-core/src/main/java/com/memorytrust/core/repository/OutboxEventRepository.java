package com.memorytrust.core.repository;

import com.memorytrust.core.entity.OutboxEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.*;

@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    Optional<OutboxEvent> findByEventId(String eventId);

    @Query("SELECT o FROM OutboxEvent o WHERE o.published = false ORDER BY o.createdAt ASC")
    List<OutboxEvent> findUnpublishedEvents();

    @Query("SELECT o FROM OutboxEvent o WHERE o.published = false AND o.createdAt < :olderThan ORDER BY o.createdAt ASC")
    List<OutboxEvent> findUnpublishedEventsBefore(@Param("olderThan") LocalDateTime olderThan);

    @Query("SELECT o FROM OutboxEvent o WHERE o.aggregateId = :aggregateId ORDER BY o.createdAt DESC")
    List<OutboxEvent> findByAggregateId(@Param("aggregateId") String aggregateId);

    @Query("SELECT o FROM OutboxEvent o WHERE o.eventType = :eventType AND o.published = false")
    List<OutboxEvent> findUnpublishedEventsByType(@Param("eventType") String eventType);

    @Query("SELECT COUNT(o) FROM OutboxEvent o WHERE o.published = false")
    long countUnpublishedEvents();

    @Query("SELECT COUNT(o) FROM OutboxEvent o WHERE o.published = true")
    long countPublishedEvents();

    @Query("SELECT o FROM OutboxEvent o WHERE o.published = false AND o.publishAttempts < 5 ORDER BY o.createdAt ASC")
    List<OutboxEvent> findRetryableEvents();

    @Query("SELECT o FROM OutboxEvent o WHERE o.sourceWorkspaceId = :workspaceId AND o.createdAt BETWEEN :startDate AND :endDate")
    List<OutboxEvent> findByWorkspaceAndDateRange(
        @Param("workspaceId") String workspaceId,
        @Param("startDate") LocalDateTime startDate,
        @Param("endDate") LocalDateTime endDate
    );

    @Query("SELECT o FROM OutboxEvent o WHERE o.published = true ORDER BY o.publishedAt DESC LIMIT 100")
    List<OutboxEvent> findRecentlyPublishedEvents();
}
