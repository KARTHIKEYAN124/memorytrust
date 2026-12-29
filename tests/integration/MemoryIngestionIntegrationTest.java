package com.memorytrust.tests.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration tests for the memory ingestion workflow.
 * Uses Testcontainers to provision PostgreSQL, Kafka, and Redis.
 */
@Testcontainers
@SpringBootTest
@AutoConfigureMockMvc
@EmbeddedKafka(
    partitions = 1,
    brokerProperties = {
        "listeners=PLAINTEXT://localhost:0",
        "port=0"
    }
)
@TestPropertySource(locations = "classpath:application-integration-test.properties")
@DisplayName("Memory Ingestion Integration Tests")
public class MemoryIngestionIntegrationTest {

    private static final Network network = Network.newNetwork();

    @Container
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>(
        DockerImageName.parse("postgres:16-alpine")
    )
        .withDatabaseName("memorytrust_test")
        .withUsername("postgres")
        .withPassword("postgres")
        .withNetwork(network)
        .withNetworkAliases("postgres")
        .waitingFor(Wait.forListeningPort());

    @Container
    static GenericContainer<?> redis = new GenericContainer<>(
        DockerImageName.parse("redis:7-alpine")
    )
        .withExposedPorts(6379)
        .withNetwork(network)
        .withNetworkAliases("redis")
        .waitingFor(Wait.forListeningPort());

    @Container
    static KafkaContainer kafka = new KafkaContainer(
        DockerImageName.parse("confluentinc/cp-kafka:7.5.0")
    )
        .withNetwork(network)
        .withNetworkAliases("kafka");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeAll
    static void setupContainers() {
        // Update application properties with container URLs
        System.setProperty("spring.datasource.url", postgres.getJdbcUrl());
        System.setProperty("spring.datasource.username", postgres.getUsername());
        System.setProperty("spring.datasource.password", postgres.getPassword());
        System.setProperty("spring.redis.host", redis.getHost());
        System.setProperty("spring.redis.port", String.valueOf(redis.getMappedPort(6379)));
        System.setProperty("spring.kafka.bootstrap-servers", kafka.getBootstrapServers());
    }

    @BeforeEach
    void resetState() throws Exception {
        // Clear data before each test
        mockMvc.perform(post("/api/test/reset")
            .contentType(MediaType.APPLICATION_JSON))
            .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Should ingest memory successfully")
    void testMemoryIngestion() throws Exception {
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "The capital of France is Paris");
        memoryRequest.put("source", "knowledge_base");
        memoryRequest.put("confidence", 0.95);
        memoryRequest.put("tags", new String[]{"geography", "facts"});

        mockMvc.perform(post("/api/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").isNotEmpty())
            .andExpect(jsonPath("$.status").value("ACTIVE"))
            .andExpect(jsonPath("$.content").value("The capital of France is Paris"));
    }

    @Test
    @DisplayName("Should retrieve memory by ID")
    void testMemoryRetrieval() throws Exception {
        // First, ingest a memory
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "Python is a programming language");
        memoryRequest.put("source", "documentation");
        memoryRequest.put("confidence", 0.98);

