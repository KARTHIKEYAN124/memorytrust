package com.memorytrust.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConflictDTO {

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ConflictResponse {
        private Long id;
        private Long primaryMemoryId;
        private Long conflictingMemoryId;
        private String conflictType;
        private Float similarityScore;
        private String status;
        private String resolutionStrategy;
        private LocalDateTime detectedAt;
        private LocalDateTime resolvedAt;
        private String description;
        private Object primaryContent;
        private Object conflictingContent;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ConflictAnalysis {
        private Long memoryId;
        private List<ConflictResponse> conflicts;
        private Integer conflictCount;
        private Float averageSimilarity;
        private String analysisTimestamp;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ResolutionRequest {
        @NotNull(message = "Conflict ID is required")
        private Long conflictId;

        @NotNull(message = "Resolution strategy is required")
        private String strategy;

        private String rationale;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ResolutionResponse {
        private Long conflictId;
        private String status;
        private String strategy;
        private Long retainedMemoryId;
        private Long supersededMemoryId;
        private LocalDateTime resolvedAt;
        private String description;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ConflictStatistics {
        private Long workspaceId;
        private Integer totalConflicts;
        private Integer unresolvedConflicts;
        private Integer resolvedConflicts;
        private Float averageConflictScore;
        private List<ConflictTypeCount> conflictsByType;
        private LocalDateTime lastAnalysisTime;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class ConflictTypeCount {
        private String type;
        private Integer count;
    }
}
