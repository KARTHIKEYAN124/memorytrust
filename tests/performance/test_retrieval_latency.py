"""
Performance tests for memory retrieval latency.
Uses K6/Grafana for load testing and latency analysis.
"""

import json
import os
import statistics
import time
from typing import List, Dict, Any

import pytest
import httpx
from dataclasses import dataclass


API_URL = os.getenv("API_URL", "http://localhost:8081/api")
API_TOKEN = os.getenv("API_TOKEN", "test-token")


@dataclass
class LatencyMetrics:
    """Container for latency metrics."""
    p50_ms: float
    p95_ms: float
    p99_ms: float
    mean_ms: float
    min_ms: float
    max_ms: float
    stdev_ms: float


class TestRetrievalLatency:
    """Performance tests for memory retrieval."""

    @pytest.fixture(autouse=True)
    def setup(self):
        """Setup API client and seed test data."""
        self.client = httpx.Client(
            base_url=API_URL,
            headers={"Authorization": f"Bearer {API_TOKEN}"},
            timeout=30.0,
        )
        self.memories = self._seed_memories(100)
        yield
        self.client.close()

    def _seed_memories(self, count: int) -> List[str]:
        """Create test memories."""
        memory_ids = []

        for i in range(count):
            memory_data = {
                "content": f"Test memory {i}: {' '.join(['word'] * 50))}",
                "source": f"test-source-{i % 5}",
                "confidence": 0.9 + (i % 10) * 0.01,
                "tags": [f"tag-{j}" for j in range(3)],
            }

            response = self.client.post("/memories", json=memory_data)
            assert response.status_code == 201

            memory_id = response.json()["id"]
            memory_ids.append(memory_id)

        return memory_ids

    def test_single_memory_retrieval_latency(self):
        """Test latency of retrieving a single memory."""
        latencies = []

        for memory_id in self.memories[:10]:
            start = time.perf_counter()
            response = self.client.get(f"/memories/{memory_id}")
            end = time.perf_counter()

            assert response.status_code == 200
            latencies.append((end - start) * 1000)  # Convert to ms

        metrics = self._calculate_metrics(latencies)

        print(f"\nSingle Memory Retrieval Latency:")
        print(f"  P50: {metrics.p50_ms:.2f}ms")
        print(f"  P95: {metrics.p95_ms:.2f}ms")
        print(f"  P99: {metrics.p99_ms:.2f}ms")
        print(f"  Mean: {metrics.mean_ms:.2f}ms")

        # Assertions
        assert metrics.p50_ms < 50, "P50 latency should be < 50ms"
        assert metrics.p95_ms < 100, "P95 latency should be < 100ms"
        assert metrics.p99_ms < 500, "P99 latency should be < 500ms"

    def test_list_memories_latency(self):
        """Test latency of listing memories."""
        latencies = []

        for _ in range(20):
            start = time.perf_counter()
            response = self.client.get("/memories?limit=10")
            end = time.perf_counter()

            assert response.status_code == 200
            latencies.append((end - start) * 1000)

        metrics = self._calculate_metrics(latencies)

        print(f"\nList Memories Latency:")
        print(f"  P50: {metrics.p50_ms:.2f}ms")
        print(f"  P95: {metrics.p95_ms:.2f}ms")
        print(f"  P99: {metrics.p99_ms:.2f}ms")

        assert metrics.p50_ms < 100, "P50 latency should be < 100ms"
        assert metrics.p95_ms < 300, "P95 latency should be < 300ms"

    def test_search_latency(self):
        """Test latency of semantic search."""
        latencies = []
        queries = [
            "test memory",
            "word word word",
            "search query",
            "another test",
            "performance test",
        ]

        for _ in range(10):
            query = queries[_ % len(queries)]
            start = time.perf_counter()

            response = self.client.post(
                "/memories/search",
                json={
                    "query": query,
                    "limit": 10,
                    "threshold": 0.5,
                }
            )

            end = time.perf_counter()

            assert response.status_code == 200
            latencies.append((end - start) * 1000)

        metrics = self._calculate_metrics(latencies)

        print(f"\nSemantic Search Latency:")
        print(f"  P50: {metrics.p50_ms:.2f}ms")
        print(f"  P95: {metrics.p95_ms:.2f}ms")
        print(f"  P99: {metrics.p99_ms:.2f}ms")

        assert metrics.p50_ms < 200, "P50 latency should be < 200ms"
        assert metrics.p95_ms < 500, "P95 latency should be < 500ms"

    def test_concurrent_retrieval_latency(self):
        """Test latency under concurrent load."""
        import concurrent.futures

        def get_memory(memory_id):
            start = time.perf_counter()
            response = self.client.get(f"/memories/{memory_id}")
            end = time.perf_counter()
            assert response.status_code == 200
            return (end - start) * 1000

        latencies = []

        with concurrent.futures.ThreadPoolExecutor(max_workers=10) as executor:
            futures = [
                executor.submit(get_memory, mid)
                for mid in self.memories[:50]
            ]

            for future in concurrent.futures.as_completed(futures):
                latencies.append(future.result())

        metrics = self._calculate_metrics(latencies)

        print(f"\nConcurrent Retrieval Latency (10 workers, 50 requests):")
        print(f"  P50: {metrics.p50_ms:.2f}ms")
        print(f"  P95: {metrics.p95_ms:.2f}ms")
        print(f"  P99: {metrics.p99_ms:.2f}ms")

        assert metrics.p50_ms < 150, "P50 latency should be < 150ms"
        assert metrics.p95_ms < 400, "P95 latency should be < 400ms"

    def test_cache_hit_vs_miss_latency(self):
        """Test latency difference between cache hits and misses."""
        memory_id = self.memories[0]

        # First request (cache miss)
        start = time.perf_counter()
        response = self.client.get(f"/memories/{memory_id}")
        end = time.perf_counter()

        cache_miss_latency = (end - start) * 1000
        assert response.status_code == 200

        # Subsequent requests (cache hits)
        cache_hit_latencies = []
        for _ in range(10):
            start = time.perf_counter()
            response = self.client.get(f"/memories/{memory_id}")
            end = time.perf_counter()

            assert response.status_code == 200
            cache_hit_latencies.append((end - start) * 1000)

        mean_cache_hit = statistics.mean(cache_hit_latencies)

        print(f"\nCache Hit vs Miss Latency:")
        print(f"  Cache Miss: {cache_miss_latency:.2f}ms")
        print(f"  Cache Hit (mean): {mean_cache_hit:.2f}ms")
        print(f"  Improvement: {cache_miss_latency / mean_cache_hit:.1f}x faster")

        # Cache hits should be significantly faster
        assert mean_cache_hit < cache_miss_latency, "Cache hits should be faster"

    def test_throughput(self):
        """Test maximum throughput of memory retrieval."""
        import concurrent.futures
        from datetime import datetime, timedelta

        def get_memory():
            response = self.client.get(f"/memories/{self.memories[0]}")
            return response.status_code == 200

        start_time = datetime.now()
        duration = timedelta(seconds=10)
        success_count = 0

        with concurrent.futures.ThreadPoolExecutor(max_workers=50) as executor:
            futures = []

            while datetime.now() - start_time < duration:
                futures.append(executor.submit(get_memory))

            for future in concurrent.futures.as_completed(futures):
                if future.result():
                    success_count += 1

        elapsed = (datetime.now() - start_time).total_seconds()
        throughput = success_count / elapsed

        print(f"\nThroughput Test (10 seconds, 50 workers):")
        print(f"  Successful requests: {success_count}")
        print(f"  Throughput: {throughput:.2f} requests/second")

        assert throughput > 100, "Throughput should be > 100 req/s"

    def test_ingestion_latency(self):
        """Test latency of memory ingestion."""
        latencies = []

        for i in range(20):
            memory_data = {
                "content": f"Performance test memory {i}",
                "source": "perf-test",
                "confidence": 0.95,
            }

            start = time.perf_counter()
            response = self.client.post("/memories", json=memory_data)
            end = time.perf_counter()

            assert response.status_code == 201
            latencies.append((end - start) * 1000)

        metrics = self._calculate_metrics(latencies)

        print(f"\nMemory Ingestion Latency:")
        print(f"  P50: {metrics.p50_ms:.2f}ms")
        print(f"  P95: {metrics.p95_ms:.2f}ms")
        print(f"  P99: {metrics.p99_ms:.2f}ms")

        assert metrics.p50_ms < 100, "P50 ingestion latency should be < 100ms"
        assert metrics.p95_ms < 300, "P95 ingestion latency should be < 300ms"

    def test_batch_ingestion_latency(self):
        """Test latency of batch memory ingestion."""
        latencies = []

        for _ in range(5):
            memories = [
                {
                    "content": f"Batch memory {i}",
                    "source": "batch-test",
                    "confidence": 0.95,
                }
                for i in range(100)
            ]

            batch_data = {"memories": memories}

            start = time.perf_counter()
            response = self.client.post("/memories/bulk", json=batch_data)
            end = time.perf_counter()

            assert response.status_code == 201
            latencies.append((end - start) * 1000)

        metrics = self._calculate_metrics(latencies)

        print(f"\nBatch Ingestion Latency (100 memories):")
        print(f"  P50: {metrics.p50_ms:.2f}ms")
        print(f"  Mean: {metrics.mean_ms:.2f}ms")
        print(f"  Per-memory latency: {metrics.mean_ms / 100:.2f}ms")

        assert metrics.mean_ms < 1000, "Batch ingestion should < 1 second"

    def test_scalability_degradation(self):
        """Test performance degradation with increasing data size."""
        # Test with different dataset sizes
        sizes = [100, 500, 1000]
        p50_latencies = []

        for size in sizes:
            # Create additional memories if needed
            current_count = len(self.memories)
            if current_count < size:
                for i in range(current_count, size):
                    memory_data = {
                        "content": f"Scale test memory {i}",
                        "source": "scale-test",
                        "confidence": 0.95,
                    }
                    response = self.client.post("/memories", json=memory_data)
                    assert response.status_code == 201
                    self.memories.append(response.json()["id"])

            # Measure latency
            latencies = []
            for _ in range(10):
                start = time.perf_counter()
                response = self.client.get(f"/memories?limit=10")
                end = time.perf_counter()

                assert response.status_code == 200
                latencies.append((end - start) * 1000)

            p50 = self._percentile(latencies, 50)
            p50_latencies.append(p50)

            print(f"Dataset size {size}: P50 latency = {p50:.2f}ms")

        # Verify acceptable degradation
        for i in range(len(p50_latencies) - 1):
            ratio = p50_latencies[i + 1] / p50_latencies[i]
            assert ratio < 1.5, f"Latency degradation too high: {ratio:.2f}x"

    @staticmethod
    def _calculate_metrics(latencies: List[float]) -> LatencyMetrics:
        """Calculate latency metrics."""
        sorted_latencies = sorted(latencies)

        return LatencyMetrics(
            p50_ms=TestRetrievalLatency._percentile(sorted_latencies, 50),
            p95_ms=TestRetrievalLatency._percentile(sorted_latencies, 95),
            p99_ms=TestRetrievalLatency._percentile(sorted_latencies, 99),
            mean_ms=statistics.mean(latencies),
            min_ms=min(latencies),
            max_ms=max(latencies),
            stdev_ms=statistics.stdev(latencies) if len(latencies) > 1 else 0,
        )

    @staticmethod
    def _percentile(data: List[float], percentile: float) -> float:
        """Calculate percentile of dataset."""
        size = len(data)
        index = int((percentile / 100.0) * size)
        return data[min(index, size - 1)]


if __name__ == "__main__":
    pytest.main([__file__, "-v", "-s"])
