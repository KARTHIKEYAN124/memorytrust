"""Tests for embedding service."""

import pytest
from src.services.embedding_service import EmbeddingService


class TestEmbeddingService:
    """Test cases for EmbeddingService."""

    def test_embed_single_text(self, embedding_service):
        """Test embedding a single text."""
        text = "This is a test memory"
        embedding = embedding_service.embed(text)

        assert isinstance(embedding, list)
        assert len(embedding) > 0
        assert all(isinstance(x, float) for x in embedding)

    def test_embed_batch(self, embedding_service):
        """Test embedding multiple texts."""
        texts = [
            "Memory one about events",
            "Memory two about experiences",
            "Memory three about facts",
        ]

        embeddings = embedding_service.embed_batch(texts)

        assert len(embeddings) == len(texts)
        assert all(isinstance(e, list) for e in embeddings)
        assert all(len(e) > 0 for e in embeddings)

    def test_embed_empty_list(self, embedding_service):
        """Test embedding empty list."""
        embeddings = embedding_service.embed_batch([])
        assert embeddings == []

    def test_semantic_similarity(self, embedding_service):
        """Test semantic similarity computation."""
        text1 = "The agent learned from the experience"
        text2 = "The agent gained knowledge from the event"

        result = embedding_service.semantic_similarity(text1, text2)

        assert "similarity_score" in result
        assert 0 <= result["similarity_score"] <= 1
        assert result["similarity_score"] > 0.5  # Similar texts should have high similarity

    def test_semantic_similarity_dissimilar(self, embedding_service):
        """Test semantic similarity for dissimilar texts."""
        text1 = "The sky is blue"
        text2 = "23 times 45 equals 1035"

        result = embedding_service.semantic_similarity(text1, text2)

        assert "similarity_score" in result
        assert result["similarity_score"] < 0.5  # Dissimilar texts should have low similarity

    def test_semantic_search(self, embedding_service):
        """Test semantic search."""
        query = "Find information about memory"
        corpus = [
            "This memory discusses learning strategies",
            "Information about neural networks",
            "Memory management in systems",
            "Recipes for cooking pasta",
            "Facts about historical events",
        ]

        results = embedding_service.semantic_search(query, corpus, top_k=3)

        assert len(results) <= 3
        assert all("similarity_score" in r for r in results)
        assert all("text" in r for r in results)
        assert all("index" in r for r in results)
        # First result should be about memory, not pasta
        assert "memory" in results[0]["text"].lower()

    def test_pairwise_similarity(self, embedding_service):
        """Test pairwise similarity matrix."""
        texts = [
            "Memory about learning",
            "Knowledge about experiences",
            "Information about cooking",
        ]

        similarity_matrix = embedding_service.pairwise_similarity(texts)

        assert similarity_matrix.shape == (len(texts), len(texts))
        # Diagonal should be 1.0 (each text is identical to itself)
        assert all(abs(similarity_matrix[i, i] - 1.0) < 0.01 for i in range(len(texts)))
        # Similarity should be symmetric
        import numpy as np
        assert np.allclose(similarity_matrix, similarity_matrix.T)

    def test_content_hash(self):
        """Test content hashing."""
        content = "Test memory content"
        hash1 = EmbeddingService.compute_content_hash(content)
        hash2 = EmbeddingService.compute_content_hash(content)

        assert hash1 == hash2
        assert isinstance(hash1, str)
        assert len(hash1) == 64  # SHA256 hex digest

    def test_different_content_different_hash(self):
        """Test that different content produces different hashes."""
        content1 = "Memory one"
        content2 = "Memory two"

        hash1 = EmbeddingService.compute_content_hash(content1)
        hash2 = EmbeddingService.compute_content_hash(content2)

        assert hash1 != hash2

    def test_embedding_dimension(self, embedding_service):
        """Test embedding dimension property."""
        dim = embedding_service.get_embedding_dimension()
        assert isinstance(dim, int)
        assert dim > 0

    def test_model_info(self, embedding_service):
        """Test model info retrieval."""
        info = embedding_service.get_model_info()

        assert "model_name" in info
        assert "device" in info
        assert "embedding_dimension" in info
        assert "normalize_embeddings" in info
        assert "batch_size" in info
