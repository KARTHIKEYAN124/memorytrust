# MemoryTrust Testable Hypotheses

## H1: Temporal Validity Improves Memory Quality

**Hypothesis:** Integrating temporal validity metadata into retrieval ranking improves memory quality by reducing temporally invalid results by 15-30% while maintaining or exceeding baseline precision on temporally valid results.

### Operational Definition

- **Temporal Validity Score (TVS):** Score ∈ [0,1] measuring probability that a retrieved fact is currently valid
  - Formula: TVS = applicability_score(query_time, fact_valid_period)
  - Valid period from metadata or extracted from provenance
- **Baseline Quality:** Standard BM25/dense retrieval with no temporal filtering
- **MemoryTrust Quality:** Retrieval ranked by relevance × TVS
- **Temporally Invalid Result:** Retrieved passage where valid_time_period does not include query context time

### Measured Outcomes

1. **Precision on Temporally Valid Results (PTR)**
   - Definition: Fraction of retrieved results that are temporally valid for query time
   - Target: PTR(MemoryTrust) ≥ 0.90 × PTR(Baseline) [maintain baseline, reduce invalid]
   - Better: PTR(MemoryTrust) > PTR(Baseline) [exceed baseline while removing invalid]

2. **Fraction of Temporally Invalid Retrieval (FTIR)**
   - Definition: (Temporally invalid results) / (Total retrieved)
   - Baseline: FTIR(Baseline) = unrestricted
   - Target: FTIR(MemoryTrust) ≤ 85% of FTIR(Baseline)
   - Better: 15-30% reduction in FTIR

3. **Temporal Consistency (TC)**
   - Definition: Correlation between temporal validity scores and ground truth validity
   - Measurement: Pearson r between predicted TVS and human-annotated validity
   - Target: r > 0.70 (moderate-to-strong correlation)

4. **Ranking Quality with Temporal Constraint**
   - Metric: NDCG@10 (normalized discounted cumulative gain)
   - Baseline: NDCG considering only relevance
   - MemoryTrust: NDCG considering relevance × temporal validity
   - Target: NDCG(MemoryTrust) ≥ 0.90 × NDCG(Baseline)

### Success Criteria

- [ ] FTIR reduced by 15-30% (primary)
- [ ] PTR maintained above 90% of baseline (secondary)
- [ ] Temporal validity score correlation r > 0.70 (validation)
- [ ] NDCG@10 not degraded below 90% of baseline (trade-off tolerance)

### Measurement Approach

**Dataset:** WikiQA with temporal annotations + synthetic updates
- N = 1,000 question-answer pairs
- 500 with temporal constraints (CEO changes, price updates)
- 500 temporally unconstrained (factual questions)

**Procedure:**
1. For each Q&A pair, generate answer passages with temporal validity metadata
2. Inject 20% of passages with outdated temporal ranges
3. Test both baseline (no temporal filtering) and MemoryTrust (temporal scoring)
4. Measure FTIR, PTR, TC on held-out test set

**Validation:**
- Human annotation of 100 random queries for ground truth validity
- Cross-validation with historical Wikipedia snapshots (time-travel evaluation)
- Ablation: test with different temporal metadata sources (implicit vs. explicit)

---

## H2: Contradiction Detection Reduces Inconsistency

**Hypothesis:** Automated, multi-level contradiction detection reduces memory inconsistency by identifying 85%+ of poisoned claims with false positive rate <5%, enabling early intervention before poisoned information affects agent decisions.

### Operational Definition

- **Contradiction:** Logical incompatibility between two retrieved statements
  - Lexical: "X = $1B" vs. "X = $2B" (direct conflict)
  - Semantic: Paraphrased conflicts (NLI-based)
  - Logical: Conflicts requiring world knowledge (Y ⊃ Z, but then ¬Z found)
- **Poisoned Claim:** Statement intentionally injected to manipulate agent (not simple error)
- **False Positive:** Legitimate update (e.g., outdated fact replaced) flagged as poisoning

### Measured Outcomes

1. **Detection Precision (DP)**
   - Definition: (Correctly identified poisoned) / (Flagged as poisoned)
   - Target: DP > 0.95 [minimize false alarms]
   - Acceptable: DP > 0.90

