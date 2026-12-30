"""FastAPI endpoints for MemoryTrust AI Engine."""

import logging
import time
import uuid
from datetime import datetime
from typing import Annotated, Optional

from fastapi import APIRouter, Depends, HTTPException, status, Header
from sqlalchemy.orm import Session

from src.database import get_db, health_check as database_health_check
from src.kafka_consumer import get_kafka_consumer
from src.logger import get_correlation_id, set_correlation_id
from src.models import Memory, Contradiction, Repair, Provenance, TrustScore, MemoryStatus, SourceCredibility
from src.schemas import (
    AnalyzeRequest,
    AnalyzeResponse,
    DetectContradictionsRequest,
    DetectContradictionsResponse,
    ErrorResponse,
    ExtractRequest,
    ExtractResponse,
    HealthCheckResponse,
    MemoryCreate,
    MemoryResponse,
    RepairRequest,
    RepairResponse,
    ContradictionResponse,
    TrustScoreResponse,
)
from src.services import (
    ContradictionDetector,
    EmbeddingService,
    MemoryRepairEngine,
    ProvenanceAnalyzer,
    TrustCalculator,
)

logger = logging.getLogger(__name__)

router = APIRouter(prefix="/api/v1")

# Services (would be injected via dependency container in production)
embedding_service = None
contradiction_detector = None
memory_repair_engine = None
provenance_analyzer = None
trust_calculator = None


def init_services() -> None:
    """Initialize all services once."""
    global embedding_service, contradiction_detector, memory_repair_engine, provenance_analyzer, trust_calculator

    if embedding_service is None:
        embedding_service = EmbeddingService()
    contradiction_detector = ContradictionDetector(embedding_service)
    memory_repair_engine = MemoryRepairEngine(embedding_service)
    provenance_analyzer = ProvenanceAnalyzer()
    trust_calculator = TrustCalculator()


def set_correlation_id_from_header(x_correlation_id: Optional[str] = Header(None)) -> str:
    """Extract correlation ID from request header or generate new one."""
    if x_correlation_id:
        set_correlation_id(x_correlation_id)
    return get_correlation_id()


@router.get("/health", response_model=HealthCheckResponse)
async def health_check(
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = ""
) -> HealthCheckResponse:
    """Health check endpoint."""
    logger.info("Health check request", extra={"correlation_id": correlation_id})

    return HealthCheckResponse(
        status="healthy",
        timestamp=datetime.utcnow(),
        service="MemoryTrust AI Engine",
        version="0.1.0",
        dependencies={
            "embedding_service": "ready" if embedding_service else "unavailable",
            "database": "ready" if database_health_check() else "unavailable",
            "kafka": "ready" if get_kafka_consumer() and get_kafka_consumer().enabled else "unavailable",
        },
    )


@router.post("/extract", response_model=ExtractResponse)
async def extract_memories(
    request: ExtractRequest,
    db: Session = Depends(get_db),
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = "",
) -> ExtractResponse:
    """
    Extract and store memories from raw content.

    This endpoint processes raw content and extracts structured memories,
    computing embeddings and initial trust scores.
    """
    start_time = time.time()
    logger.info(f"Extracting memories from content (agent: {request.agent_id})", extra={"correlation_id": correlation_id})

    try:
        # Create memory record
        memory_id = str(uuid.uuid4())
        embedding = embedding_service.embed(request.content)

        memory = Memory(
            id=memory_id,
            agent_id=request.agent_id,
            content=request.content,
            source=request.source,
            status=MemoryStatus.CANDIDATE,
            source_credibility=SourceCredibility.NEUTRAL,
            metadata=request.metadata,
            embedding=embedding,
        )

        db.add(memory)

        # Create provenance record
        provenance = Provenance(
            id=str(uuid.uuid4()),
            memory_id=memory_id,
            source_agent_id=request.agent_id,
            source_type="direct_input",
            confidence=0.8,
            metadata={"source": request.source},
        )

        db.add(provenance)

        # Compute initial trust score
        trust_score = TrustScore(
            id=str(uuid.uuid4()),
            memory_id=memory_id,
            agent_id=request.agent_id,
            overall_score=0.5,
            source_credibility_score=0.6,
            consistency_score=0.5,
            evidence_quality_score=0.4,
            temporal_recency_score=0.9,
            corroboration_score=0.3,
        )

        db.add(trust_score)
        db.commit()

        processing_time = (time.time() - start_time) * 1000

        return ExtractResponse(
            extracted_memories=[MemoryResponse.model_validate(memory)],
            metadata_extraction_confidence=0.8,
            processing_time_ms=processing_time,
        )
    except Exception as e:
        db.rollback()
        logger.error(f"Error extracting memories: {str(e)}", extra={"correlation_id": correlation_id}, exc_info=True)
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail=str(e))


