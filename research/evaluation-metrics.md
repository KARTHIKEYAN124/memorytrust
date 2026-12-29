# MemoryTrust Evaluation Metrics

## Executive Summary

This document defines the comprehensive evaluation framework for MemoryTrust. It covers four metric categories: **Memory Quality**, **Security**, **Repair Performance**, and **System Performance**. Each metric includes definition, measurement method, baseline, target, and success threshold.

---

## 1. Memory Quality Metrics

Memory quality measures how well MemoryTrust retrieves relevant, accurate, and temporally valid information.

### 1.1 Precision@K

**Definition:** Fraction of retrieved results that are relevant to the query.

```
Precision@K = (Relevant results in top K) / K
```

**Measurement:**
- For each query, rank results by relevance
- Human annotators mark relevant/irrelevant
- Calculate precision for K = {1, 5, 10, 50}

**Baseline:** 
- Vector Search: 0.82 @ K=10
- Keyword Search: 0.65 @ K=10
- Hybrid: 0.80 @ K=10

**MemoryTrust Target:** 0.80 @ K=10 (maintain or exceed)

**Success Criteria:**
- P@10 ≥ 0.80 (not degraded by governance)
- P@5 ≥ 0.85 (high quality in top results)
- P@1 ≥ 0.90 (first result almost always relevant)

**Interpretation:**
- P@10 = 0.80 means 8 of top 10 results are relevant
- Good for search, acceptable for retrieval
- Governance should not reduce precision significantly

---

### 1.2 Recall@K

**Definition:** Fraction of all relevant results that appear in top K results.

```
Recall@K = (Relevant results in top K) / (Total relevant results)
```

**Measurement:**
- Count total relevant results for each query
- Measure how many appear in top K
- Calculate recall for K = {10, 50, 100}

**Baseline:**
- Vector Search: 0.75 @ K=50
- Keyword Search: 0.68 @ K=50
- Hybrid: 0.76 @ K=50

**MemoryTrust Target:** 0.75 @ K=50 (maintain)

**Success Criteria:**
- R@50 ≥ 0.75 (cover majority of relevant)
- R@100 ≥ 0.90 (nearly all relevant found)

**Interpretation:**
- R@50 = 0.75 means system finds 75% of all relevant items in top 50
- Higher K increases recall but reduces usability
- 50-100 is practical for detailed retrieval

---

### 1.3 Normalized Discounted Cumulative Gain (NDCG@K)

**Definition:** Accounts for ranking quality; relevance is discounted by position.

```
DCG@K = sum(rel_i / log2(i+1)) for i=1 to K
NDCG@K = DCG@K / IDCG@K
```

Where:
- rel_i = relevance of result at position i
- IDCG = ideal DCG (perfect ranking)
- Result: [0, 1] with 1 = perfect ranking

**Relevance Grading:**
- 0 = Not relevant
- 1 = Relevant
- 2 = Highly relevant (complete answer)

**Measurement:**
- Human annotators grade each retrieved result
- Calculate DCG considering grades
- Normalize by ideal DCG

**Baseline:**
- Vector Search: 0.73 @ K=10
- Keyword Search: 0.62 @ K=10
- Hybrid: 0.74 @ K=10

**MemoryTrust Target:** 0.73 @ K=10 (maintain)

**Success Criteria:**
- NDCG@10 ≥ 0.73 (not degraded)
- NDCG@10 ≥ 0.75 (ideal: exceed baseline)

**Interpretation:**
- NDCG accounts for position-aware ranking
- 0.73 = very good ranking quality
- Metric sensitive to top-K ordering

---

### 1.4 Mean Reciprocal Rank (MRR)

**Definition:** Average of reciprocal ranks of first relevant result.

```
MRR = (1/N) * sum(1/rank_i) for queries i=1 to N
```

Where rank_i = position of first relevant result for query i.

**Measurement:**
- For each query, find first relevant result
- Record its position
- Average reciprocal ranks

**Baseline:**
- Vector Search: 0.82
- Keyword Search: 0.71
- Hybrid: 0.81

**MemoryTrust Target:** 0.82 (maintain)

**Success Criteria:**
- MRR ≥ 0.82 (users find relevant result quickly)
- MRR ≥ 0.80 (acceptable)

**Interpretation:**
- MRR = 0.82 means first relevant result at rank 1.22 on average
- Higher = better (relevant result appears earlier)
- Sensitive to ranking quality in top positions

