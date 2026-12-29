"""Research helper functions for benchmarking and analysis."""

import csv
import json
import logging
import time
from datetime import datetime
from pathlib import Path
from typing import Any, Callable, Optional

import numpy as np

from src.logger import get_logger

logger = get_logger(__name__)


class PerformanceBenchmark:
    """Utility for benchmarking service performance."""

    def __init__(self, name: str):
        """Initialize benchmark tracker.

        Args:
            name: Name of the benchmark
        """
        self.name = name
        self.measurements: list[float] = []
        self.start_time: Optional[float] = None

    def __enter__(self):
        """Context manager entry."""
        self.start_time = time.time()
        return self

    def __exit__(self, exc_type, exc_val, exc_tb):
        """Context manager exit."""
        if self.start_time:
            elapsed = (time.time() - self.start_time) * 1000  # milliseconds
            self.measurements.append(elapsed)

    def record(self, duration_ms: float) -> None:
        """Record a measurement.

        Args:
            duration_ms: Duration in milliseconds
        """
        self.measurements.append(duration_ms)

    def get_stats(self) -> dict[str, float]:
        """Get statistics for all measurements.

        Returns:
            Dictionary with min, max, mean, std, median
        """
        if not self.measurements:
            return {}

        arr = np.array(self.measurements)
        return {
            "count": len(self.measurements),
            "min_ms": float(np.min(arr)),
            "max_ms": float(np.max(arr)),
            "mean_ms": float(np.mean(arr)),
            "std_ms": float(np.std(arr)),
            "median_ms": float(np.median(arr)),
            "p95_ms": float(np.percentile(arr, 95)),
            "p99_ms": float(np.percentile(arr, 99)),
        }

    def report(self) -> str:
        """Generate human-readable report.

        Returns:
            Formatted report string
        """
        stats = self.get_stats()
        if not stats:
            return f"Benchmark '{self.name}': No measurements"

        return (
            f"Benchmark: {self.name}\n"
            f"  Count: {stats['count']}\n"
            f"  Mean: {stats['mean_ms']:.2f}ms\n"
            f"  Median: {stats['median_ms']:.2f}ms\n"
            f"  Std Dev: {stats['std_ms']:.2f}ms\n"
            f"  Min: {stats['min_ms']:.2f}ms\n"
            f"  Max: {stats['max_ms']:.2f}ms\n"
            f"  P95: {stats['p95_ms']:.2f}ms\n"
            f"  P99: {stats['p99_ms']:.2f}ms"
        )


class ExperimentLogger:
    """Logger for research experiments."""

    def __init__(self, experiment_name: str, output_dir: str = "./results"):
        """Initialize experiment logger.

        Args:
            experiment_name: Name of the experiment
            output_dir: Directory to save results
        """
        self.experiment_name = experiment_name
        self.output_dir = Path(output_dir)
        self.output_dir.mkdir(parents=True, exist_ok=True)

        self.results: list[dict[str, Any]] = []
        self.start_time = datetime.utcnow()

    def log_result(self, **kwargs) -> None:
        """Log a result row.

        Args:
            **kwargs: Result fields
        """
        entry = {"timestamp": datetime.utcnow().isoformat(), **kwargs}
        self.results.append(entry)

    def save_json(self, suffix: str = "") -> str:
        """Save results as JSON.

        Args:
            suffix: Optional suffix for filename

        Returns:
            Path to saved file
        """
        filename = f"{self.experiment_name}{suffix}.json"
        filepath = self.output_dir / filename

        with open(filepath, "w") as f:
            json.dump(self.results, f, indent=2, default=str)

        logger.info(f"Saved results to {filepath}")
        return str(filepath)

    def save_csv(self, suffix: str = "") -> str:
        """Save results as CSV.

        Args:
            suffix: Optional suffix for filename

        Returns:
            Path to saved file
        """
        if not self.results:
            logger.warning("No results to save")
            return ""

        filename = f"{self.experiment_name}{suffix}.csv"
        filepath = self.output_dir / filename

        fieldnames = set()
        for result in self.results:
            fieldnames.update(result.keys())

        with open(filepath, "w", newline="") as f:
            writer = csv.DictWriter(f, fieldnames=sorted(fieldnames))
            writer.writeheader()
            writer.writerows(self.results)

        logger.info(f"Saved results to {filepath}")
        return str(filepath)

    def get_summary(self) -> dict[str, Any]:
        """Get summary statistics.

        Returns:
            Summary dictionary
        """
        return {
            "experiment_name": self.experiment_name,
            "total_results": len(self.results),
            "start_time": self.start_time.isoformat(),
            "end_time": datetime.utcnow().isoformat(),
            "duration_seconds": (datetime.utcnow() - self.start_time).total_seconds(),
        }


def benchmark_function(
    func: Callable, args: tuple = (), kwargs: Optional[dict] = None, runs: int = 10
) -> dict[str, float]:
    """Benchmark a function multiple times.

    Args:
        func: Function to benchmark
        args: Positional arguments
        kwargs: Keyword arguments
        runs: Number of runs

    Returns:
        Statistics dictionary
    """
    benchmark = PerformanceBenchmark(func.__name__)

    for _ in range(runs):
        with benchmark:
            func(*args, **(kwargs or {}))

    return benchmark.get_stats()