@router.post("/analyze", response_model=AnalyzeResponse)
async def analyze_memories(
    request: AnalyzeRequest,
    db: Session = Depends(get_db),
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = "",
) -> AnalyzeResponse:
    """
    Analyze memories for contradictions and trust scores.

    Retrieves specified memories and performs comprehensive analysis including
    contradiction detection and trust score computation.
    """
    start_time = time.time()
    logger.info(
        f"Analyzing {len(request.memory_ids)} memories (agent: {request.agent_id})",
        extra={"correlation_id": correlation_id},
    )

    try:
        # Fetch memories
        memories = db.query(Memory).filter(Memory.id.in_(request.memory_ids)).all()

        if not memories:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="No memories found")

        # Fetch contradictions if requested
        contradictions = []
        if request.include_contradictions:
            contradiction_records = (
                db.query(Contradiction)
                .filter(Contradiction.memory_id.in_(request.memory_ids))
                .all()
            )
            contradictions = [ContradictionResponse.model_validate(c) for c in contradiction_records]

        # Fetch trust scores if requested
        trust_scores = []
        if request.include_trust_scores:
            trust_score_records = (
                db.query(TrustScore).filter(TrustScore.memory_id.in_(request.memory_ids)).all()
            )
            trust_scores = [TrustScoreResponse.model_validate(ts) for ts in trust_score_records]

        processing_time = (time.time() - start_time) * 1000

        return AnalyzeResponse(
            memories=[MemoryResponse.model_validate(m) for m in memories],
            contradictions=contradictions,
            trust_scores=trust_scores,
            analysis_summary={
                "total_memories": len(memories),
                "contradictions_found": len(contradictions),
                "average_trust_score": sum(ts.overall_score for ts in trust_scores) / len(trust_scores)
                if trust_scores
                else 0,
            },
            processing_time_ms=processing_time,
        )
    except HTTPException:
        raise
    except Exception as e:
        logger.error(f"Error analyzing memories: {str(e)}", extra={"correlation_id": correlation_id}, exc_info=True)
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail=str(e))


@router.post("/detect-contradictions", response_model=DetectContradictionsResponse)
async def detect_contradictions(
    request: DetectContradictionsRequest,
    db: Session = Depends(get_db),
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = "",
) -> DetectContradictionsResponse:
    """
    Detect contradictions for a specific memory.

    Compares a given memory against other memories to identify potential
    contradictions using semantic analysis.
    """
    start_time = time.time()
    logger.info(
        f"Detecting contradictions for memory {request.memory_id}",
        extra={"correlation_id": correlation_id},
    )

    try:
        # Fetch source memory
        source_memory = db.query(Memory).filter(Memory.id == request.memory_id).first()

        if not source_memory:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Memory not found")

        # Fetch comparison memories
        comparison_memories = (
            db.query(Memory)
            .filter(Memory.id != request.memory_id, Memory.agent_id == source_memory.agent_id)
            .limit(request.comparison_pool_size)
            .all()
        )

        # Detect contradictions
        detected_contradictions = contradiction_detector.detect_multiple_contradictions(
            source_memory.content, [m.content for m in comparison_memories], top_k=10
        )

        # Store detected contradictions
        contradiction_ids = []
        for idx, contradiction_data in enumerate(detected_contradictions):
            comparison_idx = contradiction_data.get("comparison_index", idx)
            if comparison_idx < len(comparison_memories):
                db_contradiction = Contradiction(
                    id=str(uuid.uuid4()),
                    memory_id=request.memory_id,
                    conflicting_memory_id=comparison_memories[comparison_idx].id,
                    contradiction_type=contradiction_data.get("contradiction_type", "unknown"),
                    confidence_score=contradiction_data.get("confidence_score", 0.0),
                    description=f"Detected {contradiction_data.get('contradiction_type')} contradiction",
                    analysis=contradiction_data.get("analysis", {}),
                )
                db.add(db_contradiction)
                contradiction_ids.append(db_contradiction.id)

        db.commit()

        # Fetch stored contradictions
        stored_contradictions = (
            db.query(Contradiction).filter(Contradiction.id.in_(contradiction_ids)).all()
        )

        processing_time = (time.time() - start_time) * 1000

        return DetectContradictionsResponse(
            source_memory=MemoryResponse.model_validate(source_memory),
            contradictions_found=[ContradictionResponse.model_validate(c) for c in stored_contradictions],
            total_comparison_count=len(comparison_memories),
            processing_time_ms=processing_time,
        )
    except HTTPException:
        raise
    except Exception as e:
        db.rollback()
        logger.error(
            f"Error detecting contradictions: {str(e)}", extra={"correlation_id": correlation_id}, exc_info=True
        )
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail=str(e))


