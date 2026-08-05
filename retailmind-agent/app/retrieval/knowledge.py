from __future__ import annotations

from dataclasses import dataclass
from pathlib import Path
import re
import uuid
from typing import Any

from qdrant_client import QdrantClient
from qdrant_client.models import Distance, PointStruct, VectorParams

from app.config import Settings
from app.retrieval.embedding import HashingEmbedding


@dataclass(frozen=True)
class KnowledgeChunk:
    chunk_id: str
    title: str
    section: str
    source: str
    text: str


class KnowledgeRepository:
    def __init__(self, settings: Settings):
        self.settings = settings
        self.embedding = HashingEmbedding(settings.qdrant_vector_size)
        self.local_chunks: list[KnowledgeChunk] = []
        self.client = QdrantClient(
            url=settings.qdrant_url,
            api_key=settings.qdrant_api_key or None,
            timeout=5,
        )
        self.qdrant_available = False

    def _read_chunks(self) -> list[KnowledgeChunk]:
        chunks: list[KnowledgeChunk] = []
        directory = self.settings.knowledge_dir.resolve()
        if not directory.exists():
            return chunks
        for path in sorted(directory.rglob("*.md")):
            text = path.read_text(encoding="utf-8")
            title_match = re.search(r"^#\s+(.+)$", text, re.MULTILINE)
            title = title_match.group(1).strip() if title_match else path.stem
            sections = re.split(r"(?m)^##\s+", text)
            preamble = sections[0]
            if preamble.strip():
                chunks.append(self._make_chunk(path, title, "概述", preamble))
            for section_block in sections[1:]:
                lines = section_block.splitlines()
                if not lines:
                    continue
                section = lines[0].strip()
                body = "\n".join(lines[1:]).strip()
                if body:
                    chunks.append(self._make_chunk(path, title, section, body))
        return chunks

    def _make_chunk(self, path: Path, title: str, section: str, body: str) -> KnowledgeChunk:
        source = path.relative_to(self.settings.knowledge_dir.resolve()).as_posix()
        text = f"{title}\n{section}\n{body}".strip()
        chunk_id = str(uuid.uuid5(uuid.NAMESPACE_URL, f"retailmind:{source}:{section}"))
        return KnowledgeChunk(chunk_id, title, section, source, text)

    def ensure_index(self, force: bool = False) -> dict[str, Any]:
        self.local_chunks = self._read_chunks()
        try:
            collections = {item.name for item in self.client.get_collections().collections}
            if force and self.settings.qdrant_collection in collections:
                self.client.delete_collection(self.settings.qdrant_collection)
                collections.remove(self.settings.qdrant_collection)
            if self.settings.qdrant_collection not in collections:
                self.client.create_collection(
                    collection_name=self.settings.qdrant_collection,
                    vectors_config=VectorParams(
                        size=self.settings.qdrant_vector_size,
                        distance=Distance.COSINE,
                    ),
                )
            points = [
                PointStruct(
                    id=chunk.chunk_id,
                    vector=self.embedding.embed(chunk.text),
                    payload={
                        "title": chunk.title,
                        "section": chunk.section,
                        "source": chunk.source,
                        "text": chunk.text,
                    },
                )
                for chunk in self.local_chunks
            ]
            if points:
                self.client.upsert(
                    collection_name=self.settings.qdrant_collection,
                    points=points,
                    wait=True,
                )
            self.qdrant_available = True
        except Exception:
            self.qdrant_available = False
            if self.settings.qdrant_required:
                raise
        return self.status()

    def status(self) -> dict[str, Any]:
        point_count = 0
        if self.qdrant_available:
            try:
                point_count = int(
                    self.client.count(
                        collection_name=self.settings.qdrant_collection,
                        exact=True,
                    ).count
                )
            except Exception:
                self.qdrant_available = False
        return {
            "qdrantAvailable": self.qdrant_available,
            "collection": self.settings.qdrant_collection,
            "pointCount": point_count,
            "localChunkCount": len(self.local_chunks),
            "embeddingProvider": "deterministic-hashing-v1",
        }

    def search(self, query: str, top_k: int | None = None) -> list[dict[str, Any]]:
        limit = top_k or self.settings.qdrant_top_k
        if not self.local_chunks:
            self.local_chunks = self._read_chunks()
        vector = self.embedding.embed(query)
        if self.qdrant_available:
            try:
                response = self.client.query_points(
                    collection_name=self.settings.qdrant_collection,
                    query=vector,
                    with_payload=True,
                    limit=limit,
                )
                return [
                    {
                        "title": point.payload.get("title", ""),
                        "section": point.payload.get("section", ""),
                        "source": point.payload.get("source", ""),
                        "text": point.payload.get("text", ""),
                        "score": float(point.score),
                    }
                    for point in response.points
                ]
            except Exception:
                self.qdrant_available = False
                if self.settings.qdrant_required:
                    raise
        scored = []
        for chunk in self.local_chunks:
            candidate = self.embedding.embed(chunk.text)
            score = sum(a * b for a, b in zip(vector, candidate, strict=True))
            scored.append((score, chunk))
        scored.sort(key=lambda item: item[0], reverse=True)
        return [
            {
                "title": chunk.title,
                "section": chunk.section,
                "source": chunk.source,
                "text": chunk.text,
                "score": float(score),
            }
            for score, chunk in scored[:limit]
        ]
