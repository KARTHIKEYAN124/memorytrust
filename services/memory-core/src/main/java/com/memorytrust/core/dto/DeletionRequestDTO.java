package com.memorytrust.core.dto;

import com.memorytrust.core.entity.DeletionRequest;
import lombok.*;

import java.time.LocalDateTime;

public class DeletionRequestDTO {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRequest {
        public Long memoryId;
        public Long workspaceId;
        public String reason;
        public DeletionRequest.DeletionType deletionType;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportRequest {
        public String userId;
        public Long workspaceId;
        public String reason;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PermanentDeletionRequest {
        public String userId;
        public Long workspaceId;
        public String reason;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DeletionResponse {
        public Long requestId;
        public DeletionRequest.DeletionStatus status;
        public DeletionRequest.DeletionType deletionType;
        public Long memoryId;
        public String userId;
        public Long derivedMemoriesCount;
        public Long memoryCopiesCount;
        public LocalDateTime createdAt;
        public LocalDateTime completedAt;
        public LocalDateTime verifiedAt;
        public String evidence;
        public String failureReason;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StatusResponse {
        public Long requestId;
        public DeletionRequest.DeletionStatus status;
        public LocalDateTime createdAt;
        public LocalDateTime completedAt;
        public String evidence;
        public Integer retryCount;
    }
}
