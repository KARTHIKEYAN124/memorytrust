package com.memorytrust.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;
import java.util.*;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class TrustAssessmentDTO {

    private Long id;
    private Long memoryId;
    private String assessor;
    private String type;
    private Float trustScore;
    private String trustLevel;
    private String status;
    private Map<String, Float> factors;
    private String reasoning;
    private String evidence;
    private Boolean isRejected;
    private String rejectionReason;
    private Boolean isFinal;
    private LocalDateTime createdAt;
    private LocalDateTime resolvedAt;

    @NoArgsConstructor
    @AllArgsConstructor
    @Getter
    @Setter
    @Builder
    public static class TrustAssessmentRequest {
        private Long memoryId;
        private String type;
        private String evidence;
        private String reasoning;
        private Map<String, Float> factors;
    }
}
