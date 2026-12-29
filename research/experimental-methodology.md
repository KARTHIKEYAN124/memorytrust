# MemoryTrust Experimental Methodology

## Overview

This document defines the experimental framework for validating MemoryTrust's core hypotheses. It covers baselines, proposed approach, datasets, metrics, and statistical testing.

---

## 1. Baselines

### Baseline 1: Vector Search (Semantic Search Only)

**Implementation:**
- Dense passage retrieval using SentenceTransformers (all-MiniLM-L6-v2)
- Semantic similarity scoring: cosine distance in embedding space
- No provenance, temporal, or contradiction detection

**Metrics Measured:**
- Retrieval quality: Precision@K, Recall@K, NDCG@K
- Poison detection: F1, latency (manual)
- Recovery time: Days (manual discovery and correction)

**Purpose:** Establish retrieval-only performance floor.

### Baseline 2: Keyword Search (BM25)

**Implementation:**
- BM25 ranking on stemmed terms
- Pure lexical matching, no semantics

**Metrics Measured:**
- Retrieval quality: Precision@K, Recall@K
- Poison susceptibility: Easily accepts semantically equivalent poison

**Purpose:** Show dense retrieval advantage over keyword-only.

### Baseline 3: Hybrid Search (Semantic + Keyword)

**Implementation:**
- Combine BM25 and semantic scores (50/50 weighting)
- Simple fusion, no governance

**Metrics Measured:**
- Retrieval quality: Precision@K, Recall@K, NDCG@K
- Poison detection: Time to manual discovery

**Purpose:** Show that fusion improves retrieval but doesn't address governance.

### Baseline 4: Vector Search + Basic Deduplication

**Implementation:**
- Dense retrieval with duplicate/near-duplicate removal
- MMR (maximum marginal relevance) ranking
- No contradiction or temporal awareness

**Metrics Measured:**
- Poison detection: Can identify exact duplicates
- Limitation: Missed paraphrased poison

**Purpose:** Show that simple deduplication is insufficient.

### Baseline 5: Knowledge Graph Query (SPARQL)

**Implementation:**
- Structured KB with SPARQL querying
- Explicit relationships and properties
- Manual contradiction resolution (community curation)

**Metrics Measured:**
- Retrieval precision: High (structured data)
- Update latency: Days to weeks (community review)
- Poison detection: Manual review only

**Purpose:** Establish knowledge graph performance for structured domain.

### Baseline 6: Prior Work - BadRAG Study

**Implementation:**
- Reproduce key findings from Huang et al. 2024
- Backdoor attack on RAG system
- No defense mechanism

**Metrics Measured:**
- Attack success rate: Establish vulnerability
- Baseline for improvement measurements

**Purpose:** Validate that standard RAG is vulnerable to documented attacks.

---

## 2. Proposed Approach: MemoryTrust

### Architecture

```
Input Query
    ↓
[Temporal Filter] - Identify query time context
    ↓
[Semantic Retrieval] - Dense retrieval + BM25 fusion
    ↓
[Temporal Validation] - Score by relevance × temporal validity
    ↓
[Contradiction Detection] - Multi-level analysis
    ↓
[Provenance Analysis] - Trace contradiction sources
    ↓
[Auto-Repair] - Rollback or targeted removal
    ↓
Ranked Results
```

### Key Components

1. **Temporal Layer**
   - Extract/infer valid time periods for facts
   - Score facts by temporal applicability
   - Adjust ranking based on temporal match

2. **Contradiction Detection**
   - Lexical: Direct conflicts (regex, string matching)
   - Semantic: NLI models (DeBERTa, RoBERTa-NLI)
   - Logical: Reasoning with parsed triplets (optional v2)

3. **Provenance Tracking**
   - Document lineage for each fact
   - Version control with timestamps
   - Attribution chain for contradictions

4. **Automated Repair**
   - Rollback: Restore previous version
   - Targeted removal: Delete poisoned triple
   - Cascading validation: Check dependents

---

## 3. Datasets

### Dataset 1: WikiQA (Retrieval Quality)

**Source:** Microsoft Research
**Size:** 3,047 Q&A pairs, 29,258 candidate passages
**Task:** Given question, rank passages by relevance
**Metrics:** MAP, MRR, NDCG