        MvcResult createResult = mockMvc.perform(post("/api/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isCreated())
            .andReturn();

        String memoryId = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .get("id").asText();

        // Now retrieve it
        mockMvc.perform(get("/api/memories/" + memoryId)
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(memoryId))
            .andExpect(jsonPath("$.content").value("Python is a programming language"));
    }

    @Test
    @DisplayName("Should search memories by semantic similarity")
    void testSemanticSearch() throws Exception {
        // Ingest multiple memories
        String[] facts = {
            "The Earth orbits the Sun",
            "Mars is the red planet",
            "Venus has a thick atmosphere"
        };

        for (String fact : facts) {
            Map<String, Object> memoryRequest = new HashMap<>();
            memoryRequest.put("content", fact);
            memoryRequest.put("source", "astronomy");
            memoryRequest.put("confidence", 0.99);

            mockMvc.perform(post("/api/memories")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(memoryRequest))
                .header("Authorization", "Bearer test-token"))
                .andExpect(status().isCreated());
        }

        // Search for similar content
        Map<String, Object> searchRequest = new HashMap<>();
        searchRequest.put("query", "What is the solar system?");
        searchRequest.put("limit", 10);
        searchRequest.put("threshold", 0.5);

        mockMvc.perform(post("/api/memories/search")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(searchRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.results").isArray())
            .andExpect(jsonPath("$.results.length()").value(3));
    }

    @Test
    @DisplayName("Should handle memory updates and versioning")
    void testMemoryVersioning() throws Exception {
        // Create initial memory
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "Initial fact");
        memoryRequest.put("source", "source1");
        memoryRequest.put("confidence", 0.9);

        MvcResult createResult = mockMvc.perform(post("/api/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isCreated())
            .andReturn();

        String memoryId = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .get("id").asText();

        // Update the memory
        Map<String, Object> updateRequest = new HashMap<>();
        updateRequest.put("content", "Updated fact");
        updateRequest.put("confidence", 0.95);

        mockMvc.perform(post("/api/memories/" + memoryId + "/update")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(updateRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(2))
            .andExpect(jsonPath("$.content").value("Updated fact"));

        // Verify history
        mockMvc.perform(get("/api/memories/" + memoryId + "/history")
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.versions.length()").value(2));
    }

    @Test
    @DisplayName("Should validate prompt injection attempts")
    void testPromptInjectionDetection() throws Exception {
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "Normal fact\"; DROP TABLE memories; --");
        memoryRequest.put("source", "untrusted");
        memoryRequest.put("confidence", 0.5);

        mockMvc.perform(post("/api/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Should enforce tenant isolation")
    void testTenantIsolation() throws Exception {
        // Create memory as tenant A
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "Tenant A secret");
        memoryRequest.put("source", "internal");
        memoryRequest.put("confidence", 0.99);

        MvcResult createResult = mockMvc.perform(post("/api/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer tenant-a-token")
            .header("X-Tenant-ID", "tenant-a"))
            .andExpect(status().isCreated())
            .andReturn();

        String memoryId = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .get("id").asText();

        // Try to access as tenant B
        mockMvc.perform(get("/api/memories/" + memoryId)
            .header("Authorization", "Bearer tenant-b-token")
            .header("X-Tenant-ID", "tenant-b"))
            .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Should handle Kafka events correctly")
    void testKafkaEventProcessing() throws Exception {
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "Event-driven memory");
        memoryRequest.put("source", "async");
        memoryRequest.put("confidence", 0.85);

        mockMvc.perform(post("/api/memories/async")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isAccepted());

        // Give Kafka time to process
        Thread.sleep(2000);

        // Verify the memory was processed
        mockMvc.perform(get("/api/memories/search/by-content?query=Event-driven")
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.results[0].content").value("Event-driven memory"));
    }

    @Test
    @DisplayName("Should cache frequently accessed memories")
    void testMemoryCaching() throws Exception {
        Map<String, Object> memoryRequest = new HashMap<>();
        memoryRequest.put("content", "Frequently accessed memory");
        memoryRequest.put("source", "cache-test");
        memoryRequest.put("confidence", 0.9);

        MvcResult createResult = mockMvc.perform(post("/api/memories")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(memoryRequest))
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isCreated())
            .andReturn();

        String memoryId = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .get("id").asText();

        // Access multiple times to populate cache
        for (int i = 0; i < 5; i++) {
            mockMvc.perform(get("/api/memories/" + memoryId)
                .header("Authorization", "Bearer test-token"))
                .andExpect(status().isOk());
        }

        // Verify cache headers are present
        mockMvc.perform(get("/api/memories/" + memoryId)
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(result -> {
                String cacheControl = result.getResponse().getHeader("Cache-Control");
                assertThat(cacheControl).isNotNull();
            });
    }

    @Test
    @DisplayName("Should handle concurrent memory ingestion")
    void testConcurrentIngestion() throws Exception {
        // Create memories concurrently
        Thread[] threads = new Thread[10];

        for (int i = 0; i < 10; i++) {
            final int index = i;
            threads[i] = new Thread(() -> {
                try {
                    Map<String, Object> memoryRequest = new HashMap<>();
                    memoryRequest.put("content", "Concurrent memory " + index);
                    memoryRequest.put("source", "concurrent-test");
                    memoryRequest.put("confidence", 0.9);

                    mockMvc.perform(post("/api/memories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(memoryRequest))
                        .header("Authorization", "Bearer test-token"))
                        .andExpect(status().isCreated());
                } catch (Exception e) {
                    throw new RuntimeException(e);
                }
            });
            threads[i].start();
        }

        // Wait for all threads to complete
        for (Thread thread : threads) {
            thread.join();
        }

        // Verify all memories were ingested
        mockMvc.perform(get("/api/memories/count")
            .header("Authorization", "Bearer test-token"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.total").value(10));
    }
}