def compare_embeddings_quality(
    embeddings1: list[list[float]],
    embeddings2: list[list[float]],
) -> dict[str, float]:
    """Compare quality of two sets of embeddings.

    Args:
        embeddings1: First set of embeddings
        embeddings2: Second set of embeddings (should be from same content)

    Returns:
        Comparison metrics
    """
    if len(embeddings1) != len(embeddings2):
        raise ValueError("Embedding sets must have same length")

    similarities = []
    for emb1, emb2 in zip(embeddings1, embeddings2):
        # Compute cosine similarity
        arr1 = np.array(emb1)
        arr2 = np.array(emb2)
        similarity = np.dot(arr1, arr2) / (np.linalg.norm(arr1) * np.linalg.norm(arr2))
        similarities.append(similarity)

    similarities = np.array(similarities)
    return {
        "mean_similarity": float(np.mean(similarities)),
        "std_similarity": float(np.std(similarities)),
        "min_similarity": float(np.min(similarities)),
        "max_similarity": float(np.max(similarities)),
    }


def analyze_contradiction_detection_accuracy(
    detected_contradictions: list[tuple[str, str, bool]],
    ground_truth: list[tuple[str, str, bool]],
) -> dict[str, float]:
    """Analyze accuracy of contradiction detection.

    Args:
        detected_contradictions: List of (text1, text2, is_contradiction) tuples
        ground_truth: Ground truth contradictions

    Returns:
        Accuracy metrics
    """
    if len(detected_contradictions) != len(ground_truth):
        raise ValueError("Detected and ground truth must have same length")

    true_positives = 0
    true_negatives = 0
    false_positives = 0
    false_negatives = 0

    for detected, truth in zip(detected_contradictions, ground_truth):
        _, _, detected_contradiction = detected
        _, _, truth_contradiction = truth

        if detected_contradiction and truth_contradiction:
            true_positives += 1
        elif not detected_contradiction and not truth_contradiction:
            true_negatives += 1
        elif detected_contradiction and not truth_contradiction:
            false_positives += 1
        else:
            false_negatives += 1

    total = len(detected_contradictions)
    accuracy = (true_positives + true_negatives) / total if total > 0 else 0

    precision = (
        true_positives / (true_positives + false_positives)
        if (true_positives + false_positives) > 0
        else 0
    )

    recall = (
        true_positives / (true_positives + false_negatives)
        if (true_positives + false_negatives) > 0
        else 0
    )

    f1 = 2 * (precision * recall) / (precision + recall) if (precision + recall) > 0 else 0

    return {
        "accuracy": accuracy,
        "precision": precision,
        "recall": recall,
        "f1_score": f1,
        "true_positives": true_positives,
        "true_negatives": true_negatives,
        "false_positives": false_positives,
        "false_negatives": false_negatives,
    }


def analyze_trust_score_calibration(
    predicted_scores: list[float], actual_correctness: list[bool]
) -> dict[str, float]:
    """Analyze calibration of trust scores.

    Args:
        predicted_scores: Predicted trust scores (0-1)
        actual_correctness: Whether each prediction was correct

    Returns:
        Calibration metrics
    """
    if len(predicted_scores) != len(actual_correctness):
        raise ValueError("Scores and correctness must have same length")

    # Bin predictions into groups
    num_bins = 10
    bins = np.linspace(0, 1, num_bins + 1)

    expected_calibration_error = 0
    max_calibration_error = 0
    rmse_calibration = 0
    total_samples = 0

    for i in range(num_bins):
        mask = (np.array(predicted_scores) >= bins[i]) & (np.array(predicted_scores) < bins[i + 1])

        if np.sum(mask) > 0:
            avg_confidence = np.mean(np.array(predicted_scores)[mask])
            accuracy = np.mean(np.array(actual_correctness)[mask])

            calibration_error = abs(avg_confidence - accuracy)
            expected_calibration_error += calibration_error * np.sum(mask)
            max_calibration_error = max(max_calibration_error, calibration_error)
            rmse_calibration += (calibration_error**2) * np.sum(mask)
            total_samples += np.sum(mask)

    expected_calibration_error = (
        expected_calibration_error / total_samples if total_samples > 0 else 0
    )
    rmse_calibration = np.sqrt(rmse_calibration / total_samples) if total_samples > 0 else 0

    return {
        "expected_calibration_error": expected_calibration_error,
        "max_calibration_error": max_calibration_error,
        "rmse_calibration": rmse_calibration,
    }


if __name__ == "__main__":
    # Example usage
    logger.info("Research helpers module loaded")

    # Example: Benchmark a simple function
    def test_func():
        time.sleep(0.001)

    stats = benchmark_function(test_func, runs=5)
    logger.info(f"Benchmark stats: {stats}")

    # Example: Experiment logging
    exp = ExperimentLogger("test_experiment")
    for i in range(5):
        exp.log_result(iteration=i, score=0.5 + i * 0.1, success=True)

    logger.info(exp.get_summary())
