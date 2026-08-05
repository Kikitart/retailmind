from __future__ import annotations

import json
import logging
from typing import Any

import redis

from app.config import Settings

logger = logging.getLogger(__name__)


class SessionStore:
    def __init__(self, settings: Settings):
        self.settings = settings
        self._memory: dict[str, dict[str, Any]] = {}
        self._redis: redis.Redis | None = None
        try:
            self._redis = redis.Redis.from_url(
                settings.redis_url,
                password=settings.redis_password or None,
                decode_responses=True,
                socket_connect_timeout=2,
                socket_timeout=2,
            )
            self._redis.ping()
        except Exception as exc:
            self._redis = None
            logger.warning("Redis unavailable, using in-process session fallback: %s", exc)
            if settings.redis_required:
                raise

    def put(self, thread_id: str, value: dict[str, Any]) -> None:
        self._memory[thread_id] = value
        if self._redis is not None:
            self._redis.setex(
                f"retailmind:agent:session:{thread_id}",
                self.settings.session_ttl_seconds,
                json.dumps(value, ensure_ascii=False, default=str),
            )

    def get(self, thread_id: str) -> dict[str, Any] | None:
        if self._redis is not None:
            raw = self._redis.get(f"retailmind:agent:session:{thread_id}")
            if raw:
                return json.loads(raw)
        return self._memory.get(thread_id)

    def close(self) -> None:
        if self._redis is not None:
            self._redis.close()
