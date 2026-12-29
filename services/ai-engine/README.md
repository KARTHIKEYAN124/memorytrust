# MemoryTrust AI Engine

FastAPI-based semantic understanding and trust scoring service for the MemoryTrust platform.

## Overview

The AI Engine provides core NLP and semantic analysis capabilities:

- **Semantic Embeddings**: Uses Sentence Transformers for semantic understanding
- **Contradiction Detection**: NLP-based contradiction detection using semantic similarity
- **Memory Repair**: Evidence-based logic for repairing contradictory memories
- **Provenance Analysis**: Tracks and evaluates memory source credibility
- **Trust Scoring**: Multi-factor trust calculation with configurable weights
- **Async Processing**: Kafka consumers for scalable event handling

## Architecture

```
┌─────────────────────────────────────────────────────────┐
│                   FastAPI Application                    │
├─────────────────────────────────────────────────────────┤
│                                                           │
│  ┌────────────────┐  ┌──────────────┐  ┌─────────────┐  │
│  │ REST Endpoints │  │ Kafka        │  │ Middleware  │  │
│  │  - /extract    │  │ Consumer     │  │ - Logging   │  │
│  │  - /analyze    │  │ - Events     │  │ - CORS      │  │
│  │  - /repair     │  │ - Handlers   │  │ - Error     │  │
│  │  - /detect-con │  │              │  │   Handling  │  │
│  └────────────────┘  └──────────────┘  └─────────────┘  │
│                                                           │
│  ┌────────────────────────────────────────────────────┐  │
│  │              Core Services Layer                    │  │
│  │  ┌──────────────┐  ┌────────────────┐             │  │
│  │  │ Embedding    │  │ Contradiction  │             │  │
│  │  │ Service      │  │ Detector       │             │  │
│  │  └──────────────┘  └────────────────┘             │  │
│  │  ┌──────────────┐  ┌────────────────┐             │  │
│  │  │ Memory       │  │ Provenance     │             │  │
│  │  │ Repair       │  │ Analyzer       │             │  │
│  │  └──────────────┘  └────────────────┘             │  │
│  │  ┌──────────────┐                                 │  │
│  │  │ Trust        │                                 │  │
│  │  │ Calculator   │                                 │  │
│  │  └──────────────┘                                 │  │
│  └────────────────────────────────────────────────────┘  │
│                                                           │
└─────────────────────────────────────────────────────────┘
         ↓                    ↓                    ↓
     PostgreSQL           Redis             Kafka Broker
     (Primary)           (Cache)            (Events)
```

## Installation

### Prerequisites

- Python 3.11+
- PostgreSQL 13+
- Redis 6+
- Kafka 3+
- 4GB+ RAM (for embedding models)
- GPU recommended (for faster embeddings)

### Quick Start

```bash
# 1. Clone and navigate
cd services/ai-engine

# 2. Create virtual environment
python -m venv venv
source venv/bin/activate  # On Windows: venv\Scripts\activate

# 3. Install dependencies
pip install -e .

# 4. Configure environment
cp .env.example .env
# Edit .env with your settings

# 5. Initialize database
python -m src.database

# 6. Run application
uvicorn src.main:app --reload

# 7. Test
curl http://localhost:8000/api/v1/health
```

## Configuration

### Environment Variables

See `.env.example` for complete configuration options:

```env
# Database
DB_HOST=localhost
DB_PORT=5432
DB_USER=postgres
DB_PASSWORD=postgres
DB_NAME=memorytrust

# Embeddings
EMBEDDING_MODEL=sentence-transformers/all-MiniLM-L6-v2
EMBEDDING_DEVICE=cpu  # cpu or cuda

# Contradiction Detection
CONTRADICTION_THRESHOLD=0.6

# Trust Score Weights
TRUST_SCORE_WEIGHTS={...}
```

### Database

The service uses SQLAlchemy ORM with PostgreSQL. Tables are created automatically on startup.

```python
# Key models
- Memory: Core memory entities with status lifecycle
- Contradiction: Detected contradictions between memories
- Repair: Proposed and applied memory repairs
- Provenance: Source tracking and credibility
- TrustScore: Multi-factor trust calculations
- EmbeddingCache: Cached embeddings for performance
- AnalysisResult: NLP analysis results
```

## API Endpoints

### Health Check

```bash
GET /api/v1/health

Response:
{
  "status": "healthy",
  "timestamp": "2024-01-01T00:00:00",
  "service": "MemoryTrust AI Engine",
  "version": "0.1.0",
  "dependencies": {...}
}
```

### Extract Memories

