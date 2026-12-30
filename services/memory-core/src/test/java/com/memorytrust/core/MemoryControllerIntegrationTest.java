package com.memorytrust.core;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.entity.Organization;
import com.memorytrust.core.entity.Workspace;
import com.memorytrust.core.repository.MemoryRepository;
import com.memorytrust.core.repository.OrganizationRepository;
import com.memorytrust.core.repository.WorkspaceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.context.annotation.Import(TestConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser
class MemoryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private MemoryRepository memoryRepository;

    @Autowired
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    private Organization organization;
    private Workspace workspace;

    @BeforeEach
    void setUp() {
        organization = new Organization();
        organization.setName("Test Organization");
        organization.setSlug("test-org");
        organization.setStatus(Organization.OrgStatus.ACTIVE);
        organization = organizationRepository.save(organization);

        workspace = new Workspace();
        workspace.setName("Test Workspace");
        workspace.setSlug("test-workspace");
        workspace.setOrganization(organization);
        workspace.setStatus(Workspace.WorkspaceStatus.ACTIVE);
        workspace = workspaceRepository.save(workspace);
    }

    @Test
    void testCreateMemory_Success() throws Exception {
        MemoryDTO.MemoryCreateRequest request = new MemoryDTO.MemoryCreateRequest(
            "mem-001",
            workspace.getId(),
            "agent-001",
            "Test memory content"
        );
        request.summary = "Test summary";

        MvcResult result = mockMvc.perform(post("/v1/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").exists())
            .andExpect(jsonPath("$.externalId").value("mem-001"))
            .andExpect(jsonPath("$.status").value("CANDIDATE"))
            .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(201);
    }

    @Test
    void testCreateMemory_MissingContent() throws Exception {
        MemoryDTO.MemoryCreateRequest request = new MemoryDTO.MemoryCreateRequest();
        request.externalId = "mem-001";
        request.workspaceId = workspace.getId();
        request.agentId = "agent-001";

        mockMvc.perform(post("/v1/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isBadRequest());
    }

    @Test
    void testGetMemory_Success() throws Exception {
        Memory memory = new Memory();
        memory.setExternalId("mem-001");
        memory.setWorkspace(workspace);
        memory.setAgentId("agent-001");
        memory.setContent("Test content");
        memory.setContentHash("hash123");
        memory.setStatus(Memory.MemoryStatus.ACTIVE);
        memory = memoryRepository.save(memory);

        mockMvc.perform(get("/v1/memories/{memoryId}", memory.getId())
            .param("workspaceId", workspace.getId().toString()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(memory.getId()))
            .andExpect(jsonPath("$.externalId").value("mem-001"))
            .andExpect(jsonPath("$.content").value("Test content"));
    }

    @Test
    void testGetMemory_NotFound() throws Exception {
        mockMvc.perform(get("/v1/memories/{memoryId}", 999L)
            .param("workspaceId", workspace.getId().toString()))
            .andExpect(status().isNotFound());
    }

    @Test
    void testGetWorkspaceMemories_Success() throws Exception {
        for (int i = 0; i < 3; i++) {
            Memory memory = new Memory();
            memory.setExternalId("mem-00" + i);
            memory.setWorkspace(workspace);
            memory.setAgentId("agent-001");
            memory.setContent("Test content " + i);
            memory.setContentHash("hash" + i);
            memory.setStatus(Memory.MemoryStatus.ACTIVE);
            memoryRepository.save(memory);
        }

        mockMvc.perform(get("/v1/memories/workspace/{workspaceId}", workspace.getId())
            .param("page", "0")
            .param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(3));
    }

    @Test
    void testHealthCheck() throws Exception {
        mockMvc.perform(get("/v1/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void testHealthReadiness() throws Exception {
        mockMvc.perform(get("/v1/health/ready"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("READY"));
    }

    @Test
    void testHealthLiveness() throws Exception {
        mockMvc.perform(get("/v1/health/live"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ALIVE"));
    }
}
