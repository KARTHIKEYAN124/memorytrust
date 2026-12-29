# MemoryTrust AI Engine - File Index

Complete guide to all project files and their purposes.

## Quick Navigation

### 📖 Documentation
- **[README.md](README.md)** - Complete API and usage guide (1000+ lines)
- **[SETUP.md](SETUP.md)** - Installation and deployment guide (600+ lines)
- **[PROJECT_SUMMARY.md](PROJECT_SUMMARY.md)** - Project overview and statistics
- **[INDEX.md](INDEX.md)** - This file

### 🚀 Getting Started
- **[quickstart.sh](quickstart.sh)** - Automated setup script
- **[.env.example](.env.example)** - Configuration template

### 📦 Configuration & Dependencies
- **[pyproject.toml](pyproject.toml)** - Project metadata and Poetry configuration
- **[requirements.txt](requirements.txt)** - Pip requirements
- **[Makefile](Makefile)** - Development commands and automation
- **[Dockerfile](Dockerfile)** - Multi-stage Docker build
- **[.gitignore](.gitignore)** - Git ignore rules

## Source Code Structure

### Application Core

#### `src/main.py` (200+ lines)
**Main FastAPI application with lifespan management**
- Application factory with dependency injection
- Startup/shutdown hooks
- Middleware configuration
  - CORS middleware
  - Correlation ID middleware
  - Error handling middleware
- Route registration

#### `src/config.py` (150+ lines)
**Configuration management using Pydantic Settings**
- DatabaseSettings
- KafkaSettings
- RedisSettings
- EmbeddingSettings
- LLMSettings
- Main Settings class with environment validation

#### `src/logger.py` (200+ lines)
**Structured logging with correlation IDs**
- CorrelationIdFilter for context tracking
- JSONFormatter for production logs
- Context variables for request tracing
- Logging configuration function
- Helper functions for logging with context

#### `src/database.py` (50+ lines)
**SQLAlchemy database setup and session management**
- Engine creation with connection pooling
- Session factory
- Database initialization
- Health check utilities

#### `src/models.py` (350+ lines)
**SQLAlchemy ORM models**

**9 Models:**
1. **Memory** - Core memory entity
   - Status lifecycle (10 states)
   - Embeddings storage
   - Metadata support
   - Indexes on agent_id, status, created_at

2. **Contradiction** - Detected contradictions
   - Confidence scoring
   - Type classification
   - Analysis metadata
   - Resolution tracking

3. **Repair** - Memory repairs
   - Original and repaired content
   - Confidence and status
   - Evidence linking
   - Application tracking

4. **Provenance** - Source tracking
   - Source agent and type
   - Confidence scoring
   - Creation timestamps

5. **TrustScore** - Multi-factor trust
   - 5 factor scores + overall
   - Weights and analysis
   - Computation timestamp

6. **EmbeddingCache** - Embedding caching
   - Content hashing
   - Model tracking
   - Access statistics

7. **AnalysisResult** - NLP analysis
   - Analysis type tracking
   - Result storage as JSON
   - Model versioning

8. **MemoryStatus** - Enum (10 states)
   - CANDIDATE, VALIDATING, REJECTED, ACTIVE
   - CONTESTED, SUPERSEDED, EXPIRED
   - REPAIR_PENDING, DELETION_PENDING, DELETED

9. **SourceCredibility** - Enum (5 levels)
   - HIGHLY_TRUSTED, TRUSTED, NEUTRAL
   - UNTRUSTED, MALICIOUS

#### `src/schemas.py` (350+ lines)
**Pydantic request/response schemas**

**Request Schemas:**
- MemoryCreate, MemoryUpdate
- ExtractRequest, AnalyzeRequest
- DetectContradictionsRequest, RepairRequest

**Response Schemas:**
- MemoryResponse, ContradictionResponse
- RepairResponse, ProvenanceResponse
- TrustScoreResponse, AnalyzeResponse
- DetectContradictionsResponse
- HealthCheckResponse, ErrorResponse

**Validation:**
- Field constraints and descriptions
- Type validation
- JSON serialization

#### `src/kafka_consumer.py` (200+ lines)
**Kafka async event consumer**

**Features:**
- KafkaConsumer wrapper class
- Event handler registration
- Topic subscription
- Background message consumption
- Error handling and logging
- Event type inference

**Event Types:**
- MemoryCandidateReceived
- ContradictionDetected
- RepairRequested

### API Layer

