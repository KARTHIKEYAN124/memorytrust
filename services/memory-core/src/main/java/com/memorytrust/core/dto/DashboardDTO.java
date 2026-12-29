package com.memorytrust.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class DashboardDTO {

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class WorkspaceDashboard {
        private Long workspaceId;
        private String workspaceName;
        private MemoryMetrics memoryMetrics;
        private SecurityMetrics securityMetrics;
        private ConflictMetrics conflictMetrics;
        private TrustMetrics trustMetrics;
        private List<TimeSeriesData> timeSeriesData;
        private LocalDateTime lastUpdated;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class MemoryMetrics {
        private Long totalMemories;
        private Long activeMemories;
        private Long expiredMemories;
        private Long quarantinedMemories;
        private Long deletionPendingMemories;
        private Long averageMemorySizeBytes;
        private Float ingestionRatePerHour;
        private Float retrievalRatePerHour;
        private Map<String, Long> memoriesByCategory;
        private Map<String, Long> memoriesByStatus;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class SecurityMetrics {
        private Long totalIncidents;
        private Long activeIncidents;
        private Long resolvedIncidents;
        private Long quarantinedMemories;
        private Float threatLevel;
        private List<SecurityEvent> recentIncidents;
        private Long anomalousAccessCount;
        private Long unauthorizedAccessAttempts;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ConflictMetrics {
        private Long totalConflicts;
        private Long unresolvedConflicts;
        private Long resolvedConflicts;
        private Float averageSimilarityScore;
        private Map<String, Long> conflictsByType;
        private List<ConflictTrend> conflictTrends;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class TrustMetrics {
        private Float averageTrustScore;
        private Map<String, Long> memoriesByTrustLevel;
        private List<TrustTrend> trustTrends;
        private Long highTrustMemories;
        private Long lowTrustMemories;
        private Float trustScoreLastDay;
        private Float trustScoreLastWeek;
        private Float trustScoreLastMonth;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class TimeSeriesData {
        private LocalDateTime timestamp;
        private Long memoryCount;
        private Long conflictCount;
        private Long securityIncidents;
        private Float averageTrustScore;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class SecurityEvent {
        private Long id;
        private String eventType;
        private Long affectedMemoryId;
        private String severity;
        private LocalDateTime occurredAt;
        private String description;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ConflictTrend {
        private LocalDateTime date;
        private Integer detectedCount;
        private Integer resolvedCount;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class TrustTrend {
        private LocalDateTime date;
        private Float averageScore;
        private Float minScore;
        private Float maxScore;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class HealthStatus {
        private String status;
        private String databaseStatus;
        private String kafkaStatus;
        private String redisStatus;
        private Long uptime;
        private Float cpuUsage;
        private Float memoryUsage;
        private LocalDateTime lastHealthCheck;
    }
}
