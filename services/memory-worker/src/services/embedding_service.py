"""Embedding service for vector extraction."""

import logging
from typing import Optional

import numpy as np
from sentence_transformers import SentenceTransformer

from src.config import settings
from src.logger import get_logger

logger = get_logger(__name__)


class EmbeddingService:
    """Service for generating embeddings."""

    def __init__(self):
        """Initialize embedding service."""
        self.model: Optional[SentenceTransformer] = None
        self._initialized = False

    async def initialize(self) -> None:
        """Initialize the embedding model."""
        logger.info(
            "Initializing embedding service",
            extra={"model": settings.embeddings.model_name},
        )
        try:
            self.model = SentenceTransformer(
                settings.embeddings.model_name, device=settings.embeddings.device
            )
            self._initialized = True
            logger.info("Embedding service initialized")
        except Exception as e:
            logger.exception("Failed to initialize embedding service", extra={"error": str(e)})
            raise

    async def cleanup(self) -> None:
        """Clean up embedding service."""
        if self.model:
            # Clean up model resources
            self.model = None
        logger.info("Embedding service cleaned up")

    async def get_embedding(self, text: str) -> list[float]:
        """Get embedding for text.

        Args:
            text: Text to embed.

        Returns:
            list[float]: Embedding vector.

        Raises:
            RuntimeError: If service not initialized.
        """
        if not self._initialized or not self.model:
            raise RuntimeError("Embedding service not initialized")

        try:
            # Generate embedding
            embedding = self.model.encode(
                text,
                convert_to_numpy=True,
                normalize_embeddings=settings.embeddings.normalize_embeddings,
            )

            # Convert to list
            embedding_list = embedding.tolist() if isinstance(embedding, np.ndarray) else embedding

            logger.debug(
                "Embedding generated",
                extra={"dimension": len(embedding_list), "text_length": len(text)},
            )

            return embedding_list

        except Exception as e:
            logger.exception("Error generating embedding", extra={"error": str(e)})
            raise

    async def get_batch_embeddings(self, texts: list[str]) -> list[list[float]]:
        """Get embeddings for multiple texts.

        Args:
            texts: List of texts to embed.

        Returns:
            list[list[float]]: List of embedding vectors.

        Raises:
            RuntimeError: If service not initialized.
        """
        if not self._initialized or not self.model:
            raise RuntimeError("Embedding service not initialized")

        try:
            # Generate embeddings in batches
            embeddings = self.model.encode(
                texts,
                batch_size=settings.embeddings.batch_size,
                convert_to_numpy=True,
                normalize_embeddings=settings.embeddings.normalize_embeddings,
            )

            # Convert to list of lists
            embeddings_list = embeddings.tolist() if isinstance(embeddings, np.ndarray) else embeddings

            logger.debug(
                "Batch embeddings generated",
                extra={"batch_size": len(embeddings_list)},
            )

            return embeddings_list

        except Exception as e:
            logger.exception("Error generating batch embeddings", extra={"error": str(e)})
            raise

    async def similarity(self, embedding1: list[float], embedding2: list[float]) -> float:
        """Calculate cosine similarity between two embeddings.

        Args:
            embedding1: First embedding vector.
            embedding2: Second embedding vector.

        Returns:
            float: Similarity score between 0 and 1.
        """
        try:
            vec1 = np.array(embedding1)
            vec2 = np.array(embedding2)

            # Cosine similarity
            similarity_score = np.dot(vec1, vec2) / (np.linalg.norm(vec1) * np.linalg.norm(vec2))

            return float(similarity_score)

        except Exception as e:
            logger.exception("Error calculating similarity", extra={"error": str(e)})
            raise


# Global embedding service instance
embedding_service = EmbeddingService()
