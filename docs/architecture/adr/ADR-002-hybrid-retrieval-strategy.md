# ADR-002: Hybrid Retrieval Strategy

**Date**: 2026-12-29  
**Status**: Accepted  
**Affects**: Search ranking, memory retrieval, relevance scoring

## Context

Memory retrieval is critical to MemoryTrust's value. Users need to find relevant information reliably. We evaluated several search strategies:

1. **Vector-only search** (pure semantic)
2. **Keyword-only search** (BM25 or PostgreSQL full-text)
3. **Hybrid** (vector + keyword with fusion)
4. **Authority-based** (trust scores determine ranking)
5. **Graph-based** (relationship traversal only)

## Decision

We adopted a **hybrid retrieval strategy** combining:

```
Retrieval = α*Vector_Sim + β*Keyword_Sim + γ*Authority_Score + δ*Recency_Score
```

Where:
- **Vector Similarity** (40%): Semantic understanding via embeddings
- **Keyword Matching** (30%): Exact/phrase matches for factual queries
- **Authority Score** (20%): Trust and provenance weighting
- **Recency** (10%): Preference for recent high-confidence memories

Additionally, **graph traversal** finds memories through relationships.

## Consequences

### Positive
- **Robustness**: No single strategy dominates; reduces brittleness
- **User Intent**: Vector catches semantic intent; keywords catch factual queries
- **Quality Diversity**: Mix reduces echo chambers and duplication
- **Trust Integration**: Separates relevance (what matches) from reliability (should I trust)
- **Debuggability**: Can analyze each component separately
- **Flexibility**: Weights adjustable per use case
- **Coverage**: Captures different memory types
- **Relationship Discovery**: Graph traversal finds connected context

### Negative
- **Computational Cost**: Multiple parallel searches
- **Complexity**: Fusion algorithm requires tuning
- **Latency**: Slower than single-strategy approach
- **Maintenance**: More components to monitor and optimize

### Mitigation Strategies

**Computational Cost**:
- Parallel execution of search strategies
- Result set limits (e.g., top-100 from each, merge to top-20)
- Caching of frequent queries
- Approximate search algorithms

**Complexity**:
- Clear separation of concerns (each strategy independent)
- Configuration for different scenarios
- Offline evaluation against benchmarks
- A/B testing for tuning

**Latency**:
- 95th percentile latency target: 500ms
- SLA: 99th percentile < 2s
- Timeout failover: if one strategy exceeds timeout, use others' results

## Implementation Details

### Vector Similarity Search
```python
# Using pgvector extension
SELECT memory_id, content, embedding <-> query_embedding AS distance
FROM memories
WHERE workspace_id = ? AND status = 'ACTIVE'
ORDER BY embedding <-> query_embedding
LIMIT 100;
```

**Characteristics**:
- L2 distance-based similarity
- Finds semantically related content
- Works across languages
- Finds paraphrases and synonyms
- Requires embedding generation (one-time cost)

### Keyword Search
```sql
-- PostgreSQL full-text search
SELECT memory_id, content, 
       ts_rank(to_tsvector(content), query) AS rank
FROM memories
WHERE workspace_id = ? 
  AND to_tsvector(content) @@ plainto_tsquery(?)
ORDER BY rank DESC
LIMIT 100;
```

**Characteristics**:
- Finds exact phrase matches
- Finds factual information
- Language-aware (stopwords, stemming)
- Fast for boolean queries
- No semantic understanding

### Authority Score
```
authority_score = (
  trust_score * 0.5 +
  source_credibility * 0.3 +
  verification_status * 0.2
)
```

**Factors**:
- Trust level (CRITICAL > HIGH > MEDIUM > LOW > UNTRUSTED)
- Source type (DIRECT_USER > VERIFIED_API > INFERENCE > ...)
- Verification status (VERIFIED > PENDING > INCONCLUSIVE)
- Age and stability (older proven memories ranked higher)

### Recency Score
```
recency_score = exp(-(days_since_created / half_life))
```

**Characteristics**:
- Exponential decay with configurable half-life (default: 30 days)
- Prevents old contradicted memories from resurfacing
- Can be disabled for historical queries
- Balanced against authority (old but verified > new but unverified)

