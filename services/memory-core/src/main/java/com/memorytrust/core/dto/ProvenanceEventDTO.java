package com.memorytrust.core.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.*;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ProvenanceEventDTO {
    private Long id;
    private String eventId;
    private Long memoryId;
    private Long workspaceId;
    private String eventType;
    private String actor;
    private String actionDescription;
    private LocalDateTime createdAt;
}
