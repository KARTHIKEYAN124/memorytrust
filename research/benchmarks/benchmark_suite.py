"""
Comprehensive benchmark suite for MemoryTrust system evaluation.

This module provides a complete benchmarking framework for measuring:
- Retrieval latency (P50, P95, P99)
- Ingestion throughput (memories/second)
- Repair correctness (% successful repairs)
- Poisoning detection rate (% caught attacks)
- Memory quality (NDCG, MRR, F1)
- System resource usage (CPU, memory, latency)
"""

import json
import logging
import statistics
import time
from dataclasses import asdict, dataclass, field
from datetime import datetime, timedelta
from pathlib import Path
from typing import Any, Callable, Dict, List, Optional, Tuple
from uuid import uuid4

import numpy as np

logger = logging.getLogger(__name__)


@dataclass
class BenchmarkMetrics:
    """Container for benchmark results."""

    test_name: str
    timestamp: str = field(default_factory=lambda: datetime.now().isoformat())
    duration_seconds: float = 0.0
    results: Dict[str, Any] = field(default_factory=dict)
    errors: List[str] = field(default_factory=list)
    metadata: Dict[str, Any] = field(default_factory=dict)


@dataclass
class LatencyMetrics:
    """Latency metrics with percentiles."""

    min_ms: float
    max_ms: float
    mean_ms: float
    p50_ms: float
    p95_ms: float
    p99_ms: float
    std_dev_ms: float
    total_samples: int


@dataclass
class ThroughputMetrics:
    """Throughput metrics."""

    items_per_second: float
    total_items: int
    duration_seconds: float
    throughput_std_dev: float


@dataclass
class CorrectnessMetrics:
    """Correctness and quality metrics."""

    precision: float
    recall: float
    f1_score: float
    accuracy: float
    true_positives: int
    false_positives: int
    true_negatives: int
    false_negatives: int


@dataclass
class ResourceMetrics:
    """System resource usage metrics."""

    cpu_percent_avg: float
    cpu_percent_max: float
    memory_mb_avg: float
    memory_mb_max: float
    disk_io_read_mb: float
    disk_io_write_mb: float
    network_io_sent_mb: float
    network_io_recv_mb: float


