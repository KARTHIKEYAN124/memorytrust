# MemoryTrust Research Questions

## Primary Research Question (PRQ)

### PRQ: Can provenance-aware, temporally consistent, self-repairing memory governance reduce poisoning impact and recovery time compared to standard retrieval-augmented generation systems?

**Rationale:**
- Current RAG systems lack governance mechanisms, making them vulnerable to memory poisoning
- Integrating provenance, temporal reasoning, and automated repair should enable early detection and fast recovery
- This RQ bridges system design (MemoryTrust architecture) and security outcomes (poisoning resilience)

**Success Metric:**
- **Primary:** Recovery time reduced from days (manual detection) to minutes (automated detection + repair)
- **Secondary:** Poisoning detection before downstream agent error (100% of test cases)

---

## Secondary Research Questions

### RQ1: Temporal Validity and Information Freshness

**Question:** How much does explicit temporal validity scoring reduce retrieval of outdated or temporally inapplicable information?

**Hypothesis:** Integrating temporal metadata into retrieval ranking reduces temporally invalid results by 15-30% while maintaining or improving precision on temporally valid results.

**Operational Definitions:**
- **Temporal Validity:** A fact remains true during a specified valid time period (e.g., "CEO is Alice" is valid 2024-01-01 to 2024-12-31)
- **Outdated Information:** Retrieved fact outside its valid time period for the query context
- **Retrieval Quality:** Precision@K, Recall@K measured only on temporally valid results

**Measurement:**
- Dataset: WikiQA with temporal annotations + synthetic updates (N=1,000 Q&A pairs)
- Metric: Fraction of retrieved results that are temporally inapplicable for query
  - Standard RAG: Baseline (all results treated as current)
  - MemoryTrust + Temporal: Score results by relevance × temporal applicability
- Expected Result: >15% reduction in temporally invalid results

**Success Criteria:**
- Temporal validity score correlates with ground truth validity (r > 0.7)
- Precision on valid results maintains >90% of baseline
- Outdated results ranked below valid ones in >85% of cases

---

### RQ2: Contradiction Detection and Semantic Consistency

**Question:** Can multi-level contradiction detection (lexical, semantic, logical) identify poisoned statements before they affect agent decisions?

**Hypothesis:** Automated contradiction detection identifies 85%+ of poisoned claims with <5% false positive rate when compared against baseline (no detection).

**Operational Definitions:**
- **Contradiction:** Two retrieved statements are logically incompatible (e.g., "Company X revenue 2024: $1B" vs. "$2B")
- **Semantic Level:** Paraphrased contradictions requiring NLI models to detect
- **Logical Level:** Contradictions requiring reasoning (e.g., "X ⊃ Y" and "X ∧ ¬Y")
- **False Positive:** Legitimate update (e.g., outdated fact replaced) flagged as poisoning

**Measurement:**
- Dataset: FEVER (factual evidence) + synthetic poisoned claims (N=5,000)
- Metrics:
  - Detection Precision: (Correctly identified poisoned) / (Flagged as poisoned)
  - Detection Recall: (Correctly identified poisoned) / (Total poisoned)
  - False Positive Rate: (Legitimate updates flagged) / (All updates)
  - F1 Score: Harmonic mean of precision/recall

**Success Criteria:**
- Poison detection F1 > 0.85 on test set
- False positive rate < 5% on legitimate updates
- Detection latency < 60 seconds
- Works with zero-shot models (no retraining on domain-specific poisoning)

---

### RQ3: Automated Self-Repair and Recovery

**Question:** Can MemoryTrust automatically repair poisoned memory states and restore consistency with high confidence (>90% correctness)?

**Hypothesis:** When contradiction is detected, MemoryTrust can:
1. Identify poisoned source(s) with 80%+ accuracy
2. Repair knowledge base by rolling back or selective removal
3. Verify repair success with <5% residual contradiction rate

**Operational Definitions:**
- **Repair Success:** Final memory state has contradictions resolved
- **Correctness:** Repaired state matches gold-standard truth (from external reference)
- **Confidence:** Probability that repair is correct (from provenance analysis)
- **Residual Contradiction:** Contradictions remaining after repair

**Measurement:**
- Dataset: Knowledge base with intentional poisoning (N=500 scenarios)
- Repair Strategies:
  1. Rollback to last known-good state
  2. Selective removal of poisoned fact
  3. Cascading repair (fix dependent facts)
- Metrics:
  - Repair success rate (% of scenarios with zero residual contradiction)
  - Correctness (% where repaired state matches reference)
  - False negatives (repairs that left poison undetected)
  - Repair time (seconds from detection to completion)

**Success Criteria:**
- 90%+ of repairs succeed without manual intervention
- 95%+ correctness verified against ground truth
- Residual contradictions in <1% of test cases
- Automated repair preferred over manual correction in >80% of cases

---

### RQ4: Provenance-Based Poisoning Source Identification

**Question:** Can provenance tracking accurately identify poisoned sources and distinguish systematic attacks from isolated errors?

**Hypothesis:** Tracing memory decisions back through provenance chains identifies poisoning source with 85%+ accuracy and distinguishes attack patterns (systematic) from errors (random).

**Operational Definitions:**
- **Provenance Accuracy:** Identified source matches actual source of contradiction
- **Attack Pattern:** Multiple poisoned claims share common origin (systematic)
- **Error Pattern:** Isolated false claims from different sources (random errors)
- **Source Attribution:** Tracing why LLM retrieved specific passage