```bash
POST /api/v1/extract

Request:
{
  "content": "Raw content to extract memories from",
  "agent_id": "agent-1",
  "source": "direct_input",
  "metadata": {"context": "optional metadata"}
}

Response:
{
  "extracted_memories": [
    {
      "id": "memory-uuid",
      "content": "...",
      "agent_id": "agent-1",
      "status": "CANDIDATE",
      "source_credibility": "NEUTRAL",
      "created_at": "...",
      "embedding": [...]
    }
  ],
  "metadata_extraction_confidence": 0.8,
  "processing_time_ms": 123.45
}
```

### Analyze Memories

```bash
POST /api/v1/analyze

Request:
{
  "memory_ids": ["memory-1", "memory-2"],
  "agent_id": "agent-1",
  "include_contradictions": true,
  "include_trust_scores": true
}

Response:
{
  "memories": [...],
  "contradictions": [...],
  "trust_scores": [...],
  "analysis_summary": {...},
  "processing_time_ms": 456.78
}
```

### Detect Contradictions

```bash
POST /api/v1/detect-contradictions

Request:
{
  "memory_id": "memory-1",
  "comparison_pool_size": 50
}

Response:
{
  "source_memory": {...},
  "contradictions_found": [
    {
      "id": "contradiction-uuid",
      "confidence_score": 0.75,
      "contradiction_type": "factual",
      "description": "...",
      "analysis": {...}
    }
  ],
  "total_comparison_count": 50,
  "processing_time_ms": 234.56
}
```

### Repair Memory

```bash
POST /api/v1/repair

Request:
{
  "memory_id": "memory-1",
  "repair_type": "update",
  "reasoning": "Optional reasoning",
  "manual_fix": "Optional manual correction"
}

Response:
{
  "repair_id": "repair-uuid",
  "memory_id": "memory-1",
  "repair_type": "update",
  "original_content": "...",
  "proposed_repair": "...",
  "confidence_score": 0.85,
  "status": "PROPOSED",
  "reasoning": "..."
}
```

## Core Services

### EmbeddingService

Semantic embeddings using Sentence Transformers:

```python
from src.services import EmbeddingService

service = EmbeddingService()

# Single embedding
emb = service.embed("Text to embed")

# Batch embeddings
embs = service.embed_batch(["Text 1", "Text 2"])

# Semantic similarity
result = service.semantic_similarity("Text A", "Text B")
# {"similarity_score": 0.85}

# Semantic search
results = service.semantic_search("Query", ["Doc1", "Doc2", "Doc3"], top_k=2)

# Pairwise similarity
matrix = service.pairwise_similarity(["A", "B", "C"])
```

### ContradictionDetector

NLP-based contradiction detection:

```python
from src.services import ContradictionDetector

detector = ContradictionDetector(embedding_service)

# Single contradiction
result = detector.detect_contradiction(memory1, memory2)
# {
#   "contradiction_detected": True,
#   "confidence_score": 0.75,
#   "contradiction_type": "factual"
# }

# Multiple contradictions
results = detector.detect_multiple_contradictions(source, [m1, m2, m3])

# Cluster analysis
analysis = detector.analyze_contradictions_cluster([m1, m2, m3])
```

### MemoryRepairEngine

Evidence-based repair logic:

```python
from src.services import MemoryRepairEngine

engine = MemoryRepairEngine(embedding_service)

# Propose repair
proposal = engine.propose_repair(
    problematic_memory,
    [evidence1, evidence2],
    evidence_scores=[0.8, 0.7],
    repair_type="merge"
)
# {
#   "repair_proposed": True,
#   "repaired_content": "...",
#   "confidence_score": 0.82
# }

# Evaluate repair
evaluation = engine.evaluate_repair(original, repaired, [validation1, validation2])
```

### ProvenanceAnalyzer

Provenance tracking and evaluation:

```python
from src.services import ProvenanceAnalyzer

analyzer = ProvenanceAnalyzer()

# Evaluate provenance
result = analyzer.evaluate_provenance(provenance_records)

# Analyze source credibility
credibility = analyzer.analyze_source_credibility("agent-1")

# Trace provenance chain
chain = analyzer.trace_provenance_chain(provenance, depth=3)

# Temporal evaluation
temporal = analyzer.evaluate_temporal_provenance(created_at, updated_at, expires_at)

# Corroboration analysis
corroboration = analyzer.evaluate_corroboration(
    primary_memory, [supporting1, supporting2], [0.8, 0.7]
)
```

### TrustCalculator

Multi-factor trust scoring:

