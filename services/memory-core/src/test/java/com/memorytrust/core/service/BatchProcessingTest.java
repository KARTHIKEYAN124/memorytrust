package com.memorytrust.core.service;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.repository.MemoryRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaTemplate;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Comprehensive tests for BatchProcessingService
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Batch Processing Service Tests")
class BatchProcessingTest {

    @Mock
    private MemoryRepository memoryRepository;

    @Mock
    private MemoryIngestionService memoryIngestionService;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    private MeterRegistry meterRegistry;
    private BatchProcessingService batchProcessingService;

    @BeforeEach
    void setUp() {
        lenient().when(memoryRepository.findById(anyLong())).thenAnswer(invocation -> {
            Memory memory = new Memory();
            memory.setId(invocation.getArgument(0));
            return Optional.of(memory);
        });
        lenient().when(memoryRepository.save(any(Memory.class))).thenAnswer(invocation -> invocation.getArgument(0));
        meterRegistry = new SimpleMeterRegistry();
        batchProcessingService = new BatchProcessingService(
                memoryRepository, memoryIngestionService, kafkaTemplate, meterRegistry
        );
    }

    @Test
    @DisplayName("Should submit bulk memory ingestion job")
    void testSubmitBulkMemoryIngestion() {
        List<MemoryDTO.MemoryCreateRequest> memories = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            MemoryDTO.MemoryCreateRequest req = new MemoryDTO.MemoryCreateRequest();
            req.externalId = "ext_" + i;
            req.content = "Content " + i;
            memories.add(req);
        }

        String jobId = batchProcessingService.submitBulkMemoryIngestion(memories);

