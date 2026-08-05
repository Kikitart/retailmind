from app.retrieval.embedding import HashingEmbedding


def test_embedding_is_deterministic_and_normalized():
    embedder = HashingEmbedding(64)
    first = embedder.embed("补货计算规则")
    second = embedder.embed("补货计算规则")
    assert first == second
    assert len(first) == 64
    norm = sum(value * value for value in first) ** 0.5
    assert abs(norm - 1.0) < 1e-6