**MemoryTrust Adaptation:**
- Add temporal annotations for 500 questions (CEO, price, event facts)
- Inject 20% temporal drift (outdated answers)
- Test temporal validity scoring

**Expected Result:** 15-30% reduction in temporally invalid results

---

### Dataset 2: FEVER (Fact Verification)

**Source:** Facebook Research
**Size:** 185,445 claims with evidence
**Task:** Verify claims against Wikipedia passages
**Metrics:** Precision, Recall, F1 on fact accuracy

**MemoryTrust Adaptation:**
- Synthetic poisoning: Inject contradictions
- 100 scenarios: Lexical conflicts, semantic paraphrases, logical contradictions
- Measure contradiction detection F1

**Expected Result:** F1 > 0.85 on contradiction detection

---

### Dataset 3: Synthetic Knowledge Base (Repair Validation)

**Construction:**
- 1,000 core facts (Wikipedia snapshot)
- 2,000 derived facts (automatically inferred)
- 500 poison scenarios:
  - 250 rollback-solvable
  - 150 removal-solvable
  - 100 cascading-repair-needed

**Metrics:**
- Repair success rate
- Correctness verification
- Residual contradictions
- Repair latency

**Expected Result:** RSR > 0.90, correctness > 0.95

---

### Dataset 4: Question Answering with Temporal Reasoning (QA-Temporal)

**Construction:**
- 1,000 Q&A pairs with temporal constraints
- Example: "Who was CEO of X in 2024?" (answer depends on time)
- Temporal variations:
  - Current facts (valid now)
  - Historical facts (valid in past)
  - Future facts (valid in future)
  - Obsolete facts (no longer valid)

**Metrics:**
- Accuracy on temporal constraints
- NDCG considering temporal validity

**Expected Result:** 85%+ accuracy on temporal constraints

---

### Dataset 5: Multi-Agent Memory (Isolation Testing)

**Construction:**
- 3 agents with shared + agent-specific memory
- Shared facts: 500 statements all agents know
- Agent-specific facts: 100 each
- Poison scenarios:
  - Agent A: Local poison (should not affect B, C)
  - Shared: Global poison (affects all)

**Metrics:**
- Cross-tenant leakage rate
- Per-tenant repair success

**Expected Result:** Zero cross-tenant contamination

---

### Dataset 6: Domain-Specific (Generalization Testing)

**Domains:**
- **Legal:** Court decisions, precedent contradictions
- **Medical:** Treatment guidelines, symptom contradictions
- **News:** Time-sensitive information with updates

**Purpose:** Show MemoryTrust generalizes beyond Wikipedia/general QA

---

## 4. Evaluation Metrics

### 4.1 Retrieval Quality Metrics

**Precision@K**
- Definition: (Relevant results in top K) / K
- Target: >0.80

**Recall@K**
- Definition: (Relevant results in top K) / (Total relevant)
- Target: >0.70

**NDCG@K**
- Normalized Discounted Cumulative Gain
- Accounts for ranking order
- Target: >0.75

**MAP (Mean Average Precision)**
- Average precision across all queries
- Target: >0.70

---

### 4.2 Poison Detection Metrics

**Precision**
- (Correctly identified poison) / (Flagged as poison)
- Target: >0.95

**Recall**
- (Correctly identified poison) / (Total poison)
- Target: >0.85

**F1 Score**
- Harmonic mean of precision/recall
- Target: >0.85

**False Positive Rate (FPR)**
- (Legitimate updates flagged) / (All legitimate updates)
- Target: <0.05

**Detection Latency**
- Time from poison injection to detection
- Target: <60 seconds

---

### 4.3 Repair Metrics

**Repair Success Rate**
- (Scenarios where repair resolves contradictions) / (Total scenarios)
- Target: >0.90

**Correctness**
- (Repaired state matches gold truth) / (Total repaired)
- Target: >0.95

**Residual Contradiction Rate**
- (Contradictions remaining) / (Initial contradictions)
- Target: <0.01

**Repair Time**
- Time from detection to completion
- Target: <300 seconds

**Automation Rate**
- (Repairs without human intervention) / (Total repairs)
- Target: >0.95

---

### 4.4 System Metrics

