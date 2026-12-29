# Contributing to MemoryTrust

Thank you for considering contributing to MemoryTrust! This document provides guidelines and instructions for contributing.

## Table of Contents

1. [Code of Conduct](#code-of-conduct)
2. [Getting Started](#getting-started)
3. [Development Workflow](#development-workflow)
4. [Code Style](#code-style)
5. [Testing](#testing)
6. [Commit Conventions](#commit-conventions)
7. [Pull Request Process](#pull-request-process)
8. [Sign-Off Requirements](#sign-off-requirements)

## Code of Conduct

We are committed to providing a welcoming and inclusive environment for all contributors. 

**Expected Behavior**:
- Use welcoming and inclusive language
- Be respectful of differing opinions and experiences
- Accept constructive criticism gracefully
- Focus on what is best for the community

**Unacceptable Behavior**:
- Harassment, discrimination, or hostile language
- Sharing others' private information without consent
- Trolling or inflammatory comments
- Any other conduct considered inappropriate

**Reporting**: Contact maintainers@memorytrust.dev with any concerns.

## Getting Started

### Prerequisites

- Docker & Docker Compose
- Git
- Node.js 18+
- Java 21+
- Python 3.11+

### Setup Development Environment

```bash
# 1. Fork repository
# Visit https://github.com/yourgithub/memorytrust and click Fork

# 2. Clone your fork
git clone https://github.com/YOUR_USERNAME/memorytrust.git
cd memorytrust

# 3. Add upstream remote
git remote add upstream https://github.com/yourgithub/memorytrust.git

# 4. Create feature branch
git checkout -b feat/your-feature-name

# 5. Install dependencies
cp .env.example .env
docker compose up -d

# 6. Verify setup
docker compose ps  # Should see all services running
```

### Verify Installation

```bash
# Run health checks
curl http://localhost:8080/health
curl http://localhost:3000
curl http://localhost:8081/health

# Run tests to ensure everything works
docker compose exec memory-core ./gradlew test
```

## Development Workflow

### Create Feature Branch

```bash
# Always start from updated main
git fetch upstream
git checkout main
git reset --hard upstream/main

# Create feature branch with descriptive name
git checkout -b feat/add-conflict-resolution
# or
git checkout -b fix/memory-search-bug
# or
git checkout -b docs/update-api-reference
```

### Make Changes

```bash
# Edit files in your favorite editor
# Keep changes focused and atomic

# Regularly commit as you work
git add <files>
git commit -m "feat: add conflict detection logic"

# Keep commits small and focused (one concern per commit)
# Don't commit unrelated changes together
```

### Keep Branch Updated

```bash
# Fetch latest changes from upstream
git fetch upstream

# Rebase on latest main (preferred over merge for cleaner history)
git rebase upstream/main

# If conflicts occur:
# 1. Resolve conflicts in files
# 2. Stage resolved files: git add .
# 3. Continue: git rebase --continue
# 4. Never: git rebase --abort (unless you want to discard)
```

## Code Style

### Java (Backend)

```java
// Follow Google Java Style Guide
// Key rules:

// 1. Naming
class MemoryService { }              // PascalCase for classes
private String agentId;              // camelCase for fields
public void createMemory() { }        // camelCase for methods

// 2. Formatting
// - 4-space indentation
// - Max 100 character line length
// - One statement per line

// 3. Documentation
/**
 * Creates a new memory in the specified workspace.
 *
 * @param content the memory content (required)
 * @param category the memory category
 * @return the created memory object
 * @throws IllegalArgumentException if content is empty
 * @throws UnauthorizedException if user lacks permission
 */
public Memory createMemory(String content, MemoryCategory category) {
    // Implementation
}

// 4. Error Handling
try {
    // Operation
} catch (SpecificException e) {
    log.error("Specific error occurred", e);
    throw new ApplicationException("User-friendly message", e);
}

// 5. Use modern Java features
List<String> names = memories.stream()
    .map(Memory::getContent)
    .filter(c -> c.length() > 0)
    .collect(Collectors.toList());
```

**Check Style**:
```bash
docker compose exec memory-core ./gradlew spotlessCheck
docker compose exec memory-core ./gradlew spotlessApply  # Auto-format
```

### Python (AI Engine)

```python
# Follow PEP 8
# Key rules:

# 1. Naming
class MemoryProcessor:        # PascalCase for classes
    def process_memory(...):  # snake_case for methods
        agent_id = "..."      # snake_case for variables

# 2. Formatting
# - 4-space indentation
# - Max 88 character line length (Black formatter)
# - Type hints where possible

# 3. Documentation
def generate_embedding(text: str) -> np.ndarray:
    """
    Generate embedding vector for text using Sentence Transformers.
    
    Args:
        text: Input text to embed (1-50000 characters)
    
    Returns:
        384-dimensional embedding vector
    
    Raises:
        ValueError: If text is empty or too long
        RuntimeError: If embedding model unavailable
    """
    pass

# 4. Error Handling
try:
    embedding = model.encode(text)
except Exception as e:
    logger.error(f"Embedding generation failed: {e}")
    raise EmbeddingError("Failed to generate embedding") from e

# 5. Use type hints
from typing import List, Optional, Dict

def search_memories(
    query: str,
    limit: int = 10,
    filters: Optional[Dict[str, str]] = None
) -> List[Memory]:
    pass
```

**Check Style**:
```bash
docker compose exec ai-engine black --check .
docker compose exec ai-engine black .  # Auto-format
docker compose exec ai-engine flake8 .
```

### TypeScript/React (Frontend)

```typescript
// Follow Airbnb TypeScript Style Guide
// Key rules:

// 1. Naming
interface MemoryProps { }              // PascalCase for interfaces
const MemoryCard: React.FC = () => {}  // PascalCase for components
const [count, setCount] = useState(0); // camelCase for variables

// 2. Formatting
// - 2-space indentation
// - Max 100 character line length
// - Semicolons required

// 3. Type Safety
interface Memory {
  id: string;
  content: string;
  status: 'ACTIVE' | 'ARCHIVED' | 'DELETED';
  trust_score: number;
}

// 4. Comments and Documentation
/**
 * Displays a single memory item with actions
 * 
 * @param memory - The memory to display
 * @param onDelete - Callback when user deletes memory
 */
const MemoryItem: React.FC<MemoryItemProps> = ({ memory, onDelete }) => {
  return <div>{memory.content}</div>;
};

// 5. Error Handling
try {
  const data = await fetchMemories();
  setMemories(data);
} catch (error) {
  if (error instanceof NetworkError) {
    setError('Connection failed. Please try again.');
  } else {
    setError('An unexpected error occurred.');
  }
}
```

**Check Style**:
```bash
cd apps/web
npm run lint
npm run lint:fix  # Auto-format
```

## Testing

### Write Tests

All code contributions **must include tests**.

**Test Coverage Requirements**:
- Service layer: 90%
- Controller layer: 80%
- Utility functions: 95%
- Overall: 80% minimum

```java
// Example: Comprehensive test with edge cases
@Test
void testCreateMemoryWithValidInput_ReturnsMemory() {
    // Arrange
    MemoryRequest request = createValidRequest();
    
    // Act
    MemoryDTO result = service.createMemory(request);
    
    // Assert
    assertThat(result).isNotNull();
    assertThat(result.getId()).isNotEmpty();
    assertThat(result.getStatus()).isEqualTo("ACTIVE");
}

@Test
void testCreateMemoryWithNullContent_ThrowsException() {
    // Arrange
    MemoryRequest request = new MemoryRequest();
    request.setContent(null);
    
    // Act & Assert
    assertThrows(IllegalArgumentException.class,
        () -> service.createMemory(request));
}

@Test
void testCreateMemoryWithExceedingLengthContent_ThrowsException() {
    // Arrange
    MemoryRequest request = new MemoryRequest();
    request.setContent("x".repeat(50001));  // Exceeds max
    
    // Act & Assert
    assertThrows(ValidationException.class,
        () -> service.createMemory(request));
}
```

### Run Tests

```bash
# Java tests
docker compose exec memory-core ./gradlew test

# Python tests
docker compose exec ai-engine pytest

# Frontend tests
cd apps/web && npm test

# All tests
docker compose exec memory-core ./gradlew test
docker compose exec ai-engine pytest
cd apps/web && npm test

# Generate coverage report
docker compose exec memory-core ./gradlew jacocoTestReport
```

## Commit Conventions

We use **Conventional Commits** format for clean commit history and automated changelog generation.

### Format

```
<type>(<scope>): <subject>

<body>

<footer>
```

### Types

- **feat**: New feature
- **fix**: Bug fix
- **docs**: Documentation only
- **style**: Code style change (formatting, missing semicolons)
- **refactor**: Code refactoring without feature/bug change
- **perf**: Performance improvement
- **test**: Adding or updating tests
- **chore**: Build, dependencies, tools
- **ci**: CI/CD configuration

### Scope

Scope is optional but recommended. Examples:
- `feat(api)`: Changes to API layer
- `fix(database)`: Database-related fix
- `docs(deployment)`: Deployment documentation
- `test(search)`: Search feature tests

### Subject

- Imperative mood: "add" not "added" or "adds"
- Lowercase (except proper nouns)
- No period at end
- Max 50 characters

### Body

- Optional but recommended for complex changes
- Explain **what** and **why**, not how
- Wrap at 72 characters
- Separated from subject by blank line

### Examples

```
feat(search): add hybrid retrieval strategy

Implement combination of semantic and keyword search
to improve memory retrieval accuracy. Uses vector
similarity for semantic understanding and BM25 for
exact matches, then fuses results using weighted ranking.

Closes #123
```

```
fix(database): prevent cross-tenant memory leakage

Add workspace_id verification at application layer
in addition to PostgreSQL RLS policies as defense
in depth measure.

Fixes #456
```

```
docs: update API documentation for memory endpoints
```

### Commit Commands

```bash
# Single line commit
git commit -m "feat(api): add memory search endpoint"

# Multi-line commit (opens editor)
git commit  # Then write in editor

# Amend previous commit (use with caution!)
git commit --amend --no-edit

# Never rewrite already-pushed commits
git push --force  # Avoid this!
```

## Pull Request Process

### Before Creating PR

1. **Keep changes focused**: One feature per PR
2. **Update from main**: `git rebase upstream/main`
3. **Write tests**: All changes must have tests
4. **Run tests locally**:
   ```bash
   docker compose exec memory-core ./gradlew test
   docker compose exec ai-engine pytest
   cd apps/web && npm test
   ```
5. **Check formatting**:
   ```bash
   docker compose exec memory-core ./gradlew spotlessCheck
   docker compose exec ai-engine black --check .
   cd apps/web && npm run lint
   ```

### Creating PR

```bash
# Push your branch
git push origin feat/your-feature-name

# Open pull request on GitHub
# Fill out PR template completely
```

### PR Template

```markdown
## Description
Clear description of changes and motivation.

## Related Issue
Closes #123

## Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] Breaking change
- [ ] Documentation update

## Testing
- [ ] Unit tests added/updated
- [ ] Integration tests added/updated
- [ ] Manual testing performed

## Checklist
- [ ] Code follows style guidelines
- [ ] Comments added for complex logic
- [ ] Documentation updated
- [ ] Tests pass locally
- [ ] No new warnings generated
- [ ] Commits follow conventional format
```

### During Review

- **Respond to feedback promptly**: Reviewers may ask questions
- **Don't take criticism personally**: It's about code quality
- **Keep commits clean**: Use `git rebase` to clean up if requested
- **Don't force push after review starts**: Unless requested
- **Update PR title/description** if scope changes

### After Approval

- **Squash commits** if requested (keep one logical commit per feature)
- **Ensure tests pass** in CI/CD
- **Maintainers will merge**: Don't merge your own PR

## Sign-Off Requirements

### Developer Certificate of Origin (DCO)

All contributions must include a sign-off. Add to commit message:

```
Co-Authored-By: Claude Haiku 4.5 <noreply@anthropic.com>
```

This indicates you have the right to contribute the code and agree to the license.

### Configure Git

```bash
# Auto-sign all commits
git config user.name "Your Name"
git config user.email "your.email@example.com"

# Global config (all repositories)
git config --global user.name "Your Name"
git config --global user.email "your.email@example.com"
```

### License

By contributing, you agree that your contributions will be licensed under the same license as the project (MIT License).

## Contributor License Agreement (CLA)

If the project requires a CLA, you'll be prompted to sign when creating your first PR.

## Getting Help

- **Questions about setup**: See [docs/deployment/local-setup.md](docs/deployment/local-setup.md)
- **Architecture questions**: See [docs/architecture/](docs/architecture/)
- **API questions**: See [docs/api/endpoints.md](docs/api/endpoints.md)
- **Security questions**: See [SECURITY.md](SECURITY.md)
- **Community chat**: GitHub Discussions

## Review Process

### Automated Checks

- ✅ Tests must pass
- ✅ Code coverage must not decrease
- ✅ Security scanning must pass
- ✅ Linting must pass
- ✅ Commits must follow format

### Manual Review

1. **Code quality**: Is code clean and maintainable?
2. **Testing**: Are tests comprehensive?
3. **Documentation**: Is code documented?
4. **Performance**: Does it introduce regressions?
5. **Security**: Are there security concerns?

### Review Checklist for Reviewers

- [ ] PR follows contribution guidelines
- [ ] Code follows style conventions
- [ ] Tests are comprehensive
- [ ] Documentation is complete
- [ ] No security issues
- [ ] No performance regressions
- [ ] Commits follow format
- [ ] Sign-off included

## Common Issues

### "My PR is marked as stale"

PRs inactive for 30 days may be closed. Keep PRs active:
- Respond to review comments
- Rebase on latest main if needed
- Ask for help if stuck

### "My commit is too large"

Commits should be focused. Split into multiple commits:
```bash
# Interactive rebase to split commits
git rebase -i HEAD~3
# Mark commits as 'edit' and split with git reset
```

### "I need to update my commit message"

```bash
# Amend unpushed commit
git commit --amend
git commit --amend -m "new message"

# Edit multiple commits (use interactive rebase)
git rebase -i HEAD~3
```

## Resources

- [Conventional Commits](https://www.conventionalcommits.org/)
- [Git Best Practices](https://www.atlassian.com/git)
- [Code Review Best Practices](https://google.github.io/eng-practices/review/)
- [Testing Best Practices](https://docs.pytest.org/en/stable/goodpractices.html)

## Recognition

Contributors are recognized in:
- CONTRIBUTORS.md
- GitHub Contributor Graph
- Release notes (for significant contributions)

## Questions?

Don't hesitate to ask! Open an issue or contact maintainers.

**Thank you for contributing to MemoryTrust!** 🎉
