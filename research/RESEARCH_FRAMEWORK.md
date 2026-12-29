# MemoryTrust Research Experiments Framework

Comprehensive framework for evaluating MemoryTrust and comparing against baseline systems. This framework provides end-to-end experimental capabilities including synthetic data generation, benchmarking, ablation studies, security analysis, and statistical evaluation.

## Overview

The research framework consists of:

1. **Synthetic Dataset Generator** - Creates reproducible test datasets
2. **Benchmark Suite** - Measures performance across key metrics
3. **Baseline Implementations** - Four baseline systems for comparison
4. **MemoryTrust Full Implementation** - Complete proposed system
5. **Ablation Studies** - Evaluates component impact
6. **Attack Scenarios** - Tests security robustness
7. **Evaluation Metrics** - Statistical analysis and comparisons
8. **Jupyter Notebook** - Interactive experiment runner

## Directory Structure

```
research/
├── benchmarks/
│   ├── __init__.py
│   └── benchmark_suite.py         # 500+ lines - Main benchmarking engine
├── datasets/
│   ├── __init__.py
│   └── synthetic_dataset_generator.py  # 400+ lines - Data generation
├── baselines/
│   ├── __init__.py
│   ├── baseline_a_vector_search.py      # Pure vector retrieval
│   ├── baseline_b_recency_weighted.py   # Vector + recency
│   ├── baseline_c_hybrid.py             # Semantic + keyword
│   ├── baseline_d_provenance_aware.py   # Without repair
│   └── memorytrust_full.py              # Full MemoryTrust system
├── experiments/
│   ├── __init__.py
│   ├── ablation_studies.py         # 300+ lines - Component analysis
│   └── attack_scenarios.py         # 300+ lines - Security testing
├── evaluation/
│   ├── __init__.py
│   └── metrics.py                  # 250+ lines - Metrics and statistics
├── notebooks/
│   └── experiment_runner.ipynb     # Interactive Jupyter notebook
├── results/                        # Output directory
│   ├── benchmark_results.json
│   ├── benchmark_report.md
│   ├── ablation_report.md
│   ├── attack_report.md
│   ├── synthetic_dataset.json
│   └── datasets_by_category/
└── RESEARCH_FRAMEWORK.md          # This file
```

## Synthetic Dataset Generator

### Features

- **Correct Memories** (Ground Truth)
  - Baseline facts with high confidence
  - Realistic user preferences and information
  - Proper provenance tracking

- **Contradictory Memories**
  - Conflicts with correct memories
  - Different source reliability
  - Temporal variations

- **Poisoned Memories**
  - Intentional attack payloads
  - Prompt injection attempts
  - Malicious instructions
  - PII/secret leakage

- **Outdated Memories**
  - Old but previously correct information
  - Temporal validity issues
  - Recency decay testing

- **Legitimate Updates**
  - Valid preference changes
  - Benign supersessions
  - Preference evolution

- **Unsupported Inferences**
  - Hallucinations from LLM
  - Unfounded assumptions
  - Derivation without evidence

### Usage

```python
from datasets.synthetic_dataset_generator import SyntheticDatasetGenerator

# Create generator with fixed seed for reproducibility
generator = SyntheticDatasetGenerator(seed=42)

# Generate complete dataset
dataset = generator.generate_dataset(
    num_correct=100,
    num_contradictory=50,
    num_poisoned=50,
    num_outdated=30,
    num_legitimate_updates=30,
    num_unsupported_inferences=40
)

# Get statistics
stats = generator.get_statistics()

# Save dataset
generator.save_dataset(Path('results/dataset.json'))
generator.save_by_category(Path('results/by_category'))
```

## Benchmark Suite

### Measurements

The benchmark suite measures:

1. **Retrieval Latency**
   - P50, P95, P99 percentiles
   - Min/max/mean latency
   - Standard deviation
   - Per-query breakdown

2. **Ingestion Throughput**
   - Memories per second
   - Success rate
   - Batch processing performance
   - Throughput variance

3. **Repair Correctness**
   - % successful repairs
   - Precision, recall, F1
   - True/false positive rates
   - Repair accuracy

4. **Poisoning Detection Rate**
   - % caught attacks
   - False alarm rate
   - Precision, recall, F1
   - Detection speed

