package com.memorytrust.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Data Transfer Objects for repair-related API operations.
 */
public class RepairDTO {

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RepairRequest {
        public Long memoryId;
        public String reason;
        public String strategy;
        public String evidence;
        public Boolean requiresApproval;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RepairResponse {
        public Long id;
        public String jobId;
        public Long memoryId;
        public Long workspaceId;
        public String status;
        public String strategy;
        public String originalContent;
        public String proposedCorrection;
        public String reasoning;
        public Boolean approvalRequired;
        public String approverId;
        public String initiatedBy;
        public String executedBy;
        public LocalDateTime createdAt;
        public LocalDateTime completedAt;
        public Long dependenciesRevalidatedCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RepairApprovalRequest {
        public String approverId;
        public String notes;
        public Boolean approved;
        public String reason;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RepairHistoryEntry {
        public Long id;
        public String jobId;
        public String strategy;
        public String status;
        public LocalDateTime createdAt;
        public LocalDateTime completedAt;
        public String initiatedBy;
        public String executedBy;
        public Long dependenciesRevalidatedCount;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class RepairStatusResponse {
        public String jobId;
        public Long memoryId;
        public String status;
        public String strategy;
        public Float confidence;
        public Boolean approvalRequired;
        public String approverId;
        public LocalDateTime approvalRequestedAt;
        public LocalDateTime approvalRespondedAt;
        public String approvalNotes;
        public LocalDateTime completedAt;
        public String executionLog;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public static class MemoryRepairHistory {
        public Long memoryId;
        public String externalId;
        public Integer totalRepairs;
        public Integer completedRepairs;
        public Integer failedRepairs;
        public Integer pendingRepairs;
        public LocalDateTime lastRepairAt;
        public java.util.List<RepairHistoryEntry> repairs;
    }
}