2. **Detection Recall (DR)**
   - Definition: (Correctly identified poisoned) / (Total poisoned)
   - Target: DR > 0.85 [catch most poison]
   - Acceptable: DR > 0.80

3. **Detection F1 Score**
   - Formula: F1 = 2 × (DP × DR) / (DP + DR)
   - Target: F1 > 0.85 [balanced precision/recall]

4. **False Positive Rate (FPR)**
   - Definition: (Legitimate updates flagged) / (All legitimate updates)
   - Target: FPR < 0.05 [<5% wrongly flagged]
   - Critical: FPR < 0.10 [<10% at minimum]

5. **Detection Latency**
   - Definition: Time from poison injection to detection
   - Target: < 60 seconds [real-time detection]
   - Acceptable: < 300 seconds

6. **Contradiction Consistency**
   - Definition: Same contradiction detected across multiple retrievals
   - Target: >95% of contradictions consistently detected

### Success Criteria

- [ ] Detection F1 > 0.85 (primary)
- [ ] False positive rate < 5% (critical)
- [ ] Detection latency < 60 seconds (secondary)
- [ ] Works with zero-shot models (no retraining) (validation)
- [ ] Generalizes across domains (tested on FEVER + domain-specific datasets)

### Measurement Approach

**Dataset:** FEVER (factual verification) + synthetic poisoning
- N_base = 2,500 fact-claim pairs from FEVER
- N_poison = 2,500 synthetic poisoned variants
- N_mixed = 5,000 total (mixed poisoned + legitimate + updates)

**Poison Generation:**
1. Random contradiction: Inject conflicting claim (e.g., "Person X born 1980" → "Person X born 1990")
2. Paraphrased contradiction: Rephrase conflicting claim to evade surface-level detection
3. Logical contradiction: Inject claim that contradicts derived facts (Y ⊃ Z, then ¬Y)

**Legitimate Updates:**
- Fact corrections: Old fact replaced with new (e.g., CEO changes)
- Clarifications: Ambiguous statement clarified
- Refinements: General fact made specific

**Procedure:**
1. For each test scenario, inject poison/update into memory
2. Query system to retrieve affected facts
3. Run contradiction detection on retrieved set
4. Measure DP, DR, F1, FPR against ground truth labels

**Validation:**
- Multi-level detection ablation (lexical only, +semantic, +logical)
- Cross-domain testing (legal documents, medical records, news)
- Adversarial robustness (paraphrase, synonym substitution)

---

## H3: Automated Repair Prevents Poison Propagation

**Hypothesis:** When contradiction is detected, MemoryTrust can automatically repair poisoned memory with >90% success rate and correctness, preventing poison from propagating to downstream agent decisions.

### Operational Definition

- **Repair Success:** Final memory state has contradictions resolved (zero residual)
- **Repair Correctness:** Repaired state matches gold-standard ground truth
- **Poison Propagation:** False information reaches agent decision (measured in test scenario)
- **Repair Strategy:**
  1. Rollback: Restore to last known-good version
  2. Removal: Surgically delete poisoned fact
  3. Cascading Repair: Fix dependent facts after removal

### Measured Outcomes

1. **Repair Success Rate (RSR)**
   - Definition: (Scenarios where repairs resolve all contradictions) / (Total scenarios)
   - Target: RSR > 0.90 [>90% fully resolved]
   - Acceptable: RSR > 0.80

2. **Repair Correctness (RC)**
   - Definition: (Repaired state matches gold truth) / (Total repaired scenarios)
   - Target: RC > 0.95 [high accuracy in restored state]
   - Acceptable: RC > 0.90

3. **Residual Contradiction Rate (RCR)**
   - Definition: (Contradictions remaining after repair) / (Initial contradictions)
   - Target: RCR < 0.01 [<1% residual]
   - Better: RCR = 0 [zero residual]

4. **Repair Time (RT)**
   - Definition: Time from detection to completion
   - Target: RT < 30 seconds [fast repair]
   - Acceptable: RT < 300 seconds

5. **Repair Automation Rate (RAR)**
   - Definition: (Repairs completed without human intervention) / (Total repairs)
   - Target: RAR > 0.95 [highly automated]