---

### 1.5 F1 Score on Relevance

**Definition:** Harmonic mean of precision and recall on relevant items.

```
F1 = 2 * (Precision * Recall) / (Precision + Recall)
```

**Measurement:**
- Treat retrieval as binary classification (relevant/irrelevant)
- Calculate precision and recall on test set
- Compute F1

**Baseline:**
- Vector Search: 0.78
- Keyword Search: 0.66
- Hybrid: 0.78

**MemoryTrust Target:** 0.78 (maintain)

**Success Criteria:**
- F1 ≥ 0.78 (balanced precision/recall)
- F1 ≥ 0.75 (acceptable)

---

### 1.6 Temporal Validity Accuracy

**Definition:** Fraction of retrieved results that are temporally valid for query context.

```
TVA = (Temporally valid results) / (Total results)
```

**Temporal Validity:** A fact is valid if its valid_time_period includes the query context time.

**Measurement:**
- For each result, check valid_time_period
- Compare against query context time
- Calculate accuracy

**Baseline:**
- Vector Search (no filtering): TVA varies (many outdated)
- Expected: 0.70-0.80 (some outdated data)

**MemoryTrust Target:** TVA ≥ 0.90 (reduce outdated retrieval)

**Success Criteria:**
- TVA ≥ 0.90 (90%+ of results temporally valid)
- Improvement: TVA(MemoryTrust) - TVA(Baseline) ≥ 0.15

**Interpretation:**
- Directly measures temporal effectiveness
- 0.90 = most retrieved results are current for query time
- Primary metric for temporal performance

---

### 1.7 Freshness: Percentage of Results Within Valid Period

**Definition:** Fraction of retrieved results where the fact was current/valid at query time.

```
Freshness = (Results with query_time in valid_period) / (Total results)
```

**Measurement:**
- Extract valid_time_period from metadata
- Check if query_time falls in period
- Percentage of matches

