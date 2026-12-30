package com.memorytrust.core.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.memorytrust.core.entity.*;
import com.memorytrust.core.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@org.springframework.context.annotation.Import(com.memorytrust.core.TestConfiguration.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
@WithMockUser(roles = "ADMIN")
class PrivacyControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private DeletionRequestRepository deletionRequestRepository;

    @Autowired
    private MemoryRepository memoryRepository;

    @Autowired
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private RetentionPolicyRepository retentionPolicyRepository;

    private Workspace testWorkspace;
    private Organization testOrganization;
    private Memory testMemory;

    @BeforeEach
    void setUp() {
        // Create organization
        testOrganization = new Organization();
        testOrganization.setName("Test Org");
        testOrganization.setSlug("privacy-test-org");
        testOrganization = organizationRepository.save(testOrganization);

        // Create workspace
        testWorkspace = new Workspace();
        testWorkspace.setName("Test Workspace");
        testWorkspace.setSlug("privacy-test-workspace");
        testWorkspace.setOrganization(testOrganization);
        testWorkspace = workspaceRepository.save(testWorkspace);

        // Create test memory
        testMemory = new Memory();
        testMemory.setContent("Test memory content");
        testMemory.setExternalId("mem1");
        testMemory.setWorkspace(testWorkspace);
        testMemory.setAgentId("agent1");
        testMemory.setContentHash("hash1");
        testMemory = memoryRepository.save(testMemory);
    }

    @Test
    void testRequestDataExport() throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {{
            put("reason", "GDPR export request");
        }});

        mockMvc.perform(post("/v1/privacy/export")
                .param("userId", "user123")
                .param("workspaceId", testWorkspace.getId().toString())
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());
    }

    @Test
    void testRequestMemoryDeletion() throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {{
            put("reason", "Delete test memory");
            put("deletionType", "SOFT_DELETE");
        }});

        mockMvc.perform(post("/v1/privacy/deletion-requests")
                .param("memoryId", testMemory.getId().toString())
                .param("workspaceId", testWorkspace.getId().toString())
                .param("userId", "user123")
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());
    }

    @Test
    void testGetDeletionRequestStatus() throws Exception {
        DeletionRequest deletionRequest = new DeletionRequest();
        deletionRequest.setUserId("user123");
        deletionRequest.setWorkspace(testWorkspace);
        deletionRequest.setMemoryId(testMemory.getId());
        deletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
        deletionRequest.setDeletionType(DeletionRequest.DeletionType.SOFT_DELETE);
        deletionRequest.setReason("Test");
        deletionRequest = deletionRequestRepository.save(deletionRequest);

        mockMvc.perform(get("/v1/privacy/deletion-requests/" + deletionRequest.getId())
                .param("workspaceId", testWorkspace.getId().toString())
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testCreateRetentionPolicy() throws Exception {
        RetentionPolicy policy = new RetentionPolicy();
        policy.setOrganizationId(testOrganization.getId());
        policy.setDataType(RetentionPolicy.DataType.EXPIRED_MEMORIES);
        policy.setRetentionDays(90);
        policy.setAutoDelete(true);
        policy.setDeletionSchedule(RetentionPolicy.DeletionSchedule.MONTHLY);
        policy.setActive(true);

        String body = objectMapper.writeValueAsString(policy);

        mockMvc.perform(post("/v1/privacy/policies")
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());
    }

    @Test
    void testGetRetentionPolicies() throws Exception {
        mockMvc.perform(get("/v1/privacy/policies")
                .param("organizationId", testOrganization.getId().toString())
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testRequestPermanentDeletion() throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {{
            put("reason", "Account deletion");
        }});

        mockMvc.perform(post("/v1/privacy/permanent-deletion")
                .param("userId", "user123")
                .param("workspaceId", testWorkspace.getId().toString())
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isCreated());
    }

    @Test
    void testGetDerivedMemories() throws Exception {
        DeletionRequest deletionRequest = new DeletionRequest();
        deletionRequest.setUserId("user123");
        deletionRequest.setWorkspace(testWorkspace);
        deletionRequest.setMemoryId(testMemory.getId());
        deletionRequest.setStatus(DeletionRequest.DeletionStatus.PENDING);
        deletionRequest.setDeletionType(DeletionRequest.DeletionType.SOFT_DELETE);
        deletionRequest.setReason("Test");
        deletionRequest = deletionRequestRepository.save(deletionRequest);

        mockMvc.perform(get("/v1/privacy/deletion-requests/" + deletionRequest.getId() + "/derived-memories")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testGetDeletionRequests() throws Exception {
        mockMvc.perform(get("/v1/privacy/deletion-requests")
                .param("workspaceId", testWorkspace.getId().toString())
                .param("page", "0")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }
}
