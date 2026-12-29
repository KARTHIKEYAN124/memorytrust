"""
Comprehensive evaluation metrics for MemoryTrust.

Implements:
- Classification metrics (precision, recall, F1, accuracy)
- Ranking metrics (NDCG, MRR, MAP)
- Latency metrics (percentiles, throughput)
- Error rate calculations
- Statistical significance testing
"""

import logging
from typing import Dict, List, Optional, Tuple

import numpy as np
from scipy import stats

logger = logging.getLogger(__name__)


class MetricsCalculator:
    """Calculate evaluation metrics."""

    @staticmethod
    def precision_recall_f1(
        true_positives: int,
        false_positives: int,
        false_negatives: int,
    ) -> Dict[str, float]:
        """Calculate precision, recall, and F1 score.

        Args:
            true_positives: Number of true positives.
            false_positives: Number of false positives.
            false_negatives: Number of false negatives.

        Returns:
            Dictionary with precision, recall, and F1 scores.
        """
        precision = (
            true_positives / (true_positives + false_positives)
            if (true_positives + false_positives) > 0
            else 0.0
        )

        recall = (
            true_positives / (true_positives + false_negatives)
            if (true_positives + false_negatives) > 0
            else 0.0
        )

        f1 = (
            2 * (precision * recall) / (precision + recall)
            if (precision + recall) > 0
            else 0.0
        )

        return {
            "precision": precision,
            "recall": recall,
            "f1": f1,
        }

    @staticmethod
    def accuracy(
        true_positives: int,
        true_negatives: int,
        false_positives: int,
        false_negatives: int,
    ) -> float:
        """Calculate accuracy.

        Args:
            true_positives: Number of true positives.
            true_negatives: Number of true negatives.
            false_positives: Number of false positives.
            false_negatives: Number of false negatives.

        Returns:
            Accuracy score.
        """
        total = true_positives + true_negatives + false_positives + false_negatives
        if total == 0:
            return 0.0

        return (true_positives + true_negatives) / total

    @staticmethod
    def ndcg(ranked_items: List[int], relevant_items: set, k: Optional[int] = None) -> float:
        """Calculate Normalized Discounted Cumulative Gain.

        Args:
            ranked_items: List of ranked item IDs (top-k).
            relevant_items: Set of relevant item IDs.
            k: Cutoff rank. If None, uses length of ranked_items.

        Returns:
            NDCG@k score.
        """
        if k is None:
            k = len(ranked_items)

        # Calculate DCG
        dcg = sum(
            (1.0 if ranked_items[i] in relevant_items else 0.0) / np.log2(i + 2)
            for i in range(min(k, len(ranked_items)))
        )

        # Calculate ideal DCG (all relevant items ranked first)
        idcg = sum(1.0 / np.log2(i + 2) for i in range(min(k, len(relevant_items))))

        return dcg / idcg if idcg > 0 else 0.0

    @staticmethod
    def mrr(ranked_items: List[int], relevant_items: set) -> float:
        """Calculate Mean Reciprocal Rank.

        Args:
            ranked_items: List of ranked item IDs.
            relevant_items: Set of relevant item IDs.

        Returns:
            MRR score.
        """
        for i, item in enumerate(ranked_items):
            if item in relevant_items:
                return 1.0 / (i + 1)
        return 0.0

    @staticmethod
    def map_score(
        ranked_items: List[int],
        relevant_items: set,
        k: Optional[int] = None,
    ) -> float:
        """Calculate Mean Average Precision.

        Args:
            ranked_items: List of ranked item IDs.
            relevant_items: Set of relevant item IDs.
            k: Cutoff rank.

        Returns:
            MAP@k score.
        """
        if k is None:
            k = len(ranked_items)

        precisions = []
        num_hits = 0

        for i in range(min(k, len(ranked_items))):
            if ranked_items[i] in relevant_items:
                num_hits += 1
                precision_at_i = num_hits / (i + 1)
                precisions.append(precision_at_i)

        return sum(precisions) / len(relevant_items) if relevant_items else 0.0

    @staticmethod
    def latency_percentiles(latencies_ms: List[float]) -> Dict[str, float]:
        """Calculate latency percentiles.

        Args:
            latencies_ms: List of latencies in milliseconds.

        Returns:
            Dictionary with percentiles and other stats.
        """
        if not latencies_ms:
            return {}

        sorted_latencies = sorted(latencies_ms)
        return {
            "min_ms": float(np.min(sorted_latencies)),
            "max_ms": float(np.max(sorted_latencies)),
            "mean_ms": float(np.mean(sorted_latencies)),
            "median_ms": float(np.median(sorted_latencies)),
            "p50_ms": float(np.percentile(sorted_latencies, 50)),
            "p75_ms": float(np.percentile(sorted_latencies, 75)),
            "p90_ms": float(np.percentile(sorted_latencies, 90)),
            "p95_ms": float(np.percentile(sorted_latencies, 95)),
            "p99_ms": float(np.percentile(sorted_latencies, 99)),
            "p999_ms": float(np.percentile(sorted_latencies, 99.9)),
            "std_dev_ms": float(np.std(sorted_latencies)),
            "count": len(sorted_latencies),
        }

    @staticmethod
    def throughput_metrics(
        num_items: int,
        duration_seconds: float,
    ) -> Dict[str, float]:
        """Calculate throughput metrics.

        Args:
            num_items: Number of items processed.
            duration_seconds: Duration in seconds.

        Returns:
            Throughput metrics.
        """
        if duration_seconds <= 0:
            return {"items_per_second": 0, "items_per_minute": 0}

        items_per_second = num_items / duration_seconds

        return {
            "items_processed": num_items,
            "duration_seconds": duration_seconds,
            "items_per_second": items_per_second,
            "items_per_minute": items_per_second * 60,
            "seconds_per_item": duration_seconds / num_items,
        }

    @staticmethod
    def error_rate(total_items: int, errors: int) -> float:
        """Calculate error rate.

        Args:
            total_items: Total number of items.
            errors: Number of errors.

        Returns:
            Error rate as percentage (0-100).
        """
        if total_items <= 0:
            return 0.0
        return (errors / total_items) * 100

    @staticmethod
    def t_test(
        group1: List[float],
        group2: List[float],
        alpha: float = 0.05,
    ) -> Dict[str, any]:
        """Perform independent samples t-test.

        Args:
            group1: First group of measurements.
            group2: Second group of measurements.
            alpha: Significance level.

        Returns:
            T-test result dictionary.
        """
        if len(group1) < 2 or len(group2) < 2:
            return {
                "statistic": 0.0,
                "p_value": 1.0,
                "significant": False,
                "mean_diff": 0.0,
            }

        t_stat, p_value = stats.ttest_ind(group1, group2)

        return {
            "statistic": float(t_stat),
            "p_value": float(p_value),
            "significant": p_value < alpha,
            "mean_diff": float(np.mean(group1) - np.mean(group2)),
            "group1_mean": float(np.mean(group1)),
            "group2_mean": float(np.mean(group2)),
            "group1_std": float(np.std(group1)),
            "group2_std": float(np.std(group2)),
            "alpha": alpha,
        }

    @staticmethod
    def mann_whitney_u(
        group1: List[float],
        group2: List[float],
        alpha: float = 0.05,
    ) -> Dict[str, any]:
        """Perform Mann-Whitney U test (non-parametric).

        Args:
            group1: First group of measurements.
            group2: Second group of measurements.
            alpha: Significance level.

        Returns:
            Mann-Whitney U test result dictionary.
        """
        if len(group1) < 1 or len(group2) < 1:
            return {
                "statistic": 0.0,
                "p_value": 1.0,
                "significant": False,
            }

        u_stat, p_value = stats.mannwhitneyu(group1, group2)

        return {
            "statistic": float(u_stat),
            "p_value": float(p_value),
            "significant": p_value < alpha,
            "alpha": alpha,
        }

    @staticmethod
    def effect_size_cohen_d(group1: List[float], group2: List[float]) -> float:
        """Calculate Cohen's d effect size.

        Args:
            group1: First group of measurements.
            group2: Second group of measurements.

        Returns:
            Cohen's d value.
        """
        if len(group1) < 2 or len(group2) < 2:
            return 0.0

        mean1 = np.mean(group1)
        mean2 = np.mean(group2)
        std1 = np.std(group1)
        std2 = np.std(group2)
        n1 = len(group1)
        n2 = len(group2)

        # Pooled standard deviation
        pooled_std = np.sqrt(((n1 - 1) * std1**2 + (n2 - 1) * std2**2) / (n1 + n2 - 2))

        if pooled_std == 0:
            return 0.0

        return (mean1 - mean2) / pooled_std

    @staticmethod
    def confidence_interval(
        measurements: List[float],
        confidence: float = 0.95,
    ) -> Tuple[float, float]:
        """Calculate confidence interval.

        Args:
            measurements: List of measurements.
            confidence: Confidence level (e.g., 0.95 for 95%).

        Returns:
            Tuple of (lower_bound, upper_bound).
        """
        if len(measurements) < 2:
            return (0.0, 0.0)

        mean = np.mean(measurements)
        std_err = stats.sem(measurements)
        margin = std_err * stats.t.ppf((1 + confidence) / 2, len(measurements) - 1)

        return (mean - margin, mean + margin)

    @staticmethod
    def compare_systems(
        baseline_metrics: Dict[str, float],
        proposed_metrics: Dict[str, float],
    ) -> Dict[str, Dict[str, float]]:
        """Compare metrics between baseline and proposed system.

        Args:
            baseline_metrics: Baseline system metrics.
            proposed_metrics: Proposed system metrics.

        Returns:
            Comparison results with improvements.
        """
        comparison = {}

        for metric_name in baseline_metrics:
            if metric_name not in proposed_metrics:
                continue

            baseline_val = baseline_metrics[metric_name]
            proposed_val = proposed_metrics[metric_name]

            if baseline_val == 0:
                improvement = 0.0
                relative_improvement = 0.0
            else:
                improvement = proposed_val - baseline_val
                relative_improvement = (improvement / abs(baseline_val)) * 100

            comparison[metric_name] = {
                "baseline": baseline_val,
                "proposed": proposed_val,
                "improvement": improvement,
                "relative_improvement_percent": relative_improvement,
                "is_better": improvement > 0,
            }

        return comparison

    @staticmethod
    def auc_roc(
        predictions: List[float],
        labels: List[int],
    ) -> float:
        """Calculate Area Under ROC Curve.

        Args:
            predictions: Predicted scores (continuous).
            labels: True binary labels (0 or 1).

        Returns:
            AUC-ROC score.
        """
        if len(predictions) < 2 or len(labels) < 2:
            return 0.0

        try:
            fpr, tpr, _ = stats.receiver_operating_characteristic(labels, predictions)
            auc = np.trapz(tpr, fpr)
            return float(auc)
        except Exception as e:
            logger.warning(f"Could not calculate AUC-ROC: {e}")
            return 0.0