**Latency**
- P50, P95, P99 response time
- Target: P50 < 100ms, P99 < 500ms

**Throughput**
- Queries per second
- Target: >1,000 QPS

**Memory Overhead**
- Additional storage for provenance, temporal metadata
- Target: <20% overhead vs. baseline

**CPU Overhead**
- Computational cost of contradiction detection
- Target: <50% additional CPU

---

### 4.5 Temporal Validity Metrics

**Temporal Consistency (TC)**
- Correlation between predicted validity and ground truth
- Target: Pearson r > 0.70

**Temporal Invalid Retrieval (TIR)**
- Fraction of results outside valid time period
- Baseline: TIR(no temporal filtering)
- Target: TIR(MemoryTrust) ≤ 85% of baseline

**Temporal Precision@K**
- (Temporally valid results in top K) / K
- Target: >0.90

---

## 5. Ablation Study Plan

**Goal:** Determine which components contribute to overall performance.

### Ablation 1: Temporal Scoring

**Experiment:** Disable temporal validity scoring
- Result: Should degrade temporal precision
- Expected degradation: 15-30%

### Ablation 2: Contradiction Detection

**Experiment:** Disable multi-level contradiction detection
- Result: Should miss paraphrased poison
- Expected: Precision drop to 0.70-0.80

### Ablation 3: Multi-Level Contradiction (Lexical Only)

**Experiment:** Use only lexical contradiction detection
- Result: Miss semantic/logical contradictions
- Expected: Recall drop to 0.60-0.70

### Ablation 4: Provenance Analysis

**Experiment:** Disable provenance tracking
- Result: Cannot identify poison source or dependencies
- Expected: Repair success drops to <0.80

### Ablation 5: Automated Repair

**Experiment:** Detect poison but disable auto-repair
- Result: Requires manual intervention
- Expected: Recovery time increases to hours/days

### Ablation 6: Cascading Validation

**Experiment:** Repair poisoned fact but skip dependent validation
- Result: Residual contradictions remain
- Expected: Residual contradiction rate >0.1

**Summary Table:**

| Component | Ablation Effect | Metric Degradation |
|-----------|-----------------|-------------------|
| Temporal Scoring | Outdated retrieval increases | TIR +15-30% |
| Contradiction Detection | Missed poison | Recall drops to 0.60-0.70 |
| Lexical-only Detection | Semantic poison missed | Recall drops to 0.60-0.70 |
| Provenance Analysis | Blind repair attempts | Success rate <0.80 |
| Auto-Repair | Manual intervention required | Recovery time +1000x |
| Cascading Validation | Dependent corruption | Residual contradictions +10x |

---

## 6. Statistical Significance Testing

### Test Framework

**Hypothesis Testing:**
- Null Hypothesis (H0): MemoryTrust = Baselines
- Alternative Hypothesis (H1): MemoryTrust > Baselines

**Significance Level:** α = 0.05

### Primary Tests

**Test 1: Poison Detection F1 Score**
- Method: T-test (paired samples)
- Samples: 500 test scenarios
- Comparison: MemoryTrust F1 vs. each baseline F1
- Significance: p < 0.05 required

**Test 2: Recovery Time**
- Method: Wilcoxon signed-rank test (non-parametric)
- Samples: 500 attack scenarios
- Measurement: Time from poison to resolution
- Comparison: MemoryTrust vs. baseline (manual)
- Significance: p < 0.05 required

**Test 3: Temporal Validity Accuracy**
- Method: McNemar's test (categorical)
- Samples: 1,000 temporal queries
- Measurement: Accuracy on temporal constraints
- Comparison: MemoryTrust vs. temporal-unaware baseline
- Significance: p < 0.05 required

### Secondary Tests

**Test 4: Retrieval NDCG@10**
- Method: T-test with Bonferroni correction (multiple comparisons)
- Comparison: MemoryTrust vs. 5 baselines
- Significance: p < 0.01 (conservative, 5 comparisons)

**Test 5: Repair Success Rate**
- Method: Proportions test (binomial)
- Samples: 500 repair scenarios
- Hypothesis: RSR > 0.90
- Significance: p < 0.05

### Confidence Intervals