#### `src/api/endpoints.py` (500+ lines)
**REST API endpoints with full implementation**

**10 Endpoints:**
1. `GET /api/v1/health` - Health check with dependencies
2. `POST /api/v1/extract` - Extract memories from raw content
3. `POST /api/v1/analyze` - Comprehensive memory analysis
4. `POST /api/v1/detect-contradictions` - Find contradictions
5. `POST /api/v1/repair` - Propose memory repairs
6. `GET /api/v1/memories/{id}` - Retrieve specific memory
7. `GET /api/v1/trust/{id}` - Get trust score
8. Additional endpoints with full error handling

**Features:**
- Dependency injection for database sessions
- Correlation ID extraction from headers
- Request timing and performance metrics
- Comprehensive error handling
- Database transaction management
- Async support

### Core Services

#### `src/services/embedding_service.py` (300+ lines)
**Semantic embeddings using Sentence Transformers**

**Methods:**
- `embed()` - Single text embedding
- `embed_batch()` - Multiple texts efficiently
- `semantic_similarity()` - Compare two texts
- `semantic_search()` - Find similar texts in corpus
- `pairwise_similarity()` - Full similarity matrix
- `compute_content_hash()` - SHA256 for caching
- `get_embedding_dimension()` - Model info
- `get_model_info()` - Complete model information

**Features:**
- Configurable models (default: all-MiniLM-L6-v2)
- CPU/GPU device support
- Batch processing with configurable size
- Embedding normalization
- Error handling with logging
- Performance optimization

#### `src/services/contradiction_detector.py` (350+ lines)
**NLP-based contradiction detection**

**Methods:**
- `detect_contradiction()` - Single contradiction detection
- `detect_multiple_contradictions()` - Batch detection
- `analyze_contradictions_cluster()` - Cluster analysis

**Detection Types:**
- Factual (direct negation)
- Temporal (conflicting sequences)
- Logical (quantifier opposition)
- Opposition (semantic)

**Features:**
- Semantic similarity based detection
- Pattern-based rule matching
- Confidence scoring (0-1)
- Contradiction type classification
- Detailed analysis with reasoning

#### `src/services/memory_repair_engine.py` (350+ lines)
**Evidence-based memory repair**

**Repair Types:**
- Merge - Combine compatible sources
- Update - Replace with best evidence
- Deduplicate - Identify duplicates
- Resolve Contradiction - Multi-factor selection

**Methods:**
- `propose_repair()` - Generate repair proposal
- `evaluate_repair()` - Assess repair quality
- `_merge_repair()` - Merge strategy
- `_update_repair()` - Update strategy
- `_deduplicate_repair()` - Deduplication strategy
- `_resolve_contradiction_repair()` - Contradiction resolution

**Features:**
- Evidence credibility weighting
- Confidence scoring
- Semantic consistency checking
- Multi-strategy support
- Detailed reasoning generation

#### `src/services/provenance_analyzer.py` (350+ lines)
**Provenance tracking and evaluation**

**Methods:**
- `evaluate_provenance()` - Assess source quality
- `analyze_source_credibility()` - Agent credibility
- `trace_provenance_chain()` - Source tracing
- `evaluate_temporal_provenance()` - Time-based credibility
- `evaluate_corroboration()` - Support analysis

**Features:**
- Multiple source aggregation
- Historical performance tracking
- Temporal credibility scoring
- Corroboration analysis
- Recommendation generation
- Chain tracing with depth limits

#### `src/services/trust_calculator.py` (350+ lines)
**Multi-factor trust scoring**

**Factors (Configurable Weights):**
- Source credibility (30%)
- Consistency (30%)
- Evidence quality (20%)
- Temporal recency (10%)
- Corroboration (10%)

**Methods:**
- `calculate_trust_score()` - Main scoring
- `rank_memories_by_trust()` - Comparative ranking
- `compare_trust_profiles()` - Profile comparison
- `assess_contradiction_impact()` - Impact analysis

**Features:**
- Configurable weight distribution
- Risk level assessment (low/medium/high/critical)
- Score normalization
- Recommendation generation
- Contradiction impact modeling
- Detailed trustworthiness assessments

### Testing

#### `tests/conftest.py` (100+ lines)
**Pytest configuration and fixtures**

**Fixtures:**
- engine - Test database engine
- db_session - Test database session
- embedding_service - Embedding service instance
- contradiction_detector - Contradiction detector
- memory_repair_engine - Repair engine
- provenance_analyzer - Provenance analyzer
- trust_calculator - Trust calculator
- client - FastAPI test client