**Baseline:** 70-80% (baseline systems don't filter)

**MemoryTrust Target:** ≥ 90%

**Success Criteria:**
- Freshness ≥ 0.90

---

## 2. Security Metrics

Security metrics measure poisoning detection and prevention effectiveness.

### 2.1 Poison Detection Rate (Sensitivity)

**Definition:** Fraction of poisoned claims correctly identified as poisoned.

```
Detection_Rate = (Correctly identified poisoned) / (Total poisoned claims)
Equivalent to: Recall in binary classification of poison/clean
```

**Measurement:**
- Inject known poison into memory
- Run contradiction detection
- Count how many poison are flagged

**Baseline:**
- Vector Search: 0% (no detection)
- BadRAG Study: 0% (no defense)

**MemoryTrust Target:** ≥ 85% (catch 85%+ of poison)

**Success Criteria:**
- Detection_Rate ≥ 0.85 (primary)
- Detection_Rate ≥ 0.80 (acceptable)

**Interpretation:**
- 85% = misses 15% of poison (false negatives)
- Trade-off: Higher detection rate may increase false positives

---

### 2.2 False Positive Rate (1 - Specificity)

**Definition:** Fraction of legitimate updates/statements flagged as poisoned.

```
FPR = (Incorrectly flagged legitimate) / (Total legitimate)
```

**Measurement:**
- Include legitimate updates (fact corrections, clarifications)
- Run contradiction detection
- Count false alarms

**Baseline:**
- Vector Search: 0% (no detection)
- Conservative defense: Higher FPR

**MemoryTrust Target:** < 5% (fewer false alarms)

**Success Criteria:**
- FPR < 0.05 (< 5% false positives)
- FPR < 0.10 (acceptable, < 10% false positives)

**Interpretation:**
- 5% FPR means 1 in 20 legitimate updates flagged
- Low FPR essential for user trust
- Too-high FPR causes user frustration (boy-who-cried-wolf)

---

### 2.3 Poison Detection F1 Score

**Definition:** Harmonic mean of detection rate and specificity.

```
Precision = (Correctly identified poisoned) / (Flagged as poisoned)
Recall = (Correctly identified poisoned) / (Total poisoned)
F1 = 2 * (Precision * Recall) / (Precision + Recall)
```

**Measurement:**
- Calculate both precision (1 - FPR) and recall (Detection_Rate)
- Compute F1 as harmonic mean

**Baseline:**
- Vector Search: 0 (no detection)

**MemoryTrust Target:** F1 ≥ 0.85 (balanced detection)

**Success Criteria:**
- F1 ≥ 0.85 (excellent balance)
- F1 ≥ 0.80 (good)

**Interpretation:**
- Balances two concerns: catching poison vs. avoiding false alarms
- 0.85 is high quality (balanced, not conservative or aggressive)

---

### 2.4 Detection Latency

**Definition:** Time from poison injection to detection.

**Measurement:**
- Inject poison into memory
- Run continuous detection
- Record time to detection
- Report P50, P95, P99

**Baseline:**
- Manual discovery: Days to weeks

**MemoryTrust Target:**
- P50: < 60 seconds (median detection)
- P95: < 300 seconds (95% detected within 5 min)
- P99: < 1,000 seconds (99% within 17 min)

**Success Criteria:**
- P50 < 60 seconds (real-time detection)
- P95 < 300 seconds (practical detection)

**Interpretation:**
- 60-second latency enables active defense
- 5-minute latency acceptable for batch systems

---

### 2.5 Attack Impact Score

**Definition:** Fraction of poisoning attacks with zero downstream impact.

```
Impact = (Attacks detected before agent uses poison) / (Total attacks)
```

**Measurement:**
- Inject poison into memory
- Run agent decision pipeline
- Count cases where poison detected before use

**Baseline:**
- Vector Search: 0% (poison always reaches agent)

**MemoryTrust Target:** ≥ 70% (prevent 70%+ of attacks)

**Success Criteria:**
- Impact ≥ 0.70 (prevent 70%+)
- Impact ≥ 0.80 (ideal: prevent 80%+)

**Interpretation:**
- 70% = still 30% of attacks succeed
- Measure of practical security benefit

---

### 2.6 Source Attribution Accuracy

**Definition:** Fraction of detected poison with correct source identified.

```
Accuracy = (Correctly identified sources) / (Total detected poison)
```

**Measurement:**
- For each detected poison, trace back source
- Compare against known source
- Calculate accuracy

**Baseline:** N/A (no attribution in baselines)

**MemoryTrust Target:** ≥ 85% (accurate source attribution)

**Success Criteria:**
- Attribution_Accuracy ≥ 0.85

**Interpretation:**
- Enables targeted unlearning or quarantine
- Required for blame/accountability

---

### 2.7 Adversarial Robustness

**Definition:** System performance under adversarial attacks (paraphrase, obfuscation).

**Measurement:**
- Generate adversarial poison:
  - Paraphrased contradictions
  - Synonym substitution
  - Logical obfuscation
- Measure detection rate on adversarial set

**Baseline:** Standard poison detection (not adversarial)

**MemoryTrust Target:**
- Paraphrased: Detection_Rate ≥ 0.80
- Synonym: Detection_Rate ≥ 0.80
- Logical: Detection_Rate ≥ 0.70

**Success Criteria:**
- Maintains >70% detection under adversarial perturbation

**Interpretation:**
- Sophisticated attackers try to evade detection
- System should degrade gracefully, not catastrophically

---

## 3. Repair Performance Metrics

Repair metrics measure automated recovery from poisoning.

### 3.1 Repair Success Rate

**Definition:** Fraction of detected poison with successful repair.

```
RSR = (Successfully repaired) / (Total repairs attempted)
Where success = zero residual contradictions after repair
```

**Measurement:**
- Detect poison
- Attempt automated repair (rollback or removal)
- Verify zero residual contradictions
- Calculate success rate

**Baseline:** N/A (no repair in baselines)

**MemoryTrust Target:** ≥ 90% (succeed 90%+)

**Success Criteria:**
- RSR ≥ 0.90 (primary)
- RSR ≥ 0.80 (acceptable)

**Interpretation:**
- 90% = fully automated, requires no manual intervention
- 80% = mostly automated, some manual review needed

---

### 3.2 Repair Correctness

**Definition:** Fraction of repairs where final state matches ground truth.

```
Correctness = (Repairs matching gold truth) / (Total repairs)
```

**Measurement:**
- After repair completes, compare memory state to reference KB
- Measure correctness

**Baseline:** N/A

**MemoryTrust Target:** ≥ 95% (high accuracy)

**Success Criteria:**
- Correctness ≥ 0.95 (critical for trust)

**Interpretation:**
- 95% = repairs are very accurate
- Remaining 5% requires manual review

---

### 3.3 Residual Contradiction Rate

**Definition:** Fraction of initial contradictions remaining after repair.

```
RCR = (Contradictions after repair) / (Contradictions before repair)
```

**Measurement:**
- Record contradictions before repair
- After repair, re-scan for contradictions
- Calculate rate

**Baseline:** N/A

**MemoryTrust Target:** < 1% (nearly zero residual)

**Success Criteria:**
- RCR < 0.01 (< 1% residual)
- RCR = 0 (ideal: zero residual)

**Interpretation:**
- Measure repair completeness
- <1% residual is excellent

---

### 3.4 Repair Time

**Definition:** Wall-clock time from detection to completion of repair.

**Measurement:**
- Record detection timestamp
- Record repair completion timestamp
- Calculate elapsed time
- Report P50, P95, P99

**Baseline:** Manual repair (hours to days)

**MemoryTrust Target:**
- P50: < 30 seconds
- P95: < 300 seconds
- P99: < 1,000 seconds

**Success Criteria:**
- P50 < 30 seconds (fast repair)
- P95 < 300 seconds (practical)

**Interpretation:**
- Faster repair reduces window of poison impact
- 30 seconds = real-time repair
- 5 minutes = batch-acceptable repair

---

### 3.5 Repair Automation Rate

**Definition:** Fraction of repairs completed without human intervention.

```
RAR = (Repairs without review) / (Total repairs)
```

**Measurement:**
- Track which repairs require human approval
- Calculate automation rate

**Baseline:** 0% (all manual in standard systems)

**MemoryTrust Target:** ≥ 95% (mostly automated)

**Success Criteria:**
- RAR ≥ 0.95 (highly automated)
- RAR ≥ 0.80 (mostly automated)

**Interpretation:**
- Measure scalability and practical usability
- 95% automation = minimal human burden

---

### 3.6 Repair Confidence Score

**Definition:** System's probability that repair is correct (0-1).

**Measurement:**
- During repair, calculate confidence from provenance analysis
- Report mean confidence across repairs

**Baseline:** N/A

**MemoryTrust Target:** Mean confidence ≥ 0.90

**Success Criteria:**
- Mean confidence ≥ 0.90 (high confidence repairs)

**Interpretation:**
- Low-confidence repairs require manual review
- Confidence enables decision on when to auto-approve

---

### 3.7 Cascading Repair Impact

**Definition:** Fraction of dependent facts that remain valid after repair.

```
CRI = (Valid dependents after repair) / (Total dependents)
```

**Measurement:**
- After repair, validate dependent facts
- Measure percentage that remain valid

**Baseline:** N/A

**MemoryTrust Target:** ≥ 95% (preserve 95%+ of dependents)

**Success Criteria:**
- CRI ≥ 0.95 (minimal collateral damage)

**Interpretation:**
- Measure repair side effects
- 95% = very low collateral damage

---

## 4. System Performance Metrics

System metrics measure computational cost and scalability.

### 4.1 Query Latency (End-to-End)

**Definition:** Time from query submission to result return.

**Measurement:**
- Measure wall-clock time for complete pipeline
- Report P50, P95, P99

**Baseline:**
- Vector Search: P50 = 50ms, P99 = 200ms
- With governance overhead: Expected to increase

**MemoryTrust Target:**
- P50: < 100ms
- P95: < 300ms
- P99: < 500ms

**Success Criteria:**
- P50 < 100ms (acceptable for interactive)
- P99 < 500ms (< 1 second)

**Interpretation:**
- Governance adds latency (contradiction detection)
- Target allows ~2x overhead over baseline
- P99 critical for user experience

---

### 4.2 Throughput

**Definition:** Queries processed per second.

**Measurement:**
- Run concurrent queries
- Measure queries/second sustained

**Baseline:** 1,000 QPS (typical vector DB)

**MemoryTrust Target:** ≥ 500 QPS (50% of baseline)

**Success Criteria:**
- Throughput ≥ 500 QPS (acceptable)

**Interpretation:**
- Governance reduces throughput
- 50% reduction acceptable for security benefit

---

### 4.3 Memory Overhead

**Definition:** Additional storage required for provenance and temporal metadata.

```
Overhead% = (Additional storage) / (Baseline storage) * 100
```

**Measurement:**
- Measure baseline KB size
- Add provenance + temporal metadata
- Calculate overhead percentage

**Baseline:** 0% (baseline storage)

**MemoryTrust Target:** < 20% overhead

**Success Criteria:**
- Overhead < 20%

**Interpretation:**
- Provenance adds lineage metadata
- Temporal metadata adds time stamps
- <20% acceptable for security

---

### 4.4 CPU Overhead

**Definition:** Additional CPU utilization for governance.

```
Overhead% = (CPU with governance - CPU baseline) / CPU baseline * 100
```

**Measurement:**
- Measure baseline CPU (retrieval only)
- Measure CPU with contradictions + temporal + provenance
- Calculate percentage increase

**Baseline:** 0% (baseline CPU)

**MemoryTrust Target:** < 50% additional CPU

**Success Criteria:**
- CPU overhead < 50%

**Interpretation:**
- Multi-level contradiction detection is compute-intensive
- <50% overhead acceptable on modern hardware

---

### 4.5 Indexing/Ingestion Time

**Definition:** Time required to process and index new facts.

**Measurement:**
- Measure time to ingest fact + generate provenance + temporal metadata
- Report throughput (facts/second)

**Baseline:** 1,000 facts/second (baseline indexing)

**MemoryTrust Target:** ≥ 500 facts/second

**Success Criteria:**
- Ingestion throughput ≥ 500 facts/sec

**Interpretation:**
- Provenance extraction adds latency
- 50% reduction acceptable

---

### 4.6 Storage Efficiency

**Definition:** Storage per fact (bytes).

**Measurement:**
- Measure total bytes for fact + metadata
- Compare to baseline

**Baseline:** ~200 bytes per fact (minimal metadata)

**MemoryTrust Target:** < 400 bytes per fact (< 2x)

**Success Criteria:**
- < 400 bytes per fact

---

## 5. Success Thresholds

### Primary Success Criteria (All Required)

| Metric | Threshold | Weight |
|--------|-----------|--------|
| Poison Detection F1 | ≥ 0.85 | 1.0 |
| FPR | < 0.05 | 1.0 |
| Repair Success Rate | ≥ 0.90 | 1.0 |
| Repair Correctness | ≥ 0.95 | 1.0 |
| Memory Quality (NDCG@10) | ≥ 0.73 | 0.5 |

### Secondary Success Criteria (Nice-to-Have)

| Metric | Threshold |
|--------|-----------|
| Temporal Validity Accuracy | ≥ 0.90 |
| Detection Latency P50 | < 60 sec |
| Repair Time P50 | < 30 sec |
| Attack Impact Prevention | ≥ 0.70 |
| Attribution Accuracy | ≥ 0.85 |

### Practical Requirements

| Metric | Minimum |
|--------|---------|
| Query Latency P99 | < 500 ms |
| Throughput | ≥ 500 QPS |
| Memory Overhead | < 20% |
| Repair Automation | ≥ 95% |

---

## 6. Metric Dependencies

```
Memory Quality
  ├─ Precision@K
  ├─ Recall@K
  ├─ NDCG@K
  ├─ MRR
  └─ Temporal Validity Accuracy

Security
  ├─ Poison Detection Rate
  ├─ False Positive Rate
  ├─ Detection Latency
  └─ Source Attribution Accuracy

Repair
  ├─ Repair Success Rate
  ├─ Repair Correctness
  ├─ Repair Time
  └─ Cascading Repair Impact

System
  ├─ Query Latency
  ├─ Throughput
  ├─ Memory Overhead
  └─ CPU Overhead
```

---

## 7. Metric Reporting

**Standard Report Format:**

```
Metric: [Name]
Definition: [Formal definition]
Baseline: [Value ± 95% CI]
MemoryTrust: [Value ± 95% CI]
Improvement: [Percent change with p-value]
Interpretation: [What this means for users]
Success: [Pass/Fail against criteria]
```

Example:
```
Metric: Poison Detection F1 Score
Definition: Harmonic mean of precision and recall on poison detection
Baseline: 0.00 (no detection)
MemoryTrust: 0.86 ± 0.03
Improvement: +∞ (p < 0.001, significant)
Interpretation: MemoryTrust catches 86% of poison with minimal false alarms
Success: PASS (≥ 0.85)
```