@router.post("/repair", response_model=RepairResponse)
async def repair_memory(
    request: RepairRequest,
    db: Session = Depends(get_db),
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = "",
) -> RepairResponse:
    """
    Propose and apply memory repair.

    Analyzes a memory and proposes repairs based on contradictions and evidence,
    with optional manual override.
    """
    start_time = time.time()
    logger.info(
        f"Repairing memory {request.memory_id} (type: {request.repair_type})",
        extra={"correlation_id": correlation_id},
    )

    try:
        # Fetch memory and related data
        memory = db.query(Memory).filter(Memory.id == request.memory_id).first()

        if not memory:
            raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Memory not found")

        # Get contradictions
        contradictions = (
            db.query(Contradiction).filter(Contradiction.memory_id == request.memory_id).all()
        )

        # Gather evidence
        evidence_memories = []
        evidence_scores = []

        for contradiction in contradictions:
            conflicting_memory = db.query(Memory).filter(
                Memory.id == contradiction.conflicting_memory_id
            ).first()
            if conflicting_memory:
                evidence_memories.append(conflicting_memory.content)
                evidence_scores.append(1.0 - contradiction.confidence_score)

        # Apply manual fix if provided
        if request.manual_fix:
            repaired_content = request.manual_fix
            confidence = 0.95
            reasoning = "Manual repair applied by user"
        elif evidence_memories:
            # Propose automatic repair
            repair_proposal = memory_repair_engine.propose_repair(
                memory.content, evidence_memories, evidence_scores, request.repair_type
            )

            if not repair_proposal.get("repair_proposed"):
                raise HTTPException(
                    status_code=status.HTTP_422_UNPROCESSABLE_ENTITY,
                    detail="No repair could be proposed for this memory",
                )

            repaired_content = repair_proposal.get("repaired_content", memory.content)
            confidence = repair_proposal.get("confidence_score", 0.5)
            reasoning = repair_proposal.get("reasoning", "")
        else:
            raise HTTPException(
                status_code=status.HTTP_422_UNPROCESSABLE_ENTITY, detail="No evidence available for repair"
            )

        # Store repair record
        repair_id = str(uuid.uuid4())
        repair = Repair(
            id=repair_id,
            memory_id=request.memory_id,
            repair_type=request.repair_type,
            original_content=memory.content,
            repaired_content=repaired_content,
            confidence_score=confidence,
            status="PROPOSED",
            reasoning=reasoning,
        )

        db.add(repair)
        db.commit()

        processing_time = (time.time() - start_time) * 1000

        return RepairResponse(
            repair_id=repair_id,
            memory_id=request.memory_id,
            repair_type=request.repair_type,
            original_content=memory.content,
            proposed_repair=repaired_content,
            confidence_score=confidence,
            status="PROPOSED",
            reasoning=reasoning,
        )
    except HTTPException:
        raise
    except Exception as e:
        db.rollback()
        logger.error(f"Error repairing memory: {str(e)}", extra={"correlation_id": correlation_id}, exc_info=True)
        raise HTTPException(status_code=status.HTTP_500_INTERNAL_SERVER_ERROR, detail=str(e))


@router.get("/memories/{memory_id}", response_model=MemoryResponse)
async def get_memory(
    memory_id: str,
    db: Session = Depends(get_db),
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = "",
) -> MemoryResponse:
    """Retrieve a specific memory by ID."""
    logger.info(f"Retrieving memory {memory_id}", extra={"correlation_id": correlation_id})

    memory = db.query(Memory).filter(Memory.id == memory_id).first()

    if not memory:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Memory not found")

    return MemoryResponse.model_validate(memory)


@router.get("/trust/{memory_id}", response_model=TrustScoreResponse)
async def get_trust_score(
    memory_id: str,
    db: Session = Depends(get_db),
    correlation_id: Annotated[str, Depends(set_correlation_id_from_header)] = "",
) -> TrustScoreResponse:
    """Retrieve trust score for a memory."""
    logger.info(f"Retrieving trust score for memory {memory_id}", extra={"correlation_id": correlation_id})

    trust_score = db.query(TrustScore).filter(TrustScore.memory_id == memory_id).first()

    if not trust_score:
        raise HTTPException(status_code=status.HTTP_404_NOT_FOUND, detail="Trust score not found")

    return TrustScoreResponse.model_validate(trust_score)
