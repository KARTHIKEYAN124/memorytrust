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
public class SecurityIncidentDTO {

    private Long id;
    private String incidentId;
    private Long memoryId;
    private Long workspaceId;
    private String type;
    private String severity;
    private String status;
    private String description;
    private String evidence;
    private String detectionMethod;
    private String detectedBy;
    private Set<Long> affectedMemoryIds;
    private String investigationNotes;
    private String remediationSteps;
    private Boolean quarantineApplied;
    private LocalDateTime quarantineStartedAt;
    private LocalDateTime quarantineResolvedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class SecurityIncidentRequest {
        private Long memoryId;
        @NotNull(message = "Workspace ID is required")
        private Long workspaceId;

        @NotNull(message = "Incident type is required")
        private String type;

        @NotNull(message = "Severity is required")
        private String severity;

        @NotBlank(message = "Description is required")
        private String description;

        private String evidence;

        private String detectionMethod;

        private String detectedBy;

        private Set<Long> affectedMemoryIds;
    }

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class SecurityIncidentResolutionRequest {
        @NotBlank(message = "Remediation steps are required")
        private String remediationSteps;

        @NotBlank(message = "Remediated by is required")
        private String remediatedBy;
    }
}
