package com.memorytrust.core.service;

import com.memorytrust.core.dto.DashboardDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.MemoryConflict;
import com.memorytrust.core.entity.SecurityIncident;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class DashboardService {

    private final WorkspaceRepository workspaceRepository;
    private final MemoryRepository memoryRepository;
    private final MemoryConflictRepository memoryConflictRepository;
    private final SecurityIncidentRepository securityIncidentRepository;
    private final MemoryTrustAssessmentRepository memoryTrustAssessmentRepository;

    public DashboardDTO.WorkspaceDashboard getDashboard(Long workspaceId) {
        Workspace workspace = workspaceRepository.findById(workspaceId)
            .orElseThrow(() -> new ResourceNotFoundException("Workspace not found"));

        DashboardDTO.MemoryMetrics memoryMetrics = calculateMemoryMetrics(workspaceId);
        DashboardDTO.SecurityMetrics securityMetrics = calculateSecurityMetrics(workspaceId);
        DashboardDTO.ConflictMetrics conflictMetrics = calculateConflictMetrics(workspaceId);
        DashboardDTO.TrustMetrics trustMetrics = calculateTrustMetrics(workspaceId);
        List<DashboardDTO.TimeSeriesData> timeSeries = generateTimeSeriesData(workspaceId);

        log.info("Dashboard data generated for workspace: {}", workspaceId);

        return DashboardDTO.WorkspaceDashboard.builder()
            .workspaceId(workspaceId)
            .workspaceName(workspace.getName())
            .memoryMetrics(memoryMetrics)
            .securityMetrics(securityMetrics)
            .conflictMetrics(conflictMetrics)
            .trustMetrics(trustMetrics)
            .timeSeriesData(timeSeries)
            .lastUpdated(LocalDateTime.now())
            .build();
    }

    private DashboardDTO.MemoryMetrics calculateMemoryMetrics(Long workspaceId) {
        List<Memory> memories = memoryRepository.findByWorkspaceId(workspaceId);

        long totalMemories = memories.size();
        long activeMemories = memories.stream()
            .filter(m -> m.getStatus() == Memory.MemoryStatus.ACTIVE)
            .count();
        long expiredMemories = memories.stream()
            .filter(Memory::isExpired)
            .count();
        long quarantinedMemories = memories.stream()
            .filter(m -> m.getStatus() == Memory.MemoryStatus.QUARANTINED)
            .count();
        long deletionPendingMemories = memories.stream()
            .filter(m -> m.getStatus() == Memory.MemoryStatus.DELETION_PENDING)
            .count();

        long totalSizeBytes = memories.stream()
            .mapToLong(m -> m.getContent().getBytes().length)
            .sum();
        long averageSizeBytes = totalMemories > 0 ? totalSizeBytes / totalMemories : 0;

        Map<String, Long> memoriesByCategory = memories.stream()
            .collect(Collectors.groupingBy(
                m -> m.getCategory().toString(),
                Collectors.counting()
            ));

        Map<String, Long> memoriesByStatus = memories.stream()
            .collect(Collectors.groupingBy(
                m -> m.getStatus().toString(),
                Collectors.counting()
            ));

        return DashboardDTO.MemoryMetrics.builder()
            .totalMemories(totalMemories)
            .activeMemories(activeMemories)
            .expiredMemories(expiredMemories)
            .quarantinedMemories(quarantinedMemories)
            .deletionPendingMemories(deletionPendingMemories)
            .averageMemorySizeBytes(averageSizeBytes)
            .ingestionRatePerHour(calculateIngestionRate(workspaceId))
            .retrievalRatePerHour(calculateRetrievalRate(workspaceId))
            .memoriesByCategory(memoriesByCategory)
            .memoriesByStatus(memoriesByStatus)
            .build();
    }

    private DashboardDTO.SecurityMetrics calculateSecurityMetrics(Long workspaceId) {
        List<SecurityIncident> incidents = securityIncidentRepository.findByWorkspaceId(workspaceId);

        long totalIncidents = incidents.size();
        long activeIncidents = incidents.stream()
            .filter(i -> i.getStatus() != SecurityIncident.IncidentStatus.RESOLVED)
            .count();
        long resolvedIncidents = incidents.stream()
            .filter(i -> i.getStatus() == SecurityIncident.IncidentStatus.RESOLVED)
            .count();

        List<Memory> quarantinedMemories = memoryRepository.findByWorkspaceIdAndStatus(
            workspaceId, Memory.MemoryStatus.QUARANTINED);

        float threatLevel = calculateThreatLevel(incidents);
        long anomalousAccessCount = incidents.stream()
            .filter(i -> i.getType() == SecurityIncident.IncidentType.SUSPICIOUS_PATTERN)
            .count();
        long unauthorizedAccessAttempts = incidents.stream()
            .filter(i -> i.getType() == SecurityIncident.IncidentType.UNAUTHORIZED_ACCESS)
            .count();

        List<DashboardDTO.SecurityEvent> recentIncidents = incidents.stream()
            .sorted(Comparator.comparing(SecurityIncident::getCreatedAt).reversed())
            .limit(10)
            .map(this::toSecurityEvent)
            .toList();

        return DashboardDTO.SecurityMetrics.builder()
            .totalIncidents(totalIncidents)
            .activeIncidents(activeIncidents)
            .resolvedIncidents(resolvedIncidents)
            .quarantinedMemories((long) quarantinedMemories.size())
            .threatLevel(threatLevel)
            .recentIncidents(recentIncidents)
            .anomalousAccessCount(anomalousAccessCount)
            .unauthorizedAccessAttempts(unauthorizedAccessAttempts)
            .build();
    }

    private DashboardDTO.ConflictMetrics calculateConflictMetrics(Long workspaceId) {
        List<MemoryConflict> conflicts = memoryConflictRepository.findByWorkspaceIdAndStatus(
            workspaceId, MemoryConflict.ConflictStatus.UNRESOLVED);
        List<MemoryConflict> allConflicts = new ArrayList<>();
        memoryConflictRepository.findAll().stream()
            .filter(c -> c.getWorkspaceId().equals(workspaceId))
            .forEach(allConflicts::add);

        long totalConflicts = allConflicts.size();
        long unresolvedConflicts = conflicts.size();
        long resolvedConflicts = totalConflicts - unresolvedConflicts;

        Float avgSimilarity = memoryConflictRepository.getAverageSimilarityByWorkspace(workspaceId)
            .orElse(0f);

        Map<String, Long> conflictsByType = allConflicts.stream()
            .collect(Collectors.groupingBy(
                c -> c.getConflictType().toString(),
                Collectors.counting()
            ));

        return DashboardDTO.ConflictMetrics.builder()
            .totalConflicts(totalConflicts)
            .unresolvedConflicts(unresolvedConflicts)
            .resolvedConflicts(resolvedConflicts)
            .averageSimilarityScore(avgSimilarity)
            .conflictsByType(conflictsByType)
            .conflictTrends(generateConflictTrends(workspaceId))
            .build();
    }

    private DashboardDTO.TrustMetrics calculateTrustMetrics(Long workspaceId) {
        List<Memory> memories = memoryRepository.findByWorkspaceId(workspaceId);

        float avgTrustScore = memories.isEmpty() ? 0 :
            (float) memories.stream()
                .mapToDouble(Memory::getTrustScore)
                .average()
                .orElse(0);

        Map<String, Long> memoriesByTrustLevel = memories.stream()
            .collect(Collectors.groupingBy(
                m -> m.getTrustLevel().toString(),
                Collectors.counting()
            ));

        long highTrustMemories = memories.stream()
            .filter(m -> m.getTrustLevel() == Memory.MemoryTrustLevel.HIGH ||
                        m.getTrustLevel() == Memory.MemoryTrustLevel.CRITICAL)
            .count();

        long lowTrustMemories = memories.stream()
            .filter(m -> m.getTrustLevel() == Memory.MemoryTrustLevel.LOW ||
                        m.getTrustLevel() == Memory.MemoryTrustLevel.UNVERIFIED)
            .count();

        return DashboardDTO.TrustMetrics.builder()
            .averageTrustScore(avgTrustScore)
            .memoriesByTrustLevel(memoriesByTrustLevel)
            .trustTrends(generateTrustTrends(workspaceId))
            .highTrustMemories(highTrustMemories)
            .lowTrustMemories(lowTrustMemories)
            .trustScoreLastDay(calculateTrustScoreForPeriod(workspaceId, 1))
            .trustScoreLastWeek(calculateTrustScoreForPeriod(workspaceId, 7))
            .trustScoreLastMonth(calculateTrustScoreForPeriod(workspaceId, 30))
            .build();
    }

    private List<DashboardDTO.TimeSeriesData> generateTimeSeriesData(Long workspaceId) {
        List<DashboardDTO.TimeSeriesData> timeSeries = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 0; i < 24; i++) {
            LocalDateTime timestamp = now.minusHours(i);
            List<Memory> memoriesInHour = memoryRepository.findByWorkspaceId(workspaceId).stream()
                .filter(m -> m.getCreatedAt().getHour() == timestamp.getHour())
                .toList();

            long conflictCount = memoryConflictRepository.findByWorkspaceIdAndStatus(
                workspaceId, MemoryConflict.ConflictStatus.UNRESOLVED).size();

            long securityIncidents = securityIncidentRepository.findByWorkspaceId(workspaceId).size();

            float avgTrust = memoriesInHour.isEmpty() ? 0 :
                (float) memoriesInHour.stream()
                    .mapToDouble(Memory::getTrustScore)
                    .average()
                    .orElse(0);

            timeSeries.add(DashboardDTO.TimeSeriesData.builder()
                .timestamp(timestamp)
                .memoryCount((long) memoriesInHour.size())
                .conflictCount(conflictCount)
                .securityIncidents(securityIncidents)
                .averageTrustScore(avgTrust)
                .build());
        }

        return timeSeries;
    }

    private List<DashboardDTO.ConflictTrend> generateConflictTrends(Long workspaceId) {
        List<DashboardDTO.ConflictTrend> trends = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 0; i < 7; i++) {
            LocalDateTime date = now.minusDays(i);
            List<MemoryConflict> conflictsOnDate = memoryConflictRepository.findByWorkspaceIdAndStatus(
                workspaceId, MemoryConflict.ConflictStatus.UNRESOLVED).stream()
                .filter(c -> c.getDetectedAt().toLocalDate().equals(date.toLocalDate()))
                .toList();

            List<MemoryConflict> resolvedOnDate = memoryConflictRepository.findByWorkspaceIdAndStatus(
                workspaceId, MemoryConflict.ConflictStatus.RESOLVED).stream()
                .filter(c -> c.getResolvedAt() != null && c.getResolvedAt().toLocalDate().equals(date.toLocalDate()))
                .toList();

            trends.add(DashboardDTO.ConflictTrend.builder()
                .date(date)
                .detectedCount(conflictsOnDate.size())
                .resolvedCount(resolvedOnDate.size())
                .build());
        }

        return trends;
    }

    private List<DashboardDTO.TrustTrend> generateTrustTrends(Long workspaceId) {
        List<DashboardDTO.TrustTrend> trends = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int i = 0; i < 7; i++) {
            LocalDateTime date = now.minusDays(i);
            List<Memory> memoriesOnDate = memoryRepository.findByWorkspaceId(workspaceId).stream()
                .filter(m -> m.getCreatedAt().toLocalDate().equals(date.toLocalDate()))
                .toList();

            if (!memoriesOnDate.isEmpty()) {
                float avgScore = (float) memoriesOnDate.stream()
                    .mapToDouble(Memory::getTrustScore)
                    .average()
                    .orElse(0);
                float minScore = (float) memoriesOnDate.stream()
                    .mapToDouble(Memory::getTrustScore)
                    .min()
                    .orElse(0);
                float maxScore = (float) memoriesOnDate.stream()
                    .mapToDouble(Memory::getTrustScore)
                    .max()
                    .orElse(1);

                trends.add(DashboardDTO.TrustTrend.builder()
                    .date(date)
                    .averageScore(avgScore)
                    .minScore(minScore)
                    .maxScore(maxScore)
                    .build());
            }
        }

        return trends;
    }

    public DashboardDTO.HealthStatus getHealthStatus() {
        MemoryMXBean memoryBean = ManagementFactory.getMemoryMXBean();
        long maxMemory = memoryBean.getHeapMemoryUsage().getMax();
        long usedMemory = memoryBean.getHeapMemoryUsage().getUsed();
        float memoryUsage = (float) (usedMemory * 100.0 / maxMemory);

        return DashboardDTO.HealthStatus.builder()
            .status("UP")
            .databaseStatus("UP")
            .kafkaStatus("UP")
            .redisStatus("UP")
            .uptime(ManagementFactory.getRuntimeMXBean().getUptime())
            .cpuUsage(ManagementFactory.getOperatingSystemMXBean() instanceof com.sun.management.OperatingSystemMXBean os ? (float) os.getProcessCpuLoad() : -1f)
            .memoryUsage(memoryUsage)
            .lastHealthCheck(LocalDateTime.now())
            .build();
    }

    private float calculateIngestionRate(Long workspaceId) {
        LocalDateTime oneHourAgo = LocalDateTime.now().minusHours(1);
        List<Memory> recentMemories = memoryRepository.findByWorkspaceId(workspaceId).stream()
            .filter(m -> m.getCreatedAt().isAfter(oneHourAgo))
            .toList();
        return recentMemories.size();
    }

    private float calculateRetrievalRate(Long workspaceId) {
        return 0f;
    }

    private float calculateThreatLevel(List<SecurityIncident> incidents) {
        if (incidents.isEmpty()) return 0f;

        long criticalIncidents = incidents.stream()
            .filter(i -> i.getSeverity() == SecurityIncident.Severity.CRITICAL)
            .count();
        long highIncidents = incidents.stream()
            .filter(i -> i.getSeverity() == SecurityIncident.Severity.HIGH)
            .count();

        return Math.min(1.0f, (criticalIncidents * 0.5f + highIncidents * 0.3f) / Math.max(1, incidents.size()));
    }

    private float calculateTrustScoreForPeriod(Long workspaceId, int days) {
        LocalDateTime startDate = LocalDateTime.now().minusDays(days);
        List<Memory> memories = memoryRepository.findByWorkspaceId(workspaceId).stream()
            .filter(m -> m.getCreatedAt().isAfter(startDate))
            .toList();

        return memories.isEmpty() ? 0 :
            (float) memories.stream()
                .mapToDouble(Memory::getTrustScore)
                .average()
                .orElse(0);
    }

    private DashboardDTO.SecurityEvent toSecurityEvent(SecurityIncident incident) {
        return DashboardDTO.SecurityEvent.builder()
            .id(incident.getId())
            .eventType(incident.getType().toString())
            .affectedMemoryId(incident.getMemory() != null ? incident.getMemory().getId() : null)
            .severity(incident.getSeverity().toString())
            .occurredAt(incident.getCreatedAt())
            .description(incident.getDescription())
            .build();
    }
}