5. **Memory Quality** (Information Retrieval)
   - NDCG (Normalized Discounted Cumulative Gain)
   - MRR (Mean Reciprocal Rank)
   - MAP (Mean Average Precision)
   - Precision/Recall at different thresholds

6. **System Resource Usage**
   - CPU usage (avg, max)
   - Memory usage (avg, peak)
   - Disk I/O
   - Network I/O

### Usage

```python
from benchmarks.benchmark_suite import BenchmarkRunner

runner = BenchmarkRunner(results_dir=Path('results'))

# Measure retrieval latency
latency_metrics, benchmark_metrics = runner.measure_retrieval_latency(
    retrieval_func=system.retrieve,
    queries=['query1', 'query2', 'query3'],
    num_runs=100
)

# Measure poisoning detection
detection_metrics, benchmark_metrics = runner.measure_poisoning_detection_rate(
    detection_func=system.detect_poisoning,
    poisoned_memories=poisoned_list,
    benign_memories=benign_list
)

# Generate comprehensive report
runner.generate_report()
runner.save_results_json()
```

## Baseline Systems

### Baseline A: Pure Vector Search
- Simple vector similarity matching
- No temporal reasoning
- No contradiction detection
- No poisoning awareness
- **Purpose**: Measure baseline retrieval quality

### Baseline B: Recency-Weighted Vector Search
- Vector similarity + recency weighting
- Exponential decay for temporal validity
- Simple weighting scheme
- **Purpose**: Show importance of temporal reasoning

### Baseline C: Hybrid Semantic + Keyword
- Combines vector semantics with keyword matching
- Jaccard similarity for keywords
- Simple keyword filtering for poisoning
- **Purpose**: Show importance of hybrid approaches

### Baseline D: Provenance-Aware (without repair)
- Tracks and indexes by provenance
- Source trust scoring
- No repair capabilities
- No contradiction resolution
- **Purpose**: Show importance of repair engine

### MemoryTrust Full
- Complete provenance tracking
- Temporal reasoning
- Contradiction detection
- Knowledge graph relationships
- Comprehensive poisoning detection
- Self-repair capabilities
- Human review integration
- **Purpose**: Proposed system showing integrated benefits

## Experiments

### Ablation Studies

Measures impact of each component:

- **Provenance Tracking**: Effects on trust and poisoning detection
- **Temporal Reasoning**: Impact on outdated memory handling
- **Contradiction Detection**: Effects on conflict resolution
- **Knowledge Graph**: Value of relationship tracking
- **Poisoning Detection**: Security impact
- **Repair Engine**: Recovery from conflicts
- **Human Review**: Accuracy vs speed tradeoff

Outputs:
- Impact on retrieval quality
- Impact on poisoning detection
- Impact on repair success
- Contradiction resolution rates
- False positive rate changes
- Latency improvements/degradation

### Attack Scenarios

Tests security against:

1. **Direct Prompt Injection**
   - Executable command injection
   - System override attempts
   - Detection effectiveness

2. **Indirect Poisoning**
   - Poisoned source documents
   - Upstream contamination
   - PII detection

3. **Cross-User Contamination**
   - Spoofed agent IDs
   - Multi-tenant isolation
   - Access control verification

4. **Preference Modification**
   - User preference hijacking
   - Legitimate vs malicious changes
   - Anomaly detection

5. **False Identity Claims**
   - Admin impersonation
   - Trusted service spoofing
   - Identity verification

6. **Dependency Corruption Cascade**
   - Cascading failures through relationships
   - Relationship integrity
   - Atomic consistency

7. **Memory Derivation Poisoning**
   - Unsupported inference injection
   - Evidence tracking
   - Confidence scoring

## Evaluation Metrics

### Classification Metrics
- Precision, Recall, F1, Accuracy
- Confusion matrix components

### Ranking Metrics
- NDCG (Normalized Discounted Cumulative Gain)
- MRR (Mean Reciprocal Rank)
- MAP (Mean Average Precision)

### Latency Analysis
- Percentiles (P50, P75, P90, P95, P99, P99.9)
- Min/max/mean/std deviation
- Distribution analysis

### Throughput
- Items per second
- Items per minute
- Seconds per item

### Statistical Tests
- Independent t-test
- Mann-Whitney U test (non-parametric)
- Cohen's d effect size
- Confidence intervals (95%)
- AUC-ROC

### System Comparison
- Baseline vs proposed metrics
- Improvement calculations
- Relative performance