For all primary metrics:
- Report 95% confidence intervals
- Include mean, std deviation, min/max
- Sample size justifies interval width

### Multiple Comparisons Correction

**Method:** Bonferroni correction
- Number of tests: 6 primary
- Adjusted α: 0.05 / 6 ≈ 0.008
- Conservative: Account for multiple tests

---

## 7. Experiment Timeline

### Phase 1: Baseline Establishment (Weeks 1-2)
- Implement 6 baselines
- Run retrieval quality tests
- Establish performance floor

### Phase 2: Component Validation (Weeks 3-6)
- Test H1: Temporal scoring (1 week)
- Test H2: Contradiction detection (2 weeks)
- Test H3: Repair automation (1 week)

### Phase 3: Integration (Weeks 7-8)
- Test H4: Attack prevention (1 week)
- Test H5: Targeted unlearning (1 week)

### Phase 4: Ablation & Robustness (Weeks 9-10)
- Ablation studies (1 week)
- Adversarial robustness (1 week)

### Phase 5: Cross-Domain (Weeks 11-12)
- Domain-specific evaluation (legal, medical, news)
- Generalization analysis

### Phase 6: Statistical Analysis & Reporting (Weeks 13-14)
- Significance testing
- Result synthesis
- Publication preparation

---

## 8. Failure Mode Analysis

### Failure Mode 1: False Negatives in Contradiction Detection

**Scenario:** Poison not detected
**Trigger:** Sophisticated paraphrasing or logical obfuscation
**Mitigation:**
- Multi-level detection reduces but doesn't eliminate FN
- Fallback: Flagged as uncertain, requires manual verification
- Measured: FN rate tracked throughout experiments

### Failure Mode 2: Incorrect Repair

**Scenario:** Repair removes correct fact instead of poison
**Trigger:** Ambiguous case (legitimate update vs. poisoning)
**Mitigation:**
- Repair confidence score requires human review if <0.80
- Cascading validation catches damage
- Measured: Collateral damage rate <1%

### Failure Mode 3: Temporal Metadata Unavailable

**Scenario:** No temporal information for fact
**Trigger:** Fact added without time annotation
**Mitigation:**
- Default to safe assumption (assume current/valid)
- Or require temporal annotation before ingestion
- Measured: Fallback rate and accuracy

### Failure Mode 4: Latency Impact

**Scenario:** Contradiction detection too slow for real-time use
**Trigger:** Complex facts requiring multi-level analysis
**Mitigation:**
- Tiered detection: Fast (lexical) → medium (semantic) → slow (logical)
- Early exit if already confident
- Measured: Latency P50, P95, P99

### Failure Mode 5: Cross-Domain Generalization

**Scenario:** System trained on Wikipedia doesn't work on legal/medical
**Trigger:** Different contradiction patterns, terminology
**Mitigation:**
- Domain adaptation for NLI models
- Measured: F1 score by domain

---

## 9. Data Quality Assurance

### Gold Standard Annotation

For each dataset, human annotation of:
- Temporal validity (100 samples)
- Contradiction ground truth (100 samples)
- Repair correctness (100 samples)

**Annotation Guidelines:**
- 2 annotators per sample
- Cohen's kappa > 0.80 for agreement
- Adjudication for disagreements

### Validation Procedures

**Procedure 1: Consistency Check**
- Same query run multiple times
- Results should be identical

**Procedure 2: Reverse Check**
- Remove poison, verify system returns clean
- Then re-add, verify detection
- Bidirectional validation

**Procedure 3: Contamination Check**
- Test with clean baseline data
- Should have zero poison detection false positives

---

## 10. Reporting

### Metrics Reporting Template

```
Metric: [Name]
Definition: [Formal definition]
Baseline: [Value ± CI]
MemoryTrust: [Value ± CI]
Improvement: [Percent change]
Statistical Significance: p = [value], [significant/not significant]
Practical Significance: [Assessment of real-world impact]
```

### Results Presentation

- Tables with 95% CIs for all primary metrics
- Plots showing distributions (violin plots)
- Comparison tables (MemoryTrust vs. each baseline)
- Failure rate analysis
- Latency distributions (P50/P95/P99)

### Limitations Discussion

- Sample size limitations
- Dataset biases
- Generalization concerns
- Future work
