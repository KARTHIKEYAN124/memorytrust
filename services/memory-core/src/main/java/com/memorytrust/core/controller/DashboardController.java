package com.memorytrust.core.controller;

import com.memorytrust.core.dto.DashboardDTO;
import com.memorytrust.core.exception.ResourceNotFoundException;
import com.memorytrust.core.service.DashboardService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/v1/dashboard")
@RequiredArgsConstructor
@CrossOrigin(origins = "*", maxAge = 3600)
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/workspace/{workspaceId}")
    public ResponseEntity<DashboardDTO.WorkspaceDashboard> getWorkspaceDashboard(
            @PathVariable Long workspaceId) {
        log.info("Fetching dashboard for workspace: {}", workspaceId);

        try {
            DashboardDTO.WorkspaceDashboard dashboard = dashboardService.getDashboard(workspaceId);
            return ResponseEntity.ok(dashboard);
        } catch (ResourceNotFoundException e) {
            log.warn("Workspace not found: {}", workspaceId);
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        }
    }

    @GetMapping("/health")
    public ResponseEntity<DashboardDTO.HealthStatus> getHealthStatus() {
        log.info("Fetching system health status");

        try {
            DashboardDTO.HealthStatus healthStatus = dashboardService.getHealthStatus();
            return ResponseEntity.ok(healthStatus);
        } catch (Exception e) {
            log.error("Error fetching health status", e);
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
    }
}
