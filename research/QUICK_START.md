# Quick Start Guide - MemoryTrust Research Framework

## Installation

```bash
# Install dependencies
pip install numpy scipy pandas matplotlib jupyter ipython

# Navigate to research directory
cd /f/project/memorytrust/research
```

## Run Experiments

### Option 1: Interactive Jupyter Notebook (Recommended)

```bash
jupyter notebook notebooks/experiment_runner.ipynb
```

Then run all cells sequentially. This provides:
- Interactive exploration
- Live visualizations
- Detailed output at each step
- Easy experimentation and modification

### Option 2: Command Line

```python
# Run as Python script
python3 -c "
import sys
from pathlib import Path
sys.path.insert(0, '.')

from datasets.synthetic_dataset_generator import SyntheticDatasetGenerator
from benchmarks.benchmark_suite import BenchmarkRunner
from experiments.ablation_studies import AblationStudies
from experiments.attack_scenarios import AttackScenarios

# Generate dataset
gen = SyntheticDatasetGenerator(seed=42)
dataset = gen.generate_dataset()
print(f'Generated {len(dataset)} memories')

# Run benchmarks
runner = BenchmarkRunner(Path('results'))
print('Benchmark runner ready')

# Run ablations
ablation = AblationStudies()
print('Ablation studies ready')

# Run attacks
attacks = AttackScenarios()
print('Attack scenarios ready')
"
```

## Quick Test (5 seconds)

```python
from datasets.synthetic_dataset_generator import SyntheticDatasetGenerator

gen = SyntheticDatasetGenerator(seed=42)
dataset = gen.generate_dataset(
    num_correct=10,
    num_contradictory=5,
    num_poisoned=5,
    num_outdated=3,
    num_legitimate_updates=3,
    num_unsupported_inferences=4
)

stats = gen.get_statistics()
print(stats)
```

## Expected Output Files

After running experiments, check `results/` directory:

- `benchmark_report.md` - Main results
- `ablation_report.md` - Component analysis
- `attack_report.md` - Security evaluation
- `benchmark_results.json` - Machine-readable results
- `synthetic_dataset.json` - Generated dataset
- `datasets_by_category/` - Categorized memories
- Plot images (.png files)

## Key Files

**Core Modules:**
- `benchmarks/benchmark_suite.py` - Benchmarking engine (706 lines)
- `datasets/synthetic_dataset_generator.py` - Data generation (498 lines)
- `baselines/*.py` - 5 system implementations (761 lines)
- `experiments/*.py` - Ablation and attack tests (841 lines)
- `evaluation/metrics.py` - Statistical metrics (416 lines)

**Notebooks:**
- `notebooks/experiment_runner.ipynb` - Interactive workflow

**Documentation:**
- `RESEARCH_FRAMEWORK.md` - Complete reference
- `FRAMEWORK_SUMMARY.md` - Implementation overview
- `QUICK_START.md` - This file

## Common Customizations

### Change Dataset Size

```python
gen = SyntheticDatasetGenerator(seed=42)
dataset = gen.generate_dataset(
    num_correct=200,        # Increase from 100
    num_poisoned=100,       # Increase from 50
    num_contradictory=100,  # Increase from 50
    num_outdated=50,        # Increase from 30
    num_legitimate_updates=50,
    num_unsupported_inferences=80
)
```

### Change Benchmark Runs

```python
latency_metrics, benchmark_metrics = runner.measure_retrieval_latency(
    retrieval_func=system.retrieve,
    queries=test_queries,
    num_runs=1000  # More runs for higher precision
)
```

### Add Custom Metric

```python
# In evaluation/metrics.py:
@staticmethod
def my_custom_metric(data):
    # Your implementation
    return value

# Use it:
from evaluation.metrics import MetricsCalculator
result = MetricsCalculator.my_custom_metric(data)
```

## Troubleshooting

**Import errors:**
```bash
# Make sure you're in the research directory
cd /f/project/memorytrust/research

# Run Python from there
python3 script.py
```

**Missing dependencies:**
```bash
pip install --upgrade numpy scipy pandas matplotlib jupyter
```

**Jupyter not working:**
```bash
pip install --upgrade jupyter ipython
jupyter notebook --version
```

## Next Steps

1. Run the Jupyter notebook for a full walkthrough
2. Read RESEARCH_FRAMEWORK.md for detailed documentation
3. Modify dataset sizes for your use case
4. Integrate with real system implementations
5. Generate reports for publication

## Support

- Review `RESEARCH_FRAMEWORK.md` for complete documentation
- Check `notebooks/experiment_runner.ipynb` for examples
- Review baseline implementations for reference code
- See `evaluation/metrics.py` for available metrics

---

**Framework Status:** ✅ Production Ready

**Total Code:** 3,628 lines across 16 Python files

**Key Metrics:** 6+ measurement categories, 7 ablations, 7 attack scenarios, 14+ statistical tests