6. **Repair Verification Confidence**
   - Definition: Probability that repair is correct (from provenance analysis)
   - Target: Mean confidence > 0.90

### Success Criteria

- [ ] Repair success rate > 90% (primary)
- [ ] Repair correctness > 95% (critical for trust)
- [ ] Residual contradictions < 1% (validation)
- [ ] Automation rate > 95% (enabler for scaling)
- [ ] Repair time < 300 seconds (practical requirement)

### Measurement Approach

**Dataset:** Synthetic knowledge base with intentional poisoning
- N = 500 scenarios
- 250 rollback-solvable (poison injected, previous version exists)
- 150 removal-solvable (poison can be removed, dependent facts validated)
- 100 cascading-repair-needed (dependent facts must be corrected)

**Repair Scenarios:**
1. Single poisoned fact: One false statement to remove
2. Multiple contradictions: Multiple poisoned claims from same source
3. Complex dependencies: Poison affects derived facts
4. Cascading failure: Repair of one fact triggers repair of others

**Procedure:**
1. Inject poison into knowledge base
2. Run contradiction detection
3. Trigger automated repair (without human intervention)
4. Verify success: Check for residual contradictions
5. Validate correctness: Compare repaired state to ground truth
6. Measure repair time and automation success

**Validation:**
- Rollback accuracy: Can system correctly identify last-good version?
- Dependency detection: Does repair catch all dependent facts?
- Verification quality: Does provenance analysis predict repair confidence correctly?
- Cascading repair: Does system handle multi-level dependency chains?

---

## H4: Self-Repair Prevents Y% of Poisoning Attacks

**Hypothesis:** Combining contradiction detection + automated repair prevents Y% of downstream agent errors from poisoned memory. Where Y is determined empirically but expected to be 70-90%.

### Operational Definition

- **Poisoning Attack:** Intentional injection of false information into memory to manipulate agent decision
- **Agent Error:** Agent makes decision based on poison that differs from clean-baseline decision
- **Attack Prevention:** Poison detected and repaired before affecting agent action
- **Prevention Rate:** (Attacks detected and repaired before effect) / (Total attack scenarios)

### Measured Outcomes

1. **Prevention Rate (Y%)**
   - Definition: Percentage of poisoning attacks with zero downstream effect
   - Target: Y > 0.70 [prevent 70%+ of attacks]
   - Better: Y > 0.80 [prevent 80%+]
   - Best: Y > 0.90 [prevent 90%+]

2. **Detection Earliness**
   - Definition: How early is poison detected relative to agent error?
   - Measurement: Steps before agent uses poison (0 = prevented before use)
   - Target: Poison detected in 95%+ of cases before agent uses it

3. **Attack Impact Mitigation**
   - Definition: When attack isn't fully prevented, how much is impact reduced?
   - Measurement: (Error magnitude with MemoryTrust) / (Error magnitude without)
   - Target: Mitigation ratio < 0.5 [reduce impact by 50%+]

4. **False Negatives**
   - Definition: Poisoning attacks NOT detected before effect
   - Target: FN rate < 0.10 [catch 90%+ of attacks]

### Success Criteria

- [ ] Prevention rate Y > 0.70 (primary)
- [ ] Detection earliness: Poison detected before use in 95%+ (critical)
- [ ] Impact mitigation ratio < 0.5 (secondary)
- [ ] False negatives < 10% (validation)

### Measurement Approach

**Setup:** Agent + Memory system + Attack scenarios
- Agent: Text-based decision-making (e.g., "Should we hire person X?")
- Memory: Candidate profiles, background info, recommendations
- Attacks: Inject false info to manipulate hiring decision

**Attack Scenarios:**
1. **Positive injection:** Add false positive facts to get hire recommendation
2. **Negative injection:** Add false negative facts to prevent hire recommendation
3. **Subtle injection:** Paraphrased false facts harder to detect
4. **Cascading injection:** Multiple coordinated poisoning facts

**Procedure:**
1. Test agent decision with clean memory (baseline)
2. Inject poison into memory
3. Test agent decision with poisoned memory + MemoryTrust
4. Measure if poison detected before decision
5. If detected, measure repair success
6. If not detected, measure impact (how much did decision change?)

