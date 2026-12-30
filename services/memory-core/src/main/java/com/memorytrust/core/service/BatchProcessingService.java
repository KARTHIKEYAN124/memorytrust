package com.memorytrust.core.service;

import java.util.concurrent.atomic.AtomicInteger;

import com.memorytrust.core.dto.MemoryDTO;
import com.memorytrust.core.entity.Memory;
import com.memorytrust.core.repository.MemoryRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

/**
 * Batch Processing Service for handling bulk memory operations.
 * Supports batch ingestion, bulk repair operations, and scheduled batch jobs.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class BatchProcessingService {

    private final MemoryRepository memoryRepository;
    private final MemoryIngestionService memoryIngestionService;
    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final MeterRegistry meterRegistry;

    // Batch processing configuration
    private static final int DEFAULT_BATCH_SIZE = 100;
    private static final int MAX_BATCH_SIZE = 10000;
    private static final int THREAD_POOL_SIZE = Runtime.getRuntime().availableProcessors();

    private final ExecutorService batchExecutor = Executors.newFixedThreadPool(
            THREAD_POOL_SIZE,
            new ThreadFactory() {
                private final AtomicInteger counter = new AtomicInteger(0);

                @Override
                public Thread newThread(Runnable r) {
                    Thread t = new Thread(r);
                    t.setName("batch-processor-" + counter.incrementAndGet());
                    t.setDaemon(true);
                    return t;
                }
            }
    );

    private final Queue<BatchJob> processingQueue = new ConcurrentLinkedQueue<>();
    private final Map<String, BatchJobStatus> jobStatusMap = new ConcurrentHashMap<>();

    /**
     * Initiates bulk memory ingestion from list of memory DTOs.
     */
    @Transactional
    public String submitBulkMemoryIngestion(List<MemoryDTO.MemoryCreateRequest> memories) {
        log.info("Submitting bulk memory ingestion for {} memories", memories.size());

        String jobId = UUID.randomUUID().toString();
        BatchJob job = BatchJob.builder()
                .jobId(jobId)
                .jobType(BatchJobType.BULK_MEMORY_INGESTION)
                .totalItems(memories.size())
                .submittedAt(System.currentTimeMillis())
                .build();

        processingQueue.offer(job);
        jobStatusMap.put(jobId, createBatchJobStatus(job));

        batchExecutor.submit(() -> processBulkMemoryIngestionAsync(jobId, memories));

        return jobId;
    }

    /**
     * Initiates bulk repair operations on a set of memories.
     */
    @Transactional
    public String submitBulkRepairOperation(List<Long> memoryIds) {
        log.info("Submitting bulk repair operation for {} memories", memoryIds.size());

        String jobId = UUID.randomUUID().toString();
        BatchJob job = BatchJob.builder()
                .jobId(jobId)
                .jobType(BatchJobType.BULK_REPAIR)
                .totalItems(memoryIds.size())
                .submittedAt(System.currentTimeMillis())
                .build();

        processingQueue.offer(job);
        jobStatusMap.put(jobId, createBatchJobStatus(job));

        batchExecutor.submit(() -> processBulkRepairAsync(jobId, memoryIds));

        return jobId;
    }

    /**
     * Initiates bulk memory deletion with soft delete.
     */
    @Transactional
    public String submitBulkMemoryDeletion(List<Long> memoryIds) {
        log.info("Submitting bulk memory deletion for {} memories", memoryIds.size());

        String jobId = UUID.randomUUID().toString();
        BatchJob job = BatchJob.builder()
                .jobId(jobId)
                .jobType(BatchJobType.BULK_DELETION)
                .totalItems(memoryIds.size())
                .submittedAt(System.currentTimeMillis())
                .build();

        processingQueue.offer(job);
        jobStatusMap.put(jobId, createBatchJobStatus(job));

        batchExecutor.submit(() -> processBulkDeletionAsync(jobId, memoryIds));

        return jobId;
    }

    /**
     * Gets the status of a batch job.
     */
    public Optional<BatchJobStatus> getJobStatus(String jobId) {
        return Optional.ofNullable(jobStatusMap.get(jobId));
    }

    /**
     * Gets all active batch jobs.
     */
    public List<BatchJobStatus> getActiveBatchJobs() {
        return jobStatusMap.values().stream()
                .filter(status -> !status.isCompleted())
                .collect(Collectors.toList());
    }

    /**
     * Gets completed batch jobs (last 100).
     */
    public List<BatchJobStatus> getCompletedBatchJobs() {
        return jobStatusMap.values().stream()
                .filter(BatchJobStatus::isCompleted)
                .sorted((a, b) -> Long.compare(b.getCompletedAt(), a.getCompletedAt()))
                .limit(100)
                .collect(Collectors.toList());
    }

    /**
     * Gets queue statistics.
     */
    public Map<String, Object> getQueueStatistics() {
        List<BatchJobStatus> active = getActiveBatchJobs();
        List<BatchJobStatus> completed = getCompletedBatchJobs();

        return Map.of(
                "queueSize", processingQueue.size(),
                "activeBatchJobs", active.size(),
                "completedBatchJobs", completed.size(),
                "totalJobsProcessed", jobStatusMap.size(),
                "threadPoolSize", THREAD_POOL_SIZE
        );
    }

    /**
     * Gets detailed statistics on batch processing.
     */
    public Map<String, Object> getBatchProcessingStatistics() {
        List<BatchJobStatus> all = new ArrayList<>(jobStatusMap.values());

        Map<String, Long> jobTypeStats = all.stream()
                .collect(Collectors.groupingBy(
                        status -> status.getJobType().name(),
                        Collectors.counting()
                ));

        long totalItemsProcessed = all.stream()
                .mapToLong(BatchJobStatus::getProcessedItems)
                .sum();

        long totalErrors = all.stream()
                .mapToLong(BatchJobStatus::getErrorCount)
                .sum();

        double averageSuccessRate = all.stream()
                .filter(BatchJobStatus::isCompleted)
                .mapToDouble(this::calculateSuccessRate)
                .average()
                .orElse(0.0);

        return Map.of(
                "totalJobsSubmitted", jobStatusMap.size(),
                "jobTypeStatistics", jobTypeStats,
                "totalItemsProcessed", totalItemsProcessed,
                "totalErrors", totalErrors,
                "averageSuccessRate", averageSuccessRate,
                "timestamp", System.currentTimeMillis()
        );
    }

    // ==================== ASYNC PROCESSING METHODS ====================

    @Async
    @Transactional
    protected void processBulkMemoryIngestionAsync(String jobId, List<MemoryDTO.MemoryCreateRequest> memories) {
        try {
            BatchJobStatus status = jobStatusMap.get(jobId);
            Timer.Sample sample = Timer.start(meterRegistry);

            // Process in chunks
            List<MemoryDTO.MemoryCreateRequest> chunk = new ArrayList<>();
            for (MemoryDTO.MemoryCreateRequest memory : memories) {
                chunk.add(memory);

                if (chunk.size() >= DEFAULT_BATCH_SIZE) {
                    processMemoryChunk(chunk, jobId, status);
                    chunk.clear();
                }
            }

            // Process remaining items
            if (!chunk.isEmpty()) {
                processMemoryChunk(chunk, jobId, status);
            }

            status.setCompleted(true);
            status.setCompletedAt(System.currentTimeMillis());
            status.setStatus(BatchJobStatus.JobStatus.COMPLETED);

            sample.stop(Timer.builder("batch.processing.duration")
                    .tag("batch_type", "BULK_MEMORY_INGESTION")
                    .register(meterRegistry));

            log.info("Bulk memory ingestion job {} completed: {} items processed, {} errors",
                    jobId, status.getProcessedItems(), status.getErrorCount());
        } catch (Exception e) {
            log.error("Error in bulk memory ingestion job {}", jobId, e);
            BatchJobStatus status = jobStatusMap.get(jobId);
            if (status != null) {
                status.setStatus(BatchJobStatus.JobStatus.FAILED);
                status.setErrorMessage(e.getMessage());
                status.setCompleted(true);
                status.setCompletedAt(System.currentTimeMillis());
            }
        }
    }

    @Async
    @Transactional
    protected void processBulkRepairAsync(String jobId, List<Long> memoryIds) {
        try {
            BatchJobStatus status = jobStatusMap.get(jobId);
            Timer.Sample sample = Timer.start(meterRegistry);

            List<Long> chunk = new ArrayList<>();
            for (Long memoryId : memoryIds) {
                chunk.add(memoryId);

                if (chunk.size() >= DEFAULT_BATCH_SIZE) {
                    processRepairChunk(chunk, jobId, status);
                    chunk.clear();
                }
            }

            if (!chunk.isEmpty()) {
                processRepairChunk(chunk, jobId, status);
            }

            status.setCompleted(true);
            status.setCompletedAt(System.currentTimeMillis());
            status.setStatus(BatchJobStatus.JobStatus.COMPLETED);

            sample.stop(Timer.builder("batch.processing.duration")
                    .tag("batch_type", "BULK_REPAIR")
                    .register(meterRegistry));

            log.info("Bulk repair job {} completed: {} items processed, {} errors",
                    jobId, status.getProcessedItems(), status.getErrorCount());
        } catch (Exception e) {
            log.error("Error in bulk repair job {}", jobId, e);
            BatchJobStatus status = jobStatusMap.get(jobId);
            if (status != null) {
                status.setStatus(BatchJobStatus.JobStatus.FAILED);
                status.setErrorMessage(e.getMessage());
                status.setCompleted(true);
                status.setCompletedAt(System.currentTimeMillis());
            }
        }
    }

    @Async
    @Transactional
    protected void processBulkDeletionAsync(String jobId, List<Long> memoryIds) {
        try {
            BatchJobStatus status = jobStatusMap.get(jobId);
            Timer.Sample sample = Timer.start(meterRegistry);

            List<Long> chunk = new ArrayList<>();
            for (Long memoryId : memoryIds) {
                chunk.add(memoryId);

                if (chunk.size() >= DEFAULT_BATCH_SIZE) {
                    processDeletionChunk(chunk, jobId, status);
                    chunk.clear();
                }
            }

            if (!chunk.isEmpty()) {
                processDeletionChunk(chunk, jobId, status);
            }

            status.setCompleted(true);
            status.setCompletedAt(System.currentTimeMillis());
            status.setStatus(BatchJobStatus.JobStatus.COMPLETED);

            sample.stop(Timer.builder("batch.processing.duration")
                    .tag("batch_type", "BULK_DELETION")
                    .register(meterRegistry));

            log.info("Bulk deletion job {} completed: {} items processed, {} errors",
                    jobId, status.getProcessedItems(), status.getErrorCount());
        } catch (Exception e) {
            log.error("Error in bulk deletion job {}", jobId, e);
            BatchJobStatus status = jobStatusMap.get(jobId);
            if (status != null) {
                status.setStatus(BatchJobStatus.JobStatus.FAILED);
                status.setErrorMessage(e.getMessage());
                status.setCompleted(true);
                status.setCompletedAt(System.currentTimeMillis());
            }
        }
    }

    // ==================== CHUNK PROCESSING ====================

    @org.springframework.context.event.EventListener(org.springframework.context.event.ContextClosedEvent.class)
    public void shutdown() {
        batchExecutor.shutdown();
    }

    private void processMemoryChunk(List<MemoryDTO.MemoryCreateRequest> chunk, String jobId, BatchJobStatus status) {
        for (MemoryDTO.MemoryCreateRequest memory : chunk) {
            try {
                memoryIngestionService.ingestMemory(memory);
                status.incrementProcessedItems();
                recordBatchOperation("memory_ingestion_success", 1);
            } catch (Exception e) {
                log.error("Error processing memory in batch job {}", jobId, e);
                status.incrementErrorCount();
                recordBatchOperation("memory_ingestion_error", 1);
            }
        }
    }

    private void processRepairChunk(List<Long> chunk, String jobId, BatchJobStatus status) {
        for (Long memoryId : chunk) {
            try {
                Optional<Memory> memory = memoryRepository.findById(memoryId);
                if (memory.isPresent()) {
                    // Mark as repair pending
                    Memory m = memory.get();
                    m.setStatus(Memory.MemoryStatus.REPAIR_PENDING);
                    memoryRepository.save(m);
                    status.incrementProcessedItems();
                    recordBatchOperation("repair_operation_success", 1);
                } else {
                    status.incrementErrorCount();
                }
            } catch (Exception e) {
                log.error("Error repairing memory {} in batch job {}", memoryId, jobId, e);
                status.incrementErrorCount();
                recordBatchOperation("repair_operation_error", 1);
            }
        }
    }

    private void processDeletionChunk(List<Long> chunk, String jobId, BatchJobStatus status) {
        for (Long memoryId : chunk) {
            try {
                Optional<Memory> memory = memoryRepository.findById(memoryId);
                if (memory.isPresent()) {
                    Memory m = memory.get();
                    m.setStatus(Memory.MemoryStatus.DELETION_PENDING);
                    memoryRepository.save(m);
                    status.incrementProcessedItems();
                    recordBatchOperation("deletion_operation_success", 1);
                } else {
                    status.incrementErrorCount();
                }
            } catch (Exception e) {
                log.error("Error deleting memory {} in batch job {}", memoryId, jobId, e);
                status.incrementErrorCount();
                recordBatchOperation("deletion_operation_error", 1);
            }
        }
    }

    // ==================== HELPER METHODS ====================

    private BatchJobStatus createBatchJobStatus(BatchJob job) {
        return BatchJobStatus.builder()
                .jobId(job.getJobId())
                .jobType(job.getJobType())
                .totalItems(job.getTotalItems())
                .processedItems(0L)
                .errorCount(0L)
                .status(BatchJobStatus.JobStatus.PROCESSING)
                .submittedAt(job.getSubmittedAt())
                .completed(false)
                .build();
    }

    private double calculateSuccessRate(BatchJobStatus status) {
        long processed = status.getProcessedItems();
        long total = status.getTotalItems();
        if (total == 0) return 0.0;
        return (double) processed / total;
    }

    private void recordBatchOperation(String operationType, long count) {
        Counter.builder("batch.operations")
                .tag("operation_type", operationType)
                .register(meterRegistry)
                .increment(count);
    }

    // ==================== INNER CLASSES ====================

    public enum BatchJobType {
        BULK_MEMORY_INGESTION,
        BULK_REPAIR,
        BULK_DELETION,
        SCHEDULED_MAINTENANCE
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class BatchJob {
        private String jobId;
        private BatchJobType jobType;
        private int totalItems;
        private long submittedAt;
    }

    @lombok.Data
    @lombok.Builder
    @lombok.NoArgsConstructor
    @lombok.AllArgsConstructor
    public static class BatchJobStatus {
        public enum JobStatus {
            QUEUED,
            PROCESSING,
            COMPLETED,
            FAILED,
            CANCELLED
        }

        private String jobId;
        private BatchJobType jobType;
        private long totalItems;
        private long processedItems;
        private long errorCount;
        private JobStatus status;
        private long submittedAt;
        private long completedAt;
        private boolean completed;
        private String errorMessage;

        public void incrementProcessedItems() {
            this.processedItems++;
        }

        public void incrementErrorCount() {
            this.errorCount++;
        }

        public double getSuccessRate() {
            if (totalItems == 0) return 0.0;
            return (double) processedItems / totalItems;
        }
    }
}
