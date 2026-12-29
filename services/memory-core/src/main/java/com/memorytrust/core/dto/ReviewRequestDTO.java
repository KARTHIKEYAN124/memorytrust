package com.memorytrust.core.dto;

import com.memorytrust.core.entity.ReviewRequest;
import lombok.*;

import java.time.LocalDateTime;

public class ReviewRequestDTO {

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CreateRequest {
        public Long itemId;
        public ReviewRequest.ItemType itemType;
        public Long workspaceId;
        public String reason;
        public ReviewRequest.Priority priority;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ApprovalRequest {
        public Long reviewerId;
        public String notes;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RejectionRequest {
        public Long reviewerId;
        public String reason;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReviewResponse {
        public Long id;
        public Long itemId;
        public ReviewRequest.ItemType itemType;
        public Long workspaceId;
        public String reason;
        public ReviewRequest.Priority priority;
        public ReviewRequest.ReviewStatus status;
        public Long reviewerId;
        public String reviewerUsername;
        public ReviewRequest.ReviewDecision decision;
        public String decisionReason;
        public String evidenceSummary;
        public LocalDateTime createdAt;
        public LocalDateTime reviewedAt;
        public Integer escalationCount;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ListResponse {
        public Long id;
        public ReviewRequest.ItemType itemType;
        public ReviewRequest.Priority priority;
        public ReviewRequest.ReviewStatus status;
        public LocalDateTime createdAt;
        public LocalDateTime assignedAt;
        public String reviewerName;
        public Integer escalationCount;
    }
}
