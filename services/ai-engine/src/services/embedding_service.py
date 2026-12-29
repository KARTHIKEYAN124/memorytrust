"""Semantic embedding service using Sentence Transformers."""

import hashlib
import json
import logging
from typing import Optional

import numpy as np
from sentence_transformers import SentenceTransformer, util

from src.config import settings
from src.logger import get_correlation_id

logger = logging.getLogger(__name__)


class EmbeddingService:
    """Service for computing semantic embeddings and similarity."""

    def __init__(self):
        """Initialize embedding service with pre-trained model."""
        self.model_name = settings.embeddings.model_name
        self.device = settings.embeddings.device
        self.batch_size = settings.embeddings.batch_size
        self.normalize = settings.embeddings.normalize_embeddings

        try:
            logger.info(
                f"Loading embedding model: {self.model_name}",
                extra={"correlation_id": get_correlation_id()},
            )
            self.model = SentenceTransformer(self.model_name, device=self.device)
            logger.info(
                "Embedding model loaded successfully",
                extra={"correlation_id": get_correlation_id()},
            )
        except Exception as e:
            logger.error(
                f"Failed to load embedding model: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def embed(self, text: str, normalize: Optional[bool] = None) -> list[float]:
        """
        Compute embedding for a single text.

        Args:
            text: Text to embed
            normalize: Whether to normalize embedding (defaults to config setting)

        Returns:
            List of floats representing the embedding vector
        """
        try:
            normalize_embedding = normalize if normalize is not None else self.normalize
            embedding = self.model.encode(
                text,
                batch_size=self.batch_size,
                convert_to_numpy=True,
                normalize_embeddings=normalize_embedding,
            )
            return embedding.tolist()
        except Exception as e:
            logger.error(
                f"Error computing embedding: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def embed_batch(
        self, texts: list[str], normalize: Optional[bool] = None
    ) -> list[list[float]]:
        """
        Compute embeddings for multiple texts efficiently.

        Args:
            texts: List of texts to embed
            normalize: Whether to normalize embeddings

        Returns:
            List of embedding vectors
        """
        try:
            if not texts:
                return []

            normalize_embedding = normalize if normalize is not None else self.normalize
            embeddings = self.model.encode(
                texts,
                batch_size=self.batch_size,
                convert_to_numpy=True,
                normalize_embeddings=normalize_embedding,
            )
            return embeddings.tolist()
        except Exception as e:
            logger.error(
                f"Error computing batch embeddings: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def semantic_similarity(
        self, text1: str, text2: str, return_embedding: bool = False
    ) -> dict:
        """
        Compute semantic similarity between two texts.

        Args:
            text1: First text
            text2: Second text
            return_embedding: Whether to return computed embeddings

        Returns:
            Dictionary with similarity score and optionally embeddings
        """
        try:
            embeddings = self.model.encode(
                [text1, text2],
                convert_to_numpy=True,
                normalize_embeddings=self.normalize,
            )

            # Compute cosine similarity
            similarity = util.cos_sim(embeddings[0], embeddings[1]).item()

            result = {"similarity_score": float(similarity)}

            if return_embedding:
                result["embedding1"] = embeddings[0].tolist()
                result["embedding2"] = embeddings[1].tolist()

            return result
        except Exception as e:
            logger.error(
                f"Error computing semantic similarity: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def semantic_search(
        self, query: str, texts: list[str], top_k: int = 5
    ) -> list[dict]:
        """
        Find most similar texts to query using semantic search.

        Args:
            query: Query text
            texts: Corpus of texts to search
            top_k: Number of top results to return

        Returns:
            List of dicts with text, score, and index
        """
        try:
            if not texts:
                return []

            query_embedding = self.model.encode(
                query,
                convert_to_numpy=True,
                normalize_embeddings=self.normalize,
            )
            corpus_embeddings = self.model.encode(
                texts,
                batch_size=self.batch_size,
                convert_to_numpy=True,
                normalize_embeddings=self.normalize,
            )

            # Compute similarities
            similarities = util.cos_sim(query_embedding, corpus_embeddings)[0]

            # Get top K
            top_results = util.semantic_search(
                query_embedding, corpus_embeddings, top_k=min(top_k, len(texts))
            )[0]

            results = []
            for hit in top_results:
                results.append(
                    {
                        "index": hit["corpus_id"],
                        "text": texts[hit["corpus_id"]],
                        "similarity_score": float(hit["score"]),
                    }
                )

            return results
        except Exception as e:
            logger.error(
                f"Error in semantic search: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    def pairwise_similarity(self, texts: list[str]) -> np.ndarray:
        """
        Compute pairwise similarity matrix for a list of texts.

        Args:
            texts: List of texts

        Returns:
            Numpy array of shape (n, n) with similarity scores
        """
        try:
            if not texts:
                return np.array([])

            embeddings = self.model.encode(
                texts,
                batch_size=self.batch_size,
                convert_to_numpy=True,
                normalize_embeddings=self.normalize,
            )

            # Compute cosine similarity matrix
            similarity_matrix = util.cos_sim(embeddings, embeddings)
            return similarity_matrix.numpy()
        except Exception as e:
            logger.error(
                f"Error computing pairwise similarity: {str(e)}",
                extra={"correlation_id": get_correlation_id()},
                exc_info=True,
            )
            raise

    @staticmethod
    def compute_content_hash(content: str) -> str:
        """
        Compute SHA256 hash of content for caching.

        Args:
            content: Content to hash

        Returns:
            Hex digest of SHA256 hash
        """
        return hashlib.sha256(content.encode()).hexdigest()

    def get_embedding_dimension(self) -> int:
        """Get the dimension of embeddings produced by this model."""
        return self.model.get_sentence_embedding_dimension()

    def get_model_info(self) -> dict:
        """Get information about the embedding model."""
        return {
            "model_name": self.model_name,
            "device": self.device,
            "embedding_dimension": self.get_embedding_dimension(),
            "normalize_embeddings": self.normalize,
            "batch_size": self.batch_size,
        }