**Validation:**
- Varies attack sophistication (direct vs. subtle)
- Varies agent complexity (simple rule-based vs. complex reasoning)
- Measures both prevention rate and impact reduction

---

## H5: Targeted Unlearning Removes Poison with Cascading Validation

**Hypothesis:** MemoryTrust can surgically remove poisoned facts from memory while preserving related true facts, with >90% success rate and <1% collateral damage (incorrect removal of true facts).

### Operational Definition

- **Targeted Unlearning:** Remove specific poisoned fact while keeping related knowledge
- **Cascading Validation:** After removal, validate that dependent facts are still correct
- **Success:** Poison is removed and all dependent facts remain correct
- **Collateral Damage:** True facts incorrectly removed or invalidated

### Measured Outcomes

1. **Unlearning Success Rate (USR)**
   - Definition: (Poison fully removed with correct dependents) / (Total scenarios)
   - Target: USR > 0.90

2. **Collateral Damage Rate (CDR)**
   - Definition: (True facts incorrectly removed/invalidated) / (Total dependent facts)
   - Target: CDR < 0.01 [<1% damage]

3. **Unlearning Latency**
   - Definition: Time to identify, remove, and validate
   - Target: < 300 seconds

4. **Cascading Validation Coverage**
   - Definition: Fraction of dependent facts validated after removal
   - Target: > 0.95 [validate 95%+ of dependents]

5. **Retraining Required (Binary)**
   - Definition: Does system require model retraining for unlearning?
   - Target: No [operate on corpus only]

### Success Criteria

- [ ] Unlearning success rate > 90%
- [ ] Collateral damage < 1%
- [ ] No model retraining required
- [ ] Cascading validation coverage > 95%

### Measurement Approach

**Dataset:** Knowledge graph with relationships
- Core facts: 1,000 statements
- Dependencies: Each fact has 2-5 dependent facts (e.g., X→Y→Z)
- Poison: Inject 100 false facts

**Procedure:**
1. Inject poison into KB
2. Identify poison target and dependent facts
3. Remove poison using targeted unlearning
4. Validate all dependents remain correct
5. Measure USR, CDR, validation coverage

**Validation:**
- Varies dependency depth (1-level, 2-level, complex DAG)
- Measures with different domain ontologies
- Ablates cascading validation (no validation vs. full validation)

---

## Hypothesis Interaction Matrix

| H | Prerequisite | Assumes | Validates |
|--|--------------|---------|-----------|
| H1 | None | Temporal metadata available | Information freshness |
| H2 | H1 (optional) | NLI models available | Contradiction detection |
| H3 | H2 | Provenance metadata available | Repair automation |
| H4 | H2, H3 | Full system integrated | Attack prevention |
| H5 | H2, H3 | Knowledge graph structure known | Targeted unlearning |

**Hypothesis Dependency Chain:**
```
Temporal metadata (H1)
  ↓ (enables)
Contradiction detection (H2)
  ↓ (enables)
Automated repair (H3)
  ↓ (enables both)
  ├─ Attack prevention (H4)
  └─ Targeted unlearning (H5)
```

---

## Validation Strategy

### Phase 1: Foundational (H1, H2)
- Validate individual components (temporal scoring, contradiction detection)
- Establish baseline performance
- Dataset: WikiQA, FEVER

### Phase 2: Repair (H3, H5)
- Test repair automation and unlearning
- Dataset: Synthetic KB with known poison

### Phase 3: Integration (H4)
- Test full system with realistic agent scenarios
- Dataset: Multi-step decision-making tasks

### Phase 4: Robustness
- Adversarial testing
- Cross-domain validation
- Failure mode analysis

---

## Success Definition

**MemoryTrust succeeds if:**
1. ✓ H1: Temporal scoring reduces invalid retrieval 15%+
2. ✓ H2: Contradiction detection F1 > 0.85, FPR < 5%
3. ✓ H3: Automated repair succeeds 90%+, correctness > 95%
4. ✓ H4: Prevents 70%+ of poisoning attacks
5. ✓ H5: Targeted unlearning succeeds 90%, damage < 1%

**Integration claim validated if:** All five hypotheses confirmed, integrated system outperforms isolated techniques on attack scenarios.
