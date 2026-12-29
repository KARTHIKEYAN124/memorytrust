# ADR-004: Embedding Generation and Caching Strategy

**Date**: 2026-12-29  
**Status**: Accepted  
**Affects**: Search performance, latency, infrastructure costs

## Context

MemoryTrust uses semantic search via embeddings. We need to decide:

1. **When to generate embeddings**: At write time or query time?
2. **Where to generate**: In Java service or separate AI service?
3. **Which model**: Large (accurate but slow) or small (fast but less accurate)?
4. **Caching strategy**: Cache embeddings? Cache query results? Both?
5. **Update strategy**: Regenerate on memory update or versioned?

Options evaluated:
- Synchronous generation at write time (blocks API)
- Asynchronous generation (requires background job)
- OpenAI embeddings API (external dependency, cost)
- Local Sentence Transformers (self-hosted, free)
- Hybrid (small model for speed, large for accuracy)

## Decision

We use a **hybrid embedding strategy**:

1. **Write Time**: Generate embeddings synchronously in background job (not blocking API)
2. **Model**: Sentence Transformers `all-MiniLM-L6-v2` (fast, 384-dim, good quality)
3. **Storage**: Store in pgvector column (not cached separately)
4. **Query Time**: Reuse memory query results cache (not embedding cache)
5. **Updates**: Regenerate embedding on memory update, store new version
6. **Versioning**: Each MemoryVersion gets its own embedding

## Consequences

### Positive
- **API Performance**: No embedding generation in API request path
- **Cost**: Free, self-hosted using Sentence Transformers
- **Quality**: Well-tested model with good accuracy/speed tradeoff
- **Control**: Full control over model updates and versioning
- **Privacy**: Embeddings never leave our infrastructure
- **Storage**: Efficient 384-dim vectors (3KB per embedding)
- **Search**: pgvector provides similarity search directly in database
- **Versioning**: Track embedding evolution with memory versions

### Negative
- **Complexity**: Additional AI service to maintain
- **Latency**: Background job delay between creation and searchability
- **Cold Start**: New memories not searchable until embedding generated
- **Model Drift**: Embedding model changes require reindexing
- **Storage**: 384-dim vectors for every memory and version
- **Maintenance**: Model updates require reindexing old memories

### Mitigation

**Latency**:
- Short queue with SLA: 95% within 5 seconds
- Fallback to keyword search while embedding pending
- Batch generation (100 memories at a time)