```python
from src.services import TrustCalculator

calculator = TrustCalculator()

# Calculate trust score
score = calculator.calculate_trust_score(
    source_credibility=0.8,
    consistency=0.7,
    evidence_quality=0.6,
    temporal_recency=0.9,
    corroboration=0.5
)
# {
#   "overall_score": 0.72,
#   "risk_level": "low",
#   "recommendations": [...]
# }

# Rank memories
ranked = calculator.rank_memories_by_trust([memory_profiles])

# Compare profiles
comparison = calculator.compare_trust_profiles(profile1, profile2)

# Contradiction impact
impact = calculator.assess_contradiction_impact(
    trust_score=0.8,
    contradiction_confidence=0.7,
    evidence_supporting=3
)
```

## Testing

```bash
# Run all tests
pytest

# Run with coverage
pytest --cov=src --cov-report=html

# Run specific test file
pytest tests/test_embedding_service.py

# Run specific test
pytest tests/test_embedding_service.py::TestEmbeddingService::test_embed_single_text

# Run with verbose output
pytest -v
```

### Test Files

- `tests/test_embedding_service.py` - Embedding functionality
- `tests/test_contradiction_detector.py` - Contradiction detection
- `tests/test_trust_calculator.py` - Trust scoring
- `tests/test_api_endpoints.py` - API integration tests

## Docker

### Build

```bash
docker build -t memorytrust-ai-engine:latest .
```

### Run

```bash
docker run -p 8000:8000 \
  -e DB_HOST=postgres \
  -e REDIS_HOST=redis \
  -e KAFKA_BOOTSTRAP_SERVERS=kafka:9092 \
  memorytrust-ai-engine:latest
```

### Docker Compose

```bash
docker-compose up -d ai-engine
```

## Kafka Integration

The service listens for events on Kafka topics:

```python
# Topics
memory.candidates.received          # New memories to process
memory.contradictions.detected      # Contradictions to analyze
memory.repairs.requested            # Repair requests

# Event handlers
- MemoryCandidateReceived: Process new memory candidates
- ContradictionDetected: Analyze detected contradictions
- RepairRequested: Handle repair requests
```

## Research Helpers

The `research_helpers.py` module provides utilities for benchmarking and analysis:

```python
from research_helpers import PerformanceBenchmark, ExperimentLogger

# Benchmark a function
benchmark = PerformanceBenchmark("my_function")
with benchmark:
    my_function()
print(benchmark.report())

# Log experiment results
logger = ExperimentLogger("my_experiment")
for i in range(100):
    # Run experiment
    logger.log_result(iteration=i, score=0.5, success=True)
logger.save_csv()
logger.save_json()

# Analyze contradiction detection
from research_helpers import analyze_contradiction_detection_accuracy
metrics = analyze_contradiction_detection_accuracy(detected, ground_truth)
# {accuracy, precision, recall, f1_score, ...}

# Analyze trust calibration
from research_helpers import analyze_trust_score_calibration
calibration = analyze_trust_score_calibration(predicted_scores, actual_correctness)
```

## Performance Optimization

### Embedding Caching

The service caches embeddings in the `embedding_cache` table:

```python
# Enable in config
ENABLE_EMBEDDINGS_CACHE=true

# Cache hit saves ~10-100ms per embedding
# Hit rate depends on duplicate content
```

### Batch Processing

For large-scale operations:

```python
# Batch embeddings
embeddings = service.embed_batch(texts, batch_size=32)

# Batch similarity checks
similarities = service.pairwise_similarity(texts)
```

### Database Optimization

- Indexes on `agent_id`, `status`, `created_at`
- Pool size tuned to expected concurrency
- Connection health checks enabled

### Hardware Recommendations

- **CPU**: 2-4 cores minimum
- **Memory**: 4GB minimum (8GB+ recommended)
- **GPU**: NVIDIA GPU for 10-100x faster embeddings
- **Storage**: SSD for PostgreSQL

## Troubleshooting

### Embedding Model Download

The first run downloads the embedding model (~100MB):

```bash
# Monitor download
export HF_HOME=/cache
python -c "from sentence_transformers import SentenceTransformer; SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2')"
```

### Database Connection

```bash
# Test PostgreSQL connection
psql postgresql://user:password@host:5432/database

# Check pool size if getting "pool exhausted" errors
# Increase DB_POOL_SIZE or DB_MAX_OVERFLOW
```

### Kafka Issues

```bash
# Check broker connectivity
kafka-console-producer.sh --broker-list localhost:9092 --topic test

# Monitor consumer lag
kafka-consumer-groups.sh --bootstrap-server localhost:9092 --group ai-engine-consumer-group --describe
```

## Development

### Code Style

```bash
# Format code
black src tests

# Sort imports
isort src tests

# Lint
ruff check src tests

# Type checking
mypy src
```

### Pre-commit Hook

```bash
pre-commit install
```

## Contributing

1. Create feature branch
2. Implement with tests
3. Run test suite
4. Submit pull request

## License

MIT
