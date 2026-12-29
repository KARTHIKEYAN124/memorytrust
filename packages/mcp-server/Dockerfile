# Multi-stage build for MemoryTrust MCP Server

# Stage 1: Builder
FROM python:3.11-slim as builder

WORKDIR /app

# Install build dependencies
RUN apt-get update && apt-get install -y --no-install-recommends \
    build-essential \
    && rm -rf /var/lib/apt/lists/*

# Copy project files
COPY pyproject.toml poetry.lock* ./
COPY src ./src
COPY README.md ./

# Install Poetry
RUN pip install --no-cache-dir poetry

# Install dependencies
RUN poetry config virtualenvs.in-project true && \
    poetry install --no-dev --no-root

# Install the package
RUN poetry install --no-dev

# Stage 2: Runtime
FROM python:3.11-slim

WORKDIR /app

# Install runtime dependencies
RUN apt-get update && apt-get install -y --no-install-recommends \
    ca-certificates \
    && rm -rf /var/lib/apt/lists/*

# Copy from builder
COPY --from=builder /app/.venv /app/.venv
COPY --from=builder /app/src /app/src
COPY --from=builder /app/README.md /app/README.md

# Set environment variables
ENV PATH=/app/.venv/bin:$PATH \
    PYTHONUNBUFFERED=1 \
    PYTHONDONTWRITEBYTECODE=1

# Health check
HEALTHCHECK --interval=30s --timeout=10s --start-period=5s --retries=3 \
    CMD python -c "import sys; sys.exit(0)" || exit 1

# Default environment variables (override with docker run -e)
ENV MEMORYTRUST_API_BASE_URL="http://localhost:8080" \
    MEMORYTRUST_AGENT_ID="agent-001"

# Entrypoint
ENTRYPOINT ["python", "/app/src/server.py"]

# Labels for metadata
LABEL maintainer="MemoryTrust Team <team@memorytrust.dev>" \
      description="Model Context Protocol server for MemoryTrust" \
      version="0.1.0" \
      org.opencontainers.image.source="https://github.com/memorytrust/mcp-server"