**Model Changes**:
- Versioned embeddings (can run multiple models in parallel)
- Gradual migration (re-embed over time, don't bulk invalidate)
- Fallback to old embeddings during transition

**Storage**:
- Compression not needed (3KB per vector is small)
- Aggressive old version cleanup (keep last 10 versions max)

## Implementation Details

### Embedding Model Selection

```python
# Sentence Transformers all-MiniLM-L6-v2
# Characteristics:
# - Dimension: 384
# - Model size: 22MB (loads quickly)
# - Speed: ~1000 embeddings/second (single CPU)
# - Quality: Excellent for general purpose
# - Language: English-focused but handles 50+ languages OK
# - Training: Trained on semantic textual similarity tasks

from sentence_transformers import SentenceTransformer

model = SentenceTransformer('all-MiniLM-L6-v2')
embedding = model.encode("User prefers async/await patterns")
# Returns: [0.123, -0.456, 0.789, ...]  (384 dimensions)
```

### Generation Pipeline (Asynchronous)

```
1. User creates memory via POST /memories
2. API validates and creates Memory record (status: CANDIDATE)
3. Publish MEMORY_CREATED event to Kafka
4. Background Worker Consumer receives event
5. Worker fetches Memory from database
6. Worker calls AI Engine HTTP API for embedding
7. Worker stores embedding in pgvector
8. Worker updates Memory status to ACTIVE
9. Memory now searchable via vector similarity
```

### AI Engine Service (FastAPI)

```python
from fastapi import FastAPI, HTTPException
from sentence_transformers import SentenceTransformer
import numpy as np

app = FastAPI()
model = SentenceTransformer('all-MiniLM-L6-v2')

@app.post("/embeddings/generate")
async def generate_embedding(request: dict):
    """Generate embedding for memory content"""
    
    text = request.get('text', '').strip()
    if not text or len(text) > 50000:
        raise HTTPException(status_code=400, 
            detail="Text must be 1-50000 characters")
    
    try:
        embedding = model.encode(text, convert_to_numpy=True)
        return {
            'embedding': embedding.tolist(),
            'dimension': len(embedding),
            'model': 'all-MiniLM-L6-v2'
        }
    except Exception as e:
        raise HTTPException(status_code=500, 
            detail=f"Embedding generation failed: {str(e)}")

@app.post("/embeddings/batch")
async def batch_embeddings(request: dict):
    """Generate embeddings for batch of memories"""
    
    texts = request.get('texts', [])
    if not texts or len(texts) > 1000:
        raise HTTPException(status_code=400, 
            detail="Batch size must be 1-1000")
    
    try:
        embeddings = model.encode(texts, convert_to_numpy=True)
        return {
            'embeddings': embeddings.tolist(),
            'count': len(embeddings),
            'dimension': embeddings.shape[1]
        }
    except Exception as e:
        raise HTTPException(status_code=500, 
            detail=f"Batch embedding failed: {str(e)}")

@app.get("/health")
async def health():
    return {'status': 'ok', 'model': 'all-MiniLM-L6-v2'}
```

### Memory Core Service Integration

```java
@Service
public class EmbeddingService {
    
    @Autowired
    private RestTemplate restTemplate;
    
    private static final String EMBEDDING_API = "http://ai-engine:8081/embeddings";
    
    public Vector generateEmbedding(String content) {
        try {
            Map<String, String> request = new HashMap<>();
            request.put("text", content);
            
            ResponseEntity<EmbeddingResponse> response = restTemplate.postForEntity(
                EMBEDDING_API + "/generate",
                request,
                EmbeddingResponse.class
            );
            
            if (response.getStatusCode().is2xxSuccessful()) {
                return new Vector(response.getBody().getEmbedding());
            } else {
                throw new EmbeddingException("Failed to generate embedding");
            }
        } catch (RestClientException e) {
            throw new EmbeddingException("AI Engine unavailable", e);
        }
    }
    
    public List<Vector> batchGenerateEmbeddings(List<String> contents) {
        try {
            Map<String, Object> request = new HashMap<>();
            request.put("texts", contents);
            
            ResponseEntity<BatchEmbeddingResponse> response = restTemplate.postForEntity(
                EMBEDDING_API + "/batch",
                request,
                BatchEmbeddingResponse.class
            );
            
            return response.getBody().getEmbeddings().stream()
                .map(Vector::new)
                .collect(Collectors.toList());
        } catch (RestClientException e) {
            throw new EmbeddingException("Batch embedding failed", e);
        }
    }
}
```

### pgvector Storage

```sql
-- Memory table with embedding
ALTER TABLE memories ADD COLUMN embedding vector(384);

-- Index for fast similarity search
CREATE INDEX ON memories USING ivfflat (embedding vector_cosine_ops) WITH (lists = 100);

-- Query for similarity
SELECT id, content, 
       embedding <-> query_embedding AS distance
FROM memories
WHERE workspace_id = $1 AND status = 'ACTIVE'
ORDER BY embedding <-> query_embedding
LIMIT 20;
```

### Caching Strategy

```
Query Results Cache (not embeddings directly):

1. User searches with query Q
2. Generate embedding for Q (cached for 1 hour)
3. Query: SELECT * FROM memories WHERE embedding <-> E < threshold
4. Cache result list (10 memories) for 1 hour
5. Next identical query: return from cache
6. When memory updated: invalidate all caches for that workspace
```

**Why not cache embeddings separately?**
- Embeddings take 3KB each; for 100K memories = 300MB
- Hit rate not high enough to justify
- pgvector already optimizes similarity search
- Query result cache (the actual returned memories) is more valuable

### Update Strategy

```java
@Transactional
public void updateMemory(Long memoryId, String newContent) {
    Memory memory = repository.findById(memoryId).orElseThrow();
    
    // Create new version with old embedding
    MemoryVersion oldVersion = new MemoryVersion(memory);
    versionRepository.save(oldVersion);
    
    // Generate new embedding
    Vector newEmbedding = embeddingService.generateEmbedding(newContent);
    
    // Update memory
    memory.setContent(newContent);
    memory.setEmbedding(newEmbedding);
    memory.setUpdatedAt(LocalDateTime.now());
    
    repository.save(memory);
    
    // Invalidate caches
    cacheService.invalidateWorkspaceCaches(memory.getWorkspace().getId());
    
    // Publish event
    eventPublisher.publishMemoryUpdated(memory);
}
```

### Fallback Strategy During AI Engine Outage

```java
public List<Memory> searchMemories(String query) {
    // Try vector search first
    try {
        return semanticSearch(query);
    } catch (EmbeddingException e) {
        log.warn("Semantic search failed, falling back to keyword search", e);
        
        // Fall back to keyword search
        return keywordSearch(query);
    }
}
```

## Performance Characteristics

```
Embedding Generation:
- Single memory: ~5ms (network + generation)
- Batch of 100: ~50ms (amortized 0.5ms per)
- Background queue: 95% processed within 5s

Query with Embedding:
- Vector similarity search: 50-100ms (100K memories)
- With caching: 1-5ms on cache hit
- Keyword fallback: 20-50ms
- Fusion ranking: +20ms

Storage:
- Per embedding: 3KB (384 dims × 4 bytes)
- Per memory with 10 versions: 33KB
- 100K memories: 300MB total
```

## Model Selection Rationale

| Model | Dims | Speed | Quality | Use Case |
|-------|------|-------|---------|----------|
| all-MiniLM-L6-v2 | 384 | 1000/s | Good | MemoryTrust (chosen) |
| all-mpnet-base-v2 | 768 | 150/s | Excellent | Research, offline |
| OpenAI text-embedding-3 | 1536 | API | Best | High-volume, budget |
| DistilBERT | 384 | 2000/s | Fair | Real-time constraints |

**Chosen** `all-MiniLM-L6-v2` because:
- 384 dimensions: good balance of storage and quality
- 1000 embeddings/second: handles load easily
- Free and self-hosted: no external dependency
- Well-tested: 100K+ downloads, proven in production
- English-primary: aligns with MemoryTrust scope

## Future Improvements

1. **Multi-Model**: Support multiple models simultaneously (accuracy vs. speed tradeoff)
2. **Domain-Specific**: Train custom model on memory data
3. **Hybrid Vectors**: Combine multiple vector types
4. **Reindexing**: Periodic bulk reindexing with new models
5. **Caching at Query Level**: More aggressive query result caching

## References

- Sentence Transformers: https://www.sbert.net/
- pgvector Indexing: https://github.com/pgvector/pgvector/wiki/Indexing
- Embedding Best Practices: https://github.com/openai/openai-python/blob/main/examples/Embedding_long_inputs.ipynb

## Related ADRs

- ADR-001: PostgreSQL as source of truth
- ADR-002: Hybrid retrieval strategy
