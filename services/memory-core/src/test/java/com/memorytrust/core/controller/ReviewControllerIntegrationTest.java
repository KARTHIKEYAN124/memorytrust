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
@WithMockUser(roles = {"REVIEWER", "ADMIN"})
class ReviewControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private ReviewRequestRepository reviewRequestRepository;

    @Autowired
    private OrganizationRepository organizationRepository;

    @Autowired
    private WorkspaceRepository workspaceRepository;

    @Autowired
    private UserRepository userRepository;

    private Workspace testWorkspace;
    private User testReviewer;
    private ReviewRequest testReviewRequest;

    @BeforeEach
    void setUp() {
        Organization organization = new Organization();
        organization.setName("Review Organization");
        organization.setSlug("review-org");
        organization = organizationRepository.save(organization);
        testWorkspace = new Workspace();
        testWorkspace.setName("Test Workspace");
        testWorkspace.setSlug("review-workspace");
        testWorkspace.setOrganization(organization);
        testWorkspace = workspaceRepository.save(testWorkspace);

        testReviewer = new User();
        testReviewer.setUsername("reviewer1");
        testReviewer.setEmail("reviewer1@test.com");
        testReviewer.setPasswordHash("not-used-for-these-tests");
        testReviewer.getWorkspaces().add(testWorkspace);
        testReviewer = userRepository.save(testReviewer);

        // Create test review request
        testReviewRequest = new ReviewRequest();
        testReviewRequest.setItemId(1L);
        testReviewRequest.setItemType(ReviewRequest.ItemType.MEMORY);
        testReviewRequest.setWorkspace(testWorkspace);
        testReviewRequest.setReason("Test review");
        testReviewRequest.setPriority(ReviewRequest.Priority.MEDIUM);
        testReviewRequest.setStatus(ReviewRequest.ReviewStatus.PENDING);
        testReviewRequest.setEscalationCount(0);
        testReviewRequest = reviewRequestRepository.save(testReviewRequest);
    }

    @Test
    void testGetPendingReviews() throws Exception {
        mockMvc.perform(get("/v1/reviews")
                .param("workspaceId", testWorkspace.getId().toString())
                .param("page", "0")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testGetReviewDetail() throws Exception {
        mockMvc.perform(get("/v1/reviews/" + testReviewRequest.getId())
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testApproveReview() throws Exception {
        testReviewRequest.setReviewer(testReviewer);
        reviewRequestRepository.save(testReviewRequest);

        String body = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {{
            put("notes", "Looks good");
        }});

        mockMvc.perform(post("/v1/reviews/" + testReviewRequest.getId() + "/approve")
                .param("reviewerId", testReviewer.getId().toString())
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testRejectReview() throws Exception {
        testReviewRequest.setReviewer(testReviewer);
        reviewRequestRepository.save(testReviewRequest);

        String body = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {{
            put("reason", "Invalid content");
        }});

        mockMvc.perform(post("/v1/reviews/" + testReviewRequest.getId() + "/reject")
                .param("reviewerId", testReviewer.getId().toString())
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testGetMyAssignedReviews() throws Exception {
        testReviewRequest.setReviewer(testReviewer);
        testReviewRequest.setStatus(ReviewRequest.ReviewStatus.IN_PROGRESS);
        reviewRequestRepository.save(testReviewRequest);

        mockMvc.perform(get("/v1/reviews/assigned-to-me")
                .param("workspaceId", testWorkspace.getId().toString())
                .param("reviewerId", testReviewer.getId().toString())
                .param("page", "0")
                .param("size", "20")
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testGetReviewQueueSize() throws Exception {
        mockMvc.perform(get("/v1/reviews/queue/size")
                .param("workspaceId", testWorkspace.getId().toString())
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    void testEscalateReview() throws Exception {
        String body = objectMapper.writeValueAsString(new java.util.HashMap<String, String>() {{
            put("reason", "Requires admin review");
        }});

        mockMvc.perform(post("/v1/reviews/" + testReviewRequest.getId() + "/escalate")
                .content(body)
                .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isAccepted());
    }
}