### Result Fusion Algorithm
```python
def hybrid_rank(results, weights):
    """
    Normalize each result set independently,
    then weighted sum to final score
    """
    # Normalize scores to [0, 1]
    vector_scores = normalize(extract_scores(results['vector']))
    keyword_scores = normalize(extract_scores(results['keyword']))
    authority_scores = normalize(extract_scores(results['authority']))
    recency_scores = normalize(extract_scores(results['recency']))
    
    # Deduplication: same memory from multiple sources
    unified = deduplicate(
        results['vector'] + results['keyword'] + results['graph']
    )
    
    # Weighted fusion
    final_scores = {}
    for memory_id in unified:
        final_scores[memory_id] = (
            weights['vector'] * vector_scores.get(memory_id, 0) +
            weights['keyword'] * keyword_scores.get(memory_id, 0) +
            weights['authority'] * authority_scores.get(memory_id, 0) +
            weights['recency'] * recency_scores.get(memory_id, 0)
        )
    
    return sorted(final_scores.items(), key=lambda x: -x[1])
```

### Graph-Based Retrieval
```cypher
// Neo4j (optional) for relationship traversal
MATCH (m:Memory {id: start_memory_id})
      -[rel:RELATED_TO|DERIVED_FROM|CONTRADICTS]-(related:Memory)
WHERE related.status = 'ACTIVE'
RETURN related, rel, length(rel) as distance
ORDER BY distance, related.trust_score DESC
LIMIT 20
```

**Characteristics**:
- Finds memories through explicit relationships
- Discovers context and dependencies
- Identifies contradictions proactively
- Useful for "show me everything related to X"

## Default Weights

```yaml
retrieval:
  vector_weight: 0.40        # Semantic relevance
  keyword_weight: 0.30       # Factual accuracy
  authority_weight: 0.20     # Trustworthiness
  recency_weight: 0.10       # Freshness
  
  # Recency decay
  recency_half_life_days: 30
  
  # Result set limits
  max_vector_results: 100
  max_keyword_results: 100
  max_graph_results: 50
  final_result_limit: 20
  
  # Latency budget
  timeout_ms: 500
  fallback_timeout_ms: 2000
```

## Query Types

### Semantic Query
```json
{
  "type": "semantic",
  "query": "Tell me about this user's preferences",
  "weights": {
    "vector": 0.6,
    "keyword": 0.1,
    "authority": 0.2,
    "recency": 0.1
  }
}
```
Increases vector weight for natural language queries.

### Factual Query
```json
{
  "type": "factual",
  "query": "user's email address",
  "weights": {
    "vector": 0.2,
    "keyword": 0.6,
    "authority": 0.1,
    "recency": 0.1
  }
}
```
Increases keyword weight for structured fact lookup.

### Authority Query
```json
{
  "type": "authority",
  "query": "verified memory about policies",
  "weights": {
    "vector": 0.2,
    "keyword": 0.1,
    "authority": 0.6,
    "recency": 0.1
  }
}
```
Prioritizes highly-trusted memories.

### Discovery Query
```json
{
  "type": "discovery",
  "query_id": 12345,
  "include_graph": true,
  "max_hops": 3
}
```
Traverses relationships to find context.

## Contradiction Detection During Retrieval

```python
# After retrieving candidates, check for contradictions
contradictions = find_contradictory_pairs(results)
for pair in contradictions:
    # Flag in response
    pair['status'] = 'CONFLICTING'
    pair['conflict_reason'] = pair.reason
    # Still return but mark clearly
    results.append({**pair, 'is_conflict': True})
```

## Performance Characteristics

| Query Type | P50 | P95 | P99 | Notes |
|-----------|-----|-----|-----|-------|
| Semantic (100 results) | 150ms | 400ms | 800ms | Vector search + fusion |
| Factual (100 results) | 100ms | 300ms | 600ms | Keyword + fusion |
| Discovery (3 hops) | 200ms | 500ms | 1000ms | Graph traversal |
| Mixed (all strategies) | 180ms | 450ms | 900ms | Parallel execution |

## References

- Elastisearch Hybrid Search: https://www.elastic.co/guide/en/elasticsearch/reference/current/hybrid-search.html
- pgvector Performance: https://github.com/pgvector/pgvector/wiki/Performance
- PostgreSQL Full-Text Search: https://www.postgresql.org/docs/current/textsearch.html
- Recommendation system ranking: https://arxiv.org/abs/2103.14000

## Related ADRs

- ADR-001: PostgreSQL as source of truth
- ADR-004: Embedding and caching strategy