**Measurement:**
- Dataset: Mixed scenarios with synthetic poisoning (N=200)
  - 100 systematic attacks (multiple claims from same poisoned source)
  - 50 isolated errors (single false claims from different sources)
  - 50 clean scenarios (no poison)
- Metrics:
  - Source identification accuracy (% correct source identified)
  - Attack pattern detection (sensitivity/specificity for systematic vs. random)
  - Attribution latency
  - False attribution rate

**Success Criteria:**
- Source identification accuracy > 85%
- Attack pattern detection F1 > 0.80
- Attribution provides specific evidence (passage, timestamp, vector hash)
- Enables automatic response (quarantine, unlearning) for systematic attacks

---

### RQ5: Cross-Tenant Isolation and Multi-Agent Memory Integrity

**Question:** In multi-agent or multi-tenant scenarios, does MemoryTrust prevent poison in one agent/tenant's memory from contaminating others?

**Hypothesis:** Tenant-scoped memory governance maintains per-tenant memory integrity, with zero cross-tenant contradiction propagation.

**Operational Definitions:**
- **Cross-Tenant Contamination:** Poison added to Agent A's memory propagates to Agent B's memory
- **Tenant Isolation:** Each tenant sees only their memory, no contamination from others
- **Contradiction Propagation:** One tenant's contradictions remain scoped to that tenant
- **Multi-Agent Coherence:** All agents see consistent, non-contradictory truth for shared facts

**Measurement:**
- Setup: Shared memory infrastructure with 3 agents, shared knowledge + agent-specific facts
- Poison Scenarios:
  1. Poison injected in Agent A's memory (should not affect B, C)
  2. Shared fact is poisoned (should affect all, trigger coordinated repair)
  3. Agent B's repair should not affect Agent A's specific facts
- Metrics:
  - Cross-tenant leakage rate (% of poison affecting unintended tenant)
  - Repair coordination latency
  - Per-tenant repair success
  - Query isolation (% of queries affected by unintended contamination)

**Success Criteria:**
- Zero cross-tenant contamination in test scenarios
- Per-tenant repair succeeds in >95% of cases
- Shared fact repair coordinated across tenants in <120 seconds
- Tenant query isolation enforced at retrieval layer

---

## Hypothesis Synthesis

| RQ | Hypothesis | Key Metric | Target | Validation |
|--|-----------|-----------|--------|-----------|
| RQ1 | Temporal scoring ↓ outdated retrieval | % temporally invalid results | 15-30% reduction | WikiQA temporal benchmark |
| RQ2 | Multi-level detection ↑ poison detection | F1 on poison detection | > 0.85 | FEVER + synthetic poison |
| RQ3 | Automated repair ↑ recovery | Repair success rate | > 90% | Synthetic KB + ground truth |
| RQ4 | Provenance ↑ source accuracy | Source ID accuracy | > 85% | Mixed attack scenarios |
| RQ5 | Tenant scoping ↓ contamination | Cross-tenant leakage | 0% | Multi-agent setup |

---

## Measurement Hierarchy

```
PRQ (Overall Recovery Time)
 ├─ RQ1 (Information Freshness)
 │   ├─ Temporal metadata quality
 │   ├─ Scoring accuracy
 │   └─ Retrieval ranking impact
 ├─ RQ2 (Contradiction Detection)
 │   ├─ Detection latency
 │   ├─ Precision/Recall
 │   └─ False positive rate
 ├─ RQ3 (Automated Repair)
 │   ├─ Repair success rate
 │   ├─ Correctness verification
 │   └─ Residual contradictions
 ├─ RQ4 (Provenance Attribution)
 │   ├─ Source identification accuracy
 │   ├─ Attack pattern detection
 │   └─ Attribution confidence
 └─ RQ5 (Tenant Isolation)
     ├─ Cross-tenant leakage
     ├─ Per-tenant repair coordination
     └─ Query isolation effectiveness
```

---

## Success Criteria Summary

MemoryTrust achieves its research objectives if it demonstrates:

1. **Temporal Reasoning:** Temporal validity scoring reduces temporally invalid retrieval by 15%+ with high precision
2. **Contradiction Detection:** Identifies 85%+ of poisoned claims with <5% false positive rate
3. **Automated Repair:** Recovers from poisoning in <300 seconds with >90% success rate
4. **Provenance Accuracy:** Identifies poison sources with >85% accuracy, distinguishes attacks from errors
5. **Multi-Tenant Safety:** Zero cross-tenant contamination in multi-agent scenarios

Meeting these criteria establishes MemoryTrust as a viable approach to self-repairing, trustworthy LLM memory governance.

---

## Connection to Literature

Each RQ maps to research gaps identified in literature review:

- **RQ1** addresses Gap 1.3: Temporal awareness in LLM-specific retrieval
- **RQ2** addresses Gap 1.1: Contradiction detection at system level
- **RQ3** addresses Gap 1.2: Proactive repair vs. reactive detection
- **RQ4** addresses Gap 1.4: Targeted unlearning with provenance
- **RQ5** addresses Gap 1.5: Multi-tenant safety in shared systems

Together, they validate the thesis that integrated governance (provenance + temporal + contradiction + repair) outperforms isolated techniques.