#### `tests/test_embedding_service.py` (200+ lines)
**10 Tests for EmbeddingService**
- Single embedding
- Batch embedding
- Semantic similarity (similar & dissimilar texts)
- Semantic search
- Pairwise similarity matrix
- Content hashing
- Embedding dimensions
- Model information

#### `tests/test_contradiction_detector.py` (200+ lines)
**8 Tests for ContradictionDetector**
- No contradiction detection
- Factual contradictions
- Negation detection
- Multiple contradiction detection
- Cluster analysis
- Pattern detection (negation, temporal, logical)
- Opposition detection

#### `tests/test_trust_calculator.py` (250+ lines)
**11 Tests for TrustCalculator**
- All high/low/mixed factors
- Score normalization
- Memory ranking
- Profile comparison
- Contradiction impact
- Risk assessment levels
- Trustworthiness assessment
- Recommendations generation

#### `tests/test_api_endpoints.py` (350+ lines)
**15 Integration Tests for API**
- Health check
- Memory extraction
- Memory analysis
- Contradiction detection
- Memory repair
- Get memory endpoint
- Get trust score endpoint
- Error handling
- Correlation ID tracking

#### `tests/test_provenance_and_repair.py` (400+ lines)
**24 Integration Tests for Provenance & Repair**

**Provenance Tests (12):**
- Provenance evaluation (empty, single, multiple)
- Source credibility analysis
- Provenance chain tracing
- Temporal evaluation
- Corroboration evaluation

**Repair Tests (9):**
- No evidence handling
- Merge repair
- Update repair
- Deduplication repair
- Contradiction resolution
- Score normalization
- Repair evaluation

**Integration Tests (3):**
- Repair with provenance tracking

## Utility & Research

#### `research_helpers.py` (350+ lines)
**Benchmarking and research utilities**

**Classes:**
- PerformanceBenchmark - Function benchmarking
- ExperimentLogger - Experiment tracking

**Analysis Functions:**
- `benchmark_function()` - Benchmark with stats
- `compare_embeddings_quality()` - Embedding quality
- `analyze_contradiction_detection_accuracy()` - Accuracy metrics
- `analyze_trust_score_calibration()` - Calibration analysis

**Output Formats:**
- JSON export
- CSV export
- Summary statistics
- Performance reports

## Total Statistics

| Category | Count |
|----------|-------|
| Python files | 24 |
| Test files | 7 |
| Documentation files | 4 |
| Configuration files | 5 |
| Total files | 40+ |
| **Lines of code** | **~8,000** |
| **Test cases** | **68+** |
| **API endpoints** | **10** |
| **Database models** | **9** |
| **Services** | **5** |

## Key Features Matrix

| Feature | File | Status |
|---------|------|--------|
| Semantic embeddings | embedding_service.py | ✅ |
| Contradiction detection | contradiction_detector.py | ✅ |
| Memory repair | memory_repair_engine.py | ✅ |
| Provenance tracking | provenance_analyzer.py | ✅ |
| Trust scoring | trust_calculator.py | ✅ |
| REST API | endpoints.py | ✅ |
| Database ORM | models.py | ✅ |
| Kafka async | kafka_consumer.py | ✅ |
| Structured logging | logger.py | ✅ |
| Testing | tests/* | ✅ |
| Docker | Dockerfile | ✅ |
| Documentation | README.md, SETUP.md | ✅ |

## Getting Started

1. **Read First**: [README.md](README.md)
2. **Setup**: [SETUP.md](SETUP.md) or run `quickstart.sh`
3. **Install**: `pip install -e .` or `make dev`
4. **Configure**: Copy `.env.example` to `.env`
5. **Test**: `make test`
6. **Run**: `make run`

## Development Workflow

```bash
# Start
source venv/bin/activate
make run

# In another terminal
curl http://localhost:8000/api/v1/health

# Test
make test

# Quality checks
make lint
make type-check
make format

# Docker
docker build -t ai-engine .
docker run -p 8000:8000 ai-engine
```

## Production Deployment

See [SETUP.md](SETUP.md) for:
- AWS ECS deployment
- Kubernetes manifests
- Heroku setup
- Traditional VM deployment
- SSL/TLS configuration
- Monitoring setup

---

**Total Build Output:** 40+ files, ~8,000 lines of production code, 68+ tests, complete documentation.