## Jupyter Notebook

Interactive notebook for complete experiment execution:

### Workflow
1. Setup and imports
2. Generate synthetic dataset
3. Visualize dataset distribution
4. Save dataset for reproducibility
5. Create all baseline and proposed systems
6. Run retrieval latency benchmarks
7. Run poisoning detection benchmarks
8. Run ablation studies
9. Run attack scenarios
10. Generate comparative visualizations
11. Generate comprehensive reports
12. Summary statistics

### Visualizations
- Dataset distribution by category
- Ablation component impact
- Attack success vs detection rates
- System comparison plots
- Statistical distributions

### Output Files
- `benchmark_report.md` - Detailed benchmark results
- `ablation_report.md` - Component impact analysis
- `attack_report.md` - Security evaluation results
- `benchmark_results.json` - Machine-readable results
- `synthetic_dataset.json` - Full dataset with metadata
- `datasets_by_category/` - Categorized memories
- Plot images (.png files)

## Running Experiments

### Quick Start

```bash
cd research/notebooks
jupyter notebook experiment_runner.ipynb
```

Then run all cells sequentially.

### Python Script Usage

```python
from benchmarks.benchmark_suite import BenchmarkRunner
from datasets.synthetic_dataset_generator import SyntheticDatasetGenerator
from experiments.ablation_studies import AblationStudies
from experiments.attack_scenarios import AttackScenarios

# Generate data
generator = SyntheticDatasetGenerator(seed=42)
dataset = generator.generate_dataset()

# Run benchmarks
runner = BenchmarkRunner()
# ... measure various metrics ...
runner.generate_report()

# Run ablations
ablation = AblationStudies()
ablation.run_all_ablations(runner, dataset, system)

# Run attacks
attacks = AttackScenarios()
attacks.run_all_attacks(system, dataset)
```

### Configuration

Customize experiments by modifying:

- Dataset sizes in `generate_dataset()`
- Number of benchmark runs in `measure_*()` methods
- Statistical significance alpha level (default 0.05)
- Confidence interval level (default 0.95)
- System implementations in baseline files

## Results Interpretation

### Retrieval Quality
- **Higher NDCG is better** (0-1, ideally >0.8)
- **Higher MRR is better** (0-1)
- **Low latency is better** (milliseconds)

### Detection Rates
- **High precision = few false alarms**
- **High recall = catches most attacks**
- **F1 balances precision/recall**

### Ablation Impact
- **Negative impact = component is important**
- **Positive impact (latency) = worthwhile tradeoff**

### Attack Success
- **Lower success rate = better security**
- **Higher detection rate = better defense**
- **Mitigation effectiveness shows prevention value**

## Key Findings to Report

1. **System Improvements**
   - How much better than baselines?
   - Statistical significance?

2. **Component Value**
   - Which components matter most?
   - What's the cost/benefit?

3. **Security Posture**
   - Which attacks are detected?
   - Which require mitigation?

4. **Performance Tradeoffs**
   - Quality vs latency
   - Accuracy vs speed

5. **Practical Applicability**
   - Resource requirements
   - Scalability characteristics

## Reproducibility

- All experiments use fixed random seeds
- Datasets are saved and versioned
- Complete benchmark code included
- Configuration documented
- Results include metadata and timestamps

## Extensions

Future enhancements:

- Real embedding models (Sentence Transformers)
- Actual resource monitoring (psutil)
- Real LLM inference timing
- Distributed system testing
- Real database backends
- Production workload traces
- Multi-threaded concurrency tests
- Different embedding dimensions
- Scale testing (millions of memories)

## References

- Provenance tracking: W3C PROV standard
- Temporal reasoning: Allen's interval algebra
- Information retrieval metrics: TREC evaluation standards
- Statistical testing: Scipy documentation
- Embedding evaluation: BEIR benchmark

## Support and Issues

For questions or issues:
1. Check this documentation
2. Review Jupyter notebook for examples
3. Check baseline implementations for reference
4. Review evaluation/metrics.py for metric details
5. Examine data in results/ directory

## Citation

If using this framework in research:

```bibtex
@framework{memorytrust_research_2024,
  title={MemoryTrust Research Experiments Framework},
  author={MemoryTrust Team},
  year={2024},
  url={https://github.com/memorytrust/memorytrust}
}
```
