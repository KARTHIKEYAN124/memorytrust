package com.memorytrust.core.dto;

import lombok.*;

import java.time.LocalDateTime;

@NoArgsConstructor
@AllArgsConstructor
@Getter
@Setter
@Builder
public class MemoryVersionDTO {

    private Long id;
    private Integer versionNumber;
    private String content;
    private String contentHash;
    private String changeReason;
    private String changedBy;
    private String changeType;
    private String previousContent;
    private Boolean isCurrentVersion;
    private LocalDateTime createdAt;
}