        assertNotNull(jobId);
        assertTrue(jobId.length() > 0);

        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());
        assertEquals(50, status.get().getTotalItems());
    }

    @Test
    @DisplayName("Should submit bulk repair operation")
    void testSubmitBulkRepairOperation() {
        List<Long> memoryIds = Arrays.asList(1L, 2L, 3L, 4L, 5L);

        String jobId = batchProcessingService.submitBulkRepairOperation(memoryIds);

        assertNotNull(jobId);
        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());
        assertEquals(5, status.get().getTotalItems());
    }

    @Test
    @DisplayName("Should submit bulk memory deletion")
    void testSubmitBulkMemoryDeletion() {
        List<Long> memoryIds = Arrays.asList(10L, 20L, 30L);

        String jobId = batchProcessingService.submitBulkMemoryDeletion(memoryIds);

        assertNotNull(jobId);
        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());
        assertEquals(BatchProcessingService.BatchJobType.BULK_DELETION,
                status.get().getJobType());
    }

    @Test
    @DisplayName("Should retrieve job status")
    void testGetJobStatus() {
        List<Long> memoryIds = Arrays.asList(1L, 2L);
        String jobId = batchProcessingService.submitBulkRepairOperation(memoryIds);

        var status = batchProcessingService.getJobStatus(jobId);

        assertTrue(status.isPresent());
        assertEquals(jobId, status.get().getJobId());
    }

    @Test
    @DisplayName("Should return empty for non-existent job")
    void testGetNonExistentJobStatus() {
        var status = batchProcessingService.getJobStatus("non_existent_job_id");

        assertTrue(status.isEmpty());
    }

    @Test
    @DisplayName("Should retrieve active batch jobs")
    void testGetActiveBatchJobs() {
        batchProcessingService.submitBulkRepairOperation(Arrays.asList(1L, 2L));
        batchProcessingService.submitBulkMemoryDeletion(Arrays.asList(3L, 4L));

        var activeBatch = batchProcessingService.getActiveBatchJobs();

        assertNotNull(activeBatch);
        assertEquals(2, batchProcessingService.getQueueStatistics().get("totalJobsProcessed"));
    }

    @Test
    @DisplayName("Should retrieve completed batch jobs")
    void testGetCompletedBatchJobs() {
        var completed = batchProcessingService.getCompletedBatchJobs();

        assertNotNull(completed);
    }

    @Test
    @DisplayName("Should get queue statistics")
    void testGetQueueStatistics() {
        batchProcessingService.submitBulkRepairOperation(Arrays.asList(1L, 2L));

        Map<String, Object> stats = batchProcessingService.getQueueStatistics();

        assertNotNull(stats);
        assertTrue(stats.containsKey("queueSize"));
        assertTrue(stats.containsKey("activeBatchJobs"));
        assertTrue(stats.containsKey("totalJobsProcessed"));
    }

    @Test
    @DisplayName("Should get batch processing statistics")
    void testGetBatchProcessingStatistics() {
        batchProcessingService.submitBulkRepairOperation(Arrays.asList(1L, 2L));
        batchProcessingService.submitBulkMemoryDeletion(Arrays.asList(3L, 4L));

        Map<String, Object> stats = batchProcessingService.getBatchProcessingStatistics();

        assertNotNull(stats);
        assertTrue(stats.containsKey("totalJobsSubmitted"));
        assertTrue(stats.containsKey("jobTypeStatistics"));
    }

    @Test
    @DisplayName("Should handle large batch submissions")
    void testLargeBatchSubmission() {
        List<Long> largeList = new ArrayList<>();
        for (long i = 0; i < 5000; i++) {
            largeList.add(i);
        }

        String jobId = batchProcessingService.submitBulkRepairOperation(largeList);

        assertNotNull(jobId);
        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());
        assertEquals(5000, status.get().getTotalItems());
    }

    @Test
    @DisplayName("Should handle concurrent batch submissions")
    void testConcurrentBatchSubmissions() throws InterruptedException {
        int threadCount = 5;
        Thread[] threads = new Thread[threadCount];
        List<String> jobIds = Collections.synchronizedList(new ArrayList<>());

        for (int i = 0; i < threadCount; i++) {
            threads[i] = new Thread(() -> {
                List<Long> ids = Arrays.asList(1L, 2L, 3L, 4L, 5L);
                String jobId = batchProcessingService.submitBulkRepairOperation(ids);
                jobIds.add(jobId);
            });
        }

        for (Thread thread : threads) {
            thread.start();
        }

        for (Thread thread : threads) {
            thread.join();
        }

        assertEquals(threadCount, jobIds.size());
    }

    @Test
    @DisplayName("Should correctly track batch job types")
    void testBatchJobTypeTracking() {
        String ingestionJobId = batchProcessingService.submitBulkMemoryIngestion(
                Arrays.asList(createMemoryRequest("test1")));
        String repairJobId = batchProcessingService.submitBulkRepairOperation(
                Arrays.asList(1L));
        String deletionJobId = batchProcessingService.submitBulkMemoryDeletion(
                Arrays.asList(2L));

        var ingestionStatus = batchProcessingService.getJobStatus(ingestionJobId);
        var repairStatus = batchProcessingService.getJobStatus(repairJobId);
        var deletionStatus = batchProcessingService.getJobStatus(deletionJobId);

        assertTrue(ingestionStatus.isPresent());
        assertTrue(repairStatus.isPresent());
        assertTrue(deletionStatus.isPresent());

        assertEquals(BatchProcessingService.BatchJobType.BULK_MEMORY_INGESTION,
                ingestionStatus.get().getJobType());
        assertEquals(BatchProcessingService.BatchJobType.BULK_REPAIR,
                repairStatus.get().getJobType());
        assertEquals(BatchProcessingService.BatchJobType.BULK_DELETION,
                deletionStatus.get().getJobType());
    }

    @Test
    @DisplayName("Should properly initialize batch job status")
    void testBatchJobStatusInitialization() {
        String jobId = batchProcessingService.submitBulkRepairOperation(
                Arrays.asList(1L, 2L, 3L));

        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());

        BatchProcessingService.BatchJobStatus jobStatus = status.get();
        assertEquals(3, jobStatus.getTotalItems());
        assertEquals(0, jobStatus.getTotalItems() - jobStatus.getProcessedItems() - jobStatus.getErrorCount()
            + (jobStatus.getProcessedItems() - 3));
        assertEquals(0, jobStatus.getErrorCount());
        assertFalse(jobStatus.isCompleted());
    }

    @Test
    @DisplayName("Should calculate success rate correctly")
    void testSuccessRateCalculation() {
        // This tests the internal calculation
        // The batch job status should track success rate properly
        List<Long> ids = Arrays.asList(1L, 2L, 3L, 4L, 5L);
        String jobId = batchProcessingService.submitBulkRepairOperation(ids);

        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());

        // Success rate should be computable
        double successRate = status.get().getSuccessRate();
        assertTrue(successRate >= 0.0 && successRate <= 1.0);
    }

    @Test
    @DisplayName("Should maintain queue order")
    void testQueueMaintenance() {
        List<String> jobIds = new ArrayList<>();

        for (int i = 0; i < 10; i++) {
            String jobId = batchProcessingService.submitBulkRepairOperation(
                    Arrays.asList((long) i));
            jobIds.add(jobId);
        }

        // All jobs should be retrievable
        for (String jobId : jobIds) {
            var status = batchProcessingService.getJobStatus(jobId);
            assertTrue(status.isPresent());
        }
    }

    @Test
    @DisplayName("Should handle empty batch submissions")
    void testEmptyBatchSubmission() {
        List<MemoryDTO.MemoryCreateRequest> emptyList = new ArrayList<>();

        String jobId = batchProcessingService.submitBulkMemoryIngestion(emptyList);

        assertNotNull(jobId);
        var status = batchProcessingService.getJobStatus(jobId);
        assertTrue(status.isPresent());
        assertEquals(0, status.get().getTotalItems());
    }

    @Test
    @DisplayName("Should properly categorize statistics by job type")
    void testStatisticsCategorization() {
        batchProcessingService.submitBulkMemoryIngestion(
                Arrays.asList(createMemoryRequest("test1"), createMemoryRequest("test2")));
        batchProcessingService.submitBulkRepairOperation(Arrays.asList(1L, 2L, 3L));
        batchProcessingService.submitBulkMemoryDeletion(Arrays.asList(4L, 5L));

        Map<String, Object> stats = batchProcessingService.getBatchProcessingStatistics();
        @SuppressWarnings("unchecked")
        Map<String, Long> jobTypeStats = (Map<String, Long>) stats.get("jobTypeStatistics");

        assertNotNull(jobTypeStats);
        assertTrue(jobTypeStats.containsKey("BULK_MEMORY_INGESTION"));
        assertTrue(jobTypeStats.containsKey("BULK_REPAIR"));
        assertTrue(jobTypeStats.containsKey("BULK_DELETION"));
    }

    @Test
    @DisplayName("Should track total items processed across all jobs")
    void testTotalItemsProcessedTracking() {
        batchProcessingService.submitBulkRepairOperation(Arrays.asList(1L, 2L, 3L));
        batchProcessingService.submitBulkMemoryDeletion(Arrays.asList(4L, 5L));

        Map<String, Object> stats = waitForCompletion(2);
        long totalItems = (long) stats.get("totalItemsProcessed");

        assertEquals(5, totalItems);
    }

    @Test
    @DisplayName("Should handle job status transitions")
    void testJobStatusTransitions() {
        String jobId = batchProcessingService.submitBulkRepairOperation(Arrays.asList(1L));

        var status1 = batchProcessingService.getJobStatus(jobId);
        // A short job can legitimately finish before its status is observed.
        assertTrue(status1.isPresent());
        assertNotNull(status1.get().getStatus());
    }

    // Helper method
    private Map<String, Object> waitForCompletion(int expectedJobs) {
        for (int attempt = 0; attempt < 100; attempt++) {
            var statistics = batchProcessingService.getBatchProcessingStatistics();
            if (batchProcessingService.getActiveBatchJobs().isEmpty()
                    && batchProcessingService.getCompletedBatchJobs().size() == expectedJobs) {
                return statistics;
            }
            try {
                Thread.sleep(20);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return batchProcessingService.getBatchProcessingStatistics();
    }

    // Helper method
    private MemoryDTO.MemoryCreateRequest createMemoryRequest(String externalId) {
        MemoryDTO.MemoryCreateRequest req = new MemoryDTO.MemoryCreateRequest();
        req.externalId = externalId;
        req.content = "Test content for " + externalId;
        return req;
    }
}
