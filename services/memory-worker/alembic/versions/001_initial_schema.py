"""Initial schema creation for memory worker.

Revision ID: 001
Revises:
Create Date: 2024-01-01 00:00:00.000000
"""

from alembic import op
import sqlalchemy as sa
from sqlalchemy.dialects import postgresql

revision = "001"
down_revision = None
branch_labels = None
depends_on = None


def upgrade() -> None:
    """Create initial schema."""
    # Create worker_jobs table
    op.create_table(
        "worker_jobs",
        sa.Column("id", sa.Integer(), nullable=False),
        sa.Column("job_id", sa.String(100), nullable=False, unique=True),
        sa.Column("event_id", sa.String(100), nullable=False),
        sa.Column("event_type", sa.String(100), nullable=False),
        sa.Column("workspace_id", sa.Integer(), nullable=False),
        sa.Column("status", sa.String(50), nullable=False),
        sa.Column("retry_count", sa.Integer(), default=0),
        sa.Column("max_retries", sa.Integer(), default=3),
        sa.Column("last_error", sa.Text(), nullable=True),
        sa.Column("payload", postgresql.JSON(), nullable=False),
        sa.Column("outbox_id", sa.String(100), nullable=True),
        sa.Column("idempotency_key", sa.String(100), nullable=False, unique=True),
        sa.Column("created_at", sa.DateTime(), server_default=sa.func.now()),
        sa.Column("updated_at", sa.DateTime(), server_default=sa.func.now()),
        sa.Column("completed_at", sa.DateTime(), nullable=True),
        sa.PrimaryKeyConstraint("id"),
    )

    op.create_index("ix_worker_jobs_job_id", "worker_jobs", ["job_id"])
    op.create_index("ix_worker_jobs_event_id", "worker_jobs", ["event_id"])
    op.create_index("ix_worker_jobs_workspace_id", "worker_jobs", ["workspace_id"])
    op.create_index("ix_worker_jobs_status", "worker_jobs", ["status"])
    op.create_index("ix_worker_jobs_idempotency_key", "worker_jobs", ["idempotency_key"])

    # Create worker_outbox table
    op.create_table(
        "worker_outbox",
        sa.Column("id", sa.Integer(), nullable=False),
        sa.Column("outbox_id", sa.String(100), nullable=False, unique=True),
        sa.Column("aggregate_id", sa.String(100), nullable=False),
        sa.Column("aggregate_type", sa.String(100), nullable=False),
        sa.Column("event_type", sa.String(100), nullable=False),
        sa.Column("payload", postgresql.JSON(), nullable=False),
        sa.Column("published", sa.Boolean(), default=False),
        sa.Column("created_at", sa.DateTime(), server_default=sa.func.now()),
        sa.Column("published_at", sa.DateTime(), nullable=True),
        sa.PrimaryKeyConstraint("id"),
    )

    op.create_index("ix_worker_outbox_outbox_id", "worker_outbox", ["outbox_id"])
    op.create_index("ix_worker_outbox_aggregate_id", "worker_outbox", ["aggregate_id"])
    op.create_index("ix_worker_outbox_published", "worker_outbox", ["published"])

    # Create worker_idempotency table
    op.create_table(
        "worker_idempotency",
        sa.Column("id", sa.Integer(), nullable=False),
        sa.Column("operation_id", sa.String(100), nullable=False, unique=True),
        sa.Column("workspace_id", sa.Integer(), nullable=False),
        sa.Column("operation_type", sa.String(100), nullable=False),
        sa.Column("result", postgresql.JSON(), nullable=False),
        sa.Column("created_at", sa.DateTime(), server_default=sa.func.now()),
        sa.PrimaryKeyConstraint("id"),
    )

    op.create_index("ix_worker_idempotency_operation_id", "worker_idempotency", ["operation_id"])
    op.create_index("ix_worker_idempotency_workspace_id", "worker_idempotency", ["workspace_id"])


def downgrade() -> None:
    """Drop schema."""
    op.drop_table("worker_idempotency")
    op.drop_table("worker_outbox")
    op.drop_table("worker_jobs")