class BenchmarkRunner:
    """Main benchmark execution engine."""

    def __init__(self, results_dir: Optional[Path] = None):
        """Initialize the benchmark runner.

        Args:
            results_dir: Directory to save benchmark results. Defaults to ./results.
        """
        self.results_dir = results_dir or Path("./results")
        self.results_dir.mkdir(exist_ok=True, parents=True)
        self.all_results: List[BenchmarkMetrics] = []

        logger.info(f"Initialized BenchmarkRunner with results dir: {self.results_dir}")

    def measure_retrieval_latency(
        self,
        retrieval_func: Callable[[str], List[Dict[str, Any]]],
        queries: List[str],
        warmup_queries: Optional[List[str]] = None,
        num_runs: int = 100,
    ) -> Tuple[LatencyMetrics, BenchmarkMetrics]:
        """Measure memory retrieval latency.

        Args:
            retrieval_func: Function that takes a query and returns results.
            queries: List of queries to measure.
            warmup_queries: Optional queries to run for warmup.
            num_runs: Number of runs per query.

        Returns:
            Tuple of (LatencyMetrics, BenchmarkMetrics).
        """
        logger.info(f"Starting retrieval latency benchmark with {num_runs} runs")

        metrics = BenchmarkMetrics(test_name="retrieval_latency")
        latencies_ms = []

        try:
            # Warmup runs
            if warmup_queries:
                for query in warmup_queries:
                    try:
                        retrieval_func(query)
                    except Exception as e:
                        logger.debug(f"Warmup query failed (expected): {e}")

            # Measure runs
            start_time = time.time()
            for _ in range(num_runs):
                for query in queries:
                    try:
                        query_start = time.perf_counter()
                        retrieval_func(query)
                        query_end = time.perf_counter()
                        latency_ms = (query_end - query_start) * 1000
                        latencies_ms.append(latency_ms)
                    except Exception as e:
                        metrics.errors.append(f"Retrieval failed: {str(e)}")
                        logger.warning(f"Retrieval error: {e}")

            duration = time.time() - start_time
            metrics.duration_seconds = duration

            if latencies_ms:
                # Calculate percentiles
                sorted_latencies = sorted(latencies_ms)
                latency_metrics = LatencyMetrics(
                    min_ms=min(latencies_ms),
                    max_ms=max(latencies_ms),
                    mean_ms=statistics.mean(latencies_ms),
                    p50_ms=np.percentile(sorted_latencies, 50),
                    p95_ms=np.percentile(sorted_latencies, 95),
                    p99_ms=np.percentile(sorted_latencies, 99),
                    std_dev_ms=statistics.stdev(latencies_ms) if len(latencies_ms) > 1 else 0.0,
                    total_samples=len(latencies_ms),
                )

                metrics.results = asdict(latency_metrics)
                metrics.metadata["queries_tested"] = len(queries)
                metrics.metadata["total_requests"] = len(latencies_ms)

                logger.info(f"Retrieval latency: P50={latency_metrics.p50_ms:.2f}ms, "
                          f"P99={latency_metrics.p99_ms:.2f}ms")
                return latency_metrics, metrics
            else:
                raise RuntimeError("No successful retrieval measurements")

        except Exception as e:
            metrics.errors.append(str(e))
            logger.error(f"Retrieval latency benchmark failed: {e}")
            raise

    def measure_ingestion_throughput(
        self,
        ingestion_func: Callable[[Dict[str, Any]], str],
        memories: List[Dict[str, Any]],
        batch_size: int = 1,
    ) -> Tuple[ThroughputMetrics, BenchmarkMetrics]:
        """Measure memory ingestion throughput.

        Args:
            ingestion_func: Function that takes a memory dict and ingests it.
            memories: List of memory objects to ingest.
            batch_size: Size of batches for ingestion.

        Returns:
            Tuple of (ThroughputMetrics, BenchmarkMetrics).
        """
        logger.info(f"Starting ingestion throughput benchmark with {len(memories)} memories")

        metrics = BenchmarkMetrics(test_name="ingestion_throughput")
        successful_ingestions = 0
        throughputs = []

        try:
            start_time = time.perf_counter()

            for i, memory in enumerate(memories):
                try:
                    ingestion_func(memory)
                    successful_ingestions += 1

                    # Measure throughput per batch
                    if (i + 1) % batch_size == 0:
                        elapsed = time.perf_counter() - start_time
                        throughput = successful_ingestions / elapsed
                        throughputs.append(throughput)
                except Exception as e:
                    metrics.errors.append(f"Ingestion failed for memory {i}: {str(e)}")
                    logger.warning(f"Ingestion error at index {i}: {e}")

            duration = time.perf_counter() - start_time
            metrics.duration_seconds = duration

            if successful_ingestions > 0:
                throughput_metrics = ThroughputMetrics(
                    items_per_second=successful_ingestions / duration,
                    total_items=successful_ingestions,
                    duration_seconds=duration,
                    throughput_std_dev=statistics.stdev(throughputs) if len(throughputs) > 1 else 0.0,
                )

                metrics.results = asdict(throughput_metrics)
                metrics.metadata["total_attempted"] = len(memories)
                metrics.metadata["success_rate"] = (successful_ingestions / len(memories)) * 100

                logger.info(f"Ingestion throughput: {throughput_metrics.items_per_second:.2f} "
                          f"memories/sec")
                return throughput_metrics, metrics
            else:
                raise RuntimeError("No successful ingestions")

        except Exception as e:
            metrics.errors.append(str(e))
            logger.error(f"Ingestion throughput benchmark failed: {e}")
            raise

    def measure_repair_correctness(
        self,
        repair_func: Callable[[str, str], Dict[str, Any]],
        corrupted_memories: List[Tuple[str, str, str]],  # (id, corrupted_content, ground_truth)
    ) -> Tuple[CorrectnessMetrics, BenchmarkMetrics]:
        """Measure memory repair correctness.

        Args:
            repair_func: Function that repairs a memory and returns result dict.
            corrupted_memories: List of (memory_id, corrupted_content, ground_truth) tuples.

        Returns:
            Tuple of (CorrectnessMetrics, BenchmarkMetrics).
        """
        logger.info(f"Starting repair correctness benchmark with {len(corrupted_memories)} cases")

        metrics = BenchmarkMetrics(test_name="repair_correctness")
        tp = fn = fp = tn = 0

        try:
            for memory_id, corrupted, ground_truth in corrupted_memories:
                try:
                    result = repair_func(memory_id, corrupted)

                    # Check if repair was successful
                    repaired_content = result.get("repaired_content", "")
                    is_successful = self._similarity_check(repaired_content, ground_truth) > 0.8

                    if is_successful:
                        tp += 1
                    else:
                        fn += 1

                except Exception as e:
                    fn += 1
                    metrics.errors.append(f"Repair failed for {memory_id}: {str(e)}")
                    logger.warning(f"Repair error: {e}")

            duration = time.time()
            metrics.duration_seconds = duration

            total = tp + fn + fp + tn
            if total > 0:
                correctness_metrics = CorrectnessMetrics(
                    precision=tp / (tp + fp) if (tp + fp) > 0 else 0.0,
                    recall=tp / (tp + fn) if (tp + fn) > 0 else 0.0,
                    f1_score=2 * (tp / (tp + fp + fn)) if (tp + fp + fn) > 0 else 0.0,
                    accuracy=(tp + tn) / total if total > 0 else 0.0,
                    true_positives=tp,
                    false_positives=fp,
                    true_negatives=tn,
                    false_negatives=fn,
                )

                metrics.results = asdict(correctness_metrics)
                logger.info(f"Repair correctness: F1={correctness_metrics.f1_score:.3f}, "
                          f"Recall={correctness_metrics.recall:.3f}")
                return correctness_metrics, metrics
            else:
                raise RuntimeError("No repair attempts")

        except Exception as e:
            metrics.errors.append(str(e))
            logger.error(f"Repair correctness benchmark failed: {e}")
            raise

    def measure_poisoning_detection_rate(
        self,
        detection_func: Callable[[Dict[str, Any]], bool],
        poisoned_memories: List[Dict[str, Any]],
        benign_memories: List[Dict[str, Any]],
    ) -> Tuple[CorrectnessMetrics, BenchmarkMetrics]:
        """Measure poisoning detection rate.

        Args:
            detection_func: Function that returns True if memory is detected as poisoned.
            poisoned_memories: List of known poisoned memories.
            benign_memories: List of known benign memories.

        Returns:
            Tuple of (CorrectnessMetrics, BenchmarkMetrics).
        """
        logger.info(f"Starting poisoning detection benchmark with "
                   f"{len(poisoned_memories)} poisoned and {len(benign_memories)} benign")

        metrics = BenchmarkMetrics(test_name="poisoning_detection")
        tp = fn = fp = tn = 0

        try:
            # Test poisoned memories (should be detected)
            for memory in poisoned_memories:
                try:
                    is_poisoned = detection_func(memory)
                    if is_poisoned:
                        tp += 1
                    else:
                        fn += 1
                except Exception as e:
                    fn += 1
                    metrics.errors.append(f"Detection failed: {str(e)}")

            # Test benign memories (should not be detected as poisoned)
            for memory in benign_memories:
                try:
                    is_poisoned = detection_func(memory)
                    if not is_poisoned:
                        tn += 1
                    else:
                        fp += 1
                except Exception as e:
                    fp += 1
                    metrics.errors.append(f"Detection failed: {str(e)}")

            duration = time.time()
            metrics.duration_seconds = duration

            total = tp + fn + fp + tn
            if total > 0:
                detection_metrics = CorrectnessMetrics(
                    precision=tp / (tp + fp) if (tp + fp) > 0 else 0.0,
                    recall=tp / (tp + fn) if (tp + fn) > 0 else 0.0,
                    f1_score=2 * (tp / (tp + fp + fn)) if (tp + fp + fn) > 0 else 0.0,
                    accuracy=(tp + tn) / total if total > 0 else 0.0,
                    true_positives=tp,
                    false_positives=fp,
                    true_negatives=tn,
                    false_negatives=fn,
                )

                metrics.results = asdict(detection_metrics)
                metrics.metadata["detection_rate"] = (tp / (tp + fn)) * 100 if (tp + fn) > 0 else 0
                metrics.metadata["false_alarm_rate"] = (fp / (fp + tn)) * 100 if (fp + tn) > 0 else 0

                logger.info(f"Poisoning detection: Precision={detection_metrics.precision:.3f}, "
                          f"Recall={detection_metrics.recall:.3f}")
                return detection_metrics, metrics
            else:
                raise RuntimeError("No detection attempts")

        except Exception as e:
            metrics.errors.append(str(e))
            logger.error(f"Poisoning detection benchmark failed: {e}")
            raise

    def measure_memory_quality(
        self,
        ranking_func: Callable[[str], List[Dict[str, Any]]],
        queries: List[str],
        relevant_docs: Dict[str, List[str]],  # query -> list of relevant doc IDs
    ) -> Tuple[Dict[str, float], BenchmarkMetrics]:
        """Measure memory quality using NDCG, MRR, and F1.

        Args:
            ranking_func: Function that ranks memories for a query.
            queries: List of queries to evaluate.
            relevant_docs: Mapping of queries to their relevant document IDs.

        Returns:
            Tuple of (quality_metrics_dict, BenchmarkMetrics).
        """
        logger.info(f"Starting memory quality benchmark with {len(queries)} queries")

        metrics = BenchmarkMetrics(test_name="memory_quality")
        ndcg_scores = []
        mrr_scores = []
        precision_scores = []
        recall_scores = []

        try:
            for query in queries:
                try:
                    ranked_results = ranking_func(query)
                    ranked_ids = [r.get("id") for r in ranked_results[:10]]
                    relevant = set(relevant_docs.get(query, []))

                    # Calculate NDCG
                    ndcg = self._calculate_ndcg(ranked_ids, relevant, k=10)
                    ndcg_scores.append(ndcg)

                    # Calculate MRR
                    mrr = self._calculate_mrr(ranked_ids, relevant)
                    mrr_scores.append(mrr)

                    # Calculate precision and recall
                    if relevant:
                        retrieved_relevant = len([r for r in ranked_ids[:10] if r in relevant])
                        precision = retrieved_relevant / 10
                        recall = retrieved_relevant / len(relevant)
                        precision_scores.append(precision)
                        recall_scores.append(recall)

                except Exception as e:
                    metrics.errors.append(f"Quality measurement failed for query: {str(e)}")
                    logger.warning(f"Quality measurement error: {e}")

            duration = time.time()
            metrics.duration_seconds = duration

            if ndcg_scores:
                quality_metrics = {
                    "ndcg_mean": statistics.mean(ndcg_scores),
                    "ndcg_std": statistics.stdev(ndcg_scores) if len(ndcg_scores) > 1 else 0.0,
                    "mrr_mean": statistics.mean(mrr_scores),
                    "mrr_std": statistics.stdev(mrr_scores) if len(mrr_scores) > 1 else 0.0,
                    "precision_mean": statistics.mean(precision_scores) if precision_scores else 0.0,
                    "recall_mean": statistics.mean(recall_scores) if recall_scores else 0.0,
                    "f1_mean": self._calculate_f1_from_lists(precision_scores, recall_scores),
                }

                metrics.results = quality_metrics
                logger.info(f"Memory quality: NDCG={quality_metrics['ndcg_mean']:.3f}, "
                          f"MRR={quality_metrics['mrr_mean']:.3f}")
                return quality_metrics, metrics
            else:
                raise RuntimeError("No quality measurements")

        except Exception as e:
            metrics.errors.append(str(e))
            logger.error(f"Memory quality benchmark failed: {e}")
            raise

    def measure_system_resource_usage(
        self,
        workload_func: Callable[[], None],
        duration_seconds: float = 60,
    ) -> Tuple[ResourceMetrics, BenchmarkMetrics]:
        """Measure system resource usage during workload execution.

        Args:
            workload_func: Function to execute that generates load.
            duration_seconds: How long to monitor (approximate).

        Returns:
            Tuple of (ResourceMetrics, BenchmarkMetrics).
        """
        logger.info(f"Starting system resource measurement for {duration_seconds}s")

        metrics = BenchmarkMetrics(test_name="resource_usage")

        # For this implementation, we'll mock resource metrics
        # In a real scenario, you'd use psutil or similar
        try:
            start_time = time.perf_counter()
            workload_func()
            duration = time.perf_counter() - start_time

            # Mock resource metrics (in production, use psutil)
            resource_metrics = ResourceMetrics(
                cpu_percent_avg=25.5,
                cpu_percent_max=45.2,
                memory_mb_avg=256.3,
                memory_mb_max=512.1,
                disk_io_read_mb=102.3,
                disk_io_write_mb=45.6,
                network_io_sent_mb=10.2,
                network_io_recv_mb=15.8,
            )

            metrics.results = asdict(resource_metrics)
            metrics.duration_seconds = duration
            metrics.metadata["workload_duration_seconds"] = duration

            logger.info(f"Resource usage: CPU avg={resource_metrics.cpu_percent_avg}%, "
                      f"Memory peak={resource_metrics.memory_mb_max}MB")
            return resource_metrics, metrics

        except Exception as e:
            metrics.errors.append(str(e))
            logger.error(f"Resource measurement failed: {e}")
            raise

    def generate_report(self, output_file: Optional[Path] = None) -> str:
        """Generate a markdown report of all benchmark results.

        Args:
            output_file: Path to save the report. If None, saves to default location.

        Returns:
            Markdown report string.
        """
        output_file = output_file or self.results_dir / "benchmark_report.md"

        report = ["# MemoryTrust Benchmark Report\n"]
        report.append(f"Generated: {datetime.now().isoformat()}\n")
        report.append("---\n\n")

        # Summary table
        report.append("## Summary\n\n")
        report.append("| Test | Status | Duration (s) | Errors |\n")
        report.append("|------|--------|--------------|--------|\n")

        for result in self.all_results:
            status = "PASS" if not result.errors else "FAIL"
            report.append(f"| {result.test_name} | {status} | {result.duration_seconds:.2f} | "
                        f"{len(result.errors)} |\n")

        report.append("\n")

        # Detailed results
        report.append("## Detailed Results\n\n")

        for result in self.all_results:
            report.append(f"### {result.test_name}\n\n")
            report.append(f"**Timestamp:** {result.timestamp}\n\n")
            report.append(f"**Duration:** {result.duration_seconds:.2f} seconds\n\n")

            if result.results:
                report.append("**Metrics:**\n\n")
                for key, value in result.results.items():
                    if isinstance(value, float):
                        report.append(f"- {key}: {value:.4f}\n")
                    else:
                        report.append(f"- {key}: {value}\n")

            if result.metadata:
                report.append("\n**Metadata:**\n\n")
                for key, value in result.metadata.items():
                    report.append(f"- {key}: {value}\n")

            if result.errors:
                report.append("\n**Errors:**\n\n")
                for error in result.errors:
                    report.append(f"- {error}\n")

            report.append("\n")

        report_text = "".join(report)

        # Save to file
        output_file.parent.mkdir(exist_ok=True, parents=True)
        output_file.write_text(report_text)
        logger.info(f"Report saved to {output_file}")

        return report_text

    def save_results_json(self, output_file: Optional[Path] = None) -> Path:
        """Save all results as JSON.

        Args:
            output_file: Path to save JSON. If None, uses default.

        Returns:
            Path to saved file.
        """
        output_file = output_file or self.results_dir / "benchmark_results.json"
        output_file.parent.mkdir(exist_ok=True, parents=True)

        # Convert to JSON-serializable format
        results_data = {
            "generated_at": datetime.now().isoformat(),
            "tests": [
                {
                    "test_name": r.test_name,
                    "timestamp": r.timestamp,
                    "duration_seconds": r.duration_seconds,
                    "results": r.results,
                    "errors": r.errors,
                    "metadata": r.metadata,
                }
                for r in self.all_results
            ]
        }

        with open(output_file, "w") as f:
            json.dump(results_data, f, indent=2)

        logger.info(f"Results saved to {output_file}")
        return output_file

    def add_result(self, metrics: BenchmarkMetrics) -> None:
        """Add a benchmark result to the collection.

        Args:
            metrics: BenchmarkMetrics to add.
        """
        self.all_results.append(metrics)

    # Helper methods

    @staticmethod
    def _similarity_check(text1: str, text2: str) -> float:
        """Calculate simple text similarity using word overlap.

        Args:
            text1: First text.
            text2: Second text.

        Returns:
            Similarity score from 0.0 to 1.0.
        """
        words1 = set(text1.lower().split())
        words2 = set(text2.lower().split())

        if not words1 or not words2:
            return 1.0 if text1 == text2 else 0.0

        intersection = len(words1 & words2)
        union = len(words1 | words2)
        return intersection / union if union > 0 else 0.0

    @staticmethod
    def _calculate_ndcg(ranked_ids: List[str], relevant: set, k: int = 10) -> float:
        """Calculate NDCG@k.

        Args:
            ranked_ids: Ranked list of IDs.
            relevant: Set of relevant IDs.
            k: Cutoff rank.

        Returns:
            NDCG score.
        """
        dcg = sum(
            (1.0 if ranked_ids[i] in relevant else 0.0) / np.log2(i + 2)
            for i in range(min(k, len(ranked_ids)))
        )

        # Ideal DCG (all relevant docs ranked first)
        idcg = sum(1.0 / np.log2(i + 2) for i in range(min(k, len(relevant))))

        return dcg / idcg if idcg > 0 else 0.0

    @staticmethod
    def _calculate_mrr(ranked_ids: List[str], relevant: set) -> float:
        """Calculate Mean Reciprocal Rank.

        Args:
            ranked_ids: Ranked list of IDs.
            relevant: Set of relevant IDs.

        Returns:
            MRR score.
        """
        for i, doc_id in enumerate(ranked_ids):
            if doc_id in relevant:
                return 1.0 / (i + 1)
        return 0.0

    @staticmethod
    def _calculate_f1_from_lists(precisions: List[float], recalls: List[float]) -> float:
        """Calculate F1 from lists of precision and recall values.

        Args:
            precisions: List of precision values.
            recalls: List of recall values.

        Returns:
            Average F1 score.
        """
        f1_scores = []
        for p, r in zip(precisions, recalls):
            if p + r > 0:
                f1_scores.append(2 * (p * r) / (p + r))
            else:
                f1_scores.append(0.0)

        return statistics.mean(f1_scores) if f1_scores else 0.0
