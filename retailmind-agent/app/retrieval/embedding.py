from __future__ import annotations

import hashlib
import math
import re


class HashingEmbedding:
    """Dependency-free deterministic embedding for a small Chinese rules corpus.

    It combines CJK characters, adjacent CJK bigrams and alphanumeric tokens. This is
    deliberately local and reproducible; it can later be replaced by an embedding model
    without changing Qdrant payloads or the retriever interface.
    """

    def __init__(self, dimension: int = 384):
        self.dimension = dimension

    def _tokens(self, text: str) -> list[str]:
        lowered = text.lower()
        latin = re.findall(r"[a-z0-9_\-]+", lowered)
        cjk = re.findall(r"[\u4e00-\u9fff]", lowered)
        bigrams = [cjk[index] + cjk[index + 1] for index in range(len(cjk) - 1)]
        return latin + cjk + bigrams

    def embed(self, text: str) -> list[float]:
        vector = [0.0] * self.dimension
        for token in self._tokens(text):
            digest = hashlib.sha256(token.encode("utf-8")).digest()
            index = int.from_bytes(digest[:4], "big") % self.dimension
            sign = 1.0 if digest[4] % 2 == 0 else -1.0
            vector[index] += sign
        norm = math.sqrt(sum(value * value for value in vector))
        if norm == 0:
            return vector
        return [value / norm for value in vector]
