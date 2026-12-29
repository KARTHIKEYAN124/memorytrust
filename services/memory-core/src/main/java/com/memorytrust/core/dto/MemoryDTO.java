package com.memorytrust.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class MemoryDTO {

    private Long id;

    @NotBlank(message = "External ID is required")
    private String externalId;

    private Long workspaceId;

    @NotBlank(message = "Agent ID is required")
    private String agentId;

    @NotBlank(message = "Memory content is required")
    private String content;

    private String summary;

    private String status;

    private String category;

    private String trustLevel;

    private Float trustScore;

    private String sourceContext;

    private String sourceAgent;

    private String sourceTimestamp;

    private Set<String> tags;

    private Map<String, String> metadata;

    private LocalDateTime expiresAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    private LocalDateTime deletedAt;

    private List<MemoryVersionDTO> versions;

    private List<TrustAssessmentDTO> trustAssessments;

    public static class MemoryCreateRequest {
        @NotBlank(message = "External ID is required")
        public String externalId;

        @NotNull(message = "Workspace ID is required")
        public Long workspaceId;

        @NotBlank(message = "Agent ID is required")
        public String agentId;

        @NotBlank(message = "Memory content is required")
        public String content;

        public String summary;

        public String category;

        public Set<String> tags;

        public Map<String, String> metadata;

        public String sourceContext;

        public LocalDateTime expiresAt;

        public MemoryCreateRequest() {}

        public MemoryCreateRequest(String externalId, Long workspaceId, String agentId, String content) {
            this.externalId = externalId;
            this.workspaceId = workspaceId;
            this.agentId = agentId;
            this.content = content;
        }
    }

    public static class MemoryUpdateRequest {
        @NotBlank(message = "Memory content is required")
        public String content;

        public String summary;

        public String category;

        public Set<String> tags;

        public Map<String, String> metadata;

        public String changeReason;

        public MemoryUpdateRequest() {}

        public MemoryUpdateRequest(String content) {
            this.content = content;
        }
    }

    public static class MemoryResponseDTO {
        public Long id;
        public String externalId;
        public Long workspaceId;
        public String agentId;
        public String content;
        public String status;
        public Float trustScore;
        public LocalDateTime createdAt;
        public LocalDateTime updatedAt;

        public MemoryResponseDTO() {}

        public MemoryResponseDTO(MemoryDTO dto) {
            this.id = dto.id;
            this.externalId = dto.externalId;
            this.workspaceId = dto.workspaceId;
            this.agentId = dto.agentId;
            this.content = dto.content;
            this.status = dto.status;
            this.trustScore = dto.trustScore;
            this.createdAt = dto.createdAt;
            this.updatedAt = dto.updatedAt;
        }
    }
}
