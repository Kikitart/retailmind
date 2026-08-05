from __future__ import annotations

from functools import lru_cache
from pathlib import Path
from typing import Annotated, Literal

from pydantic import Field, field_validator
from pydantic_settings import BaseSettings, NoDecode, SettingsConfigDict


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=".env",
        env_file_encoding="utf-8",
        case_sensitive=False,
        extra="ignore",
    )

    app_name: str = "RetailMind Agent"
    app_env: str = "dev"
    app_host: str = "0.0.0.0"
    app_port: int = 8090
    app_cors_origins: Annotated[list[str], NoDecode] = Field(
        default_factory=lambda: ["http://localhost:5173"]
    )

    java_base_url: str = "http://localhost:8080"
    java_connect_timeout_seconds: float = 5.0
    java_read_timeout_seconds: float = 60.0

    llm_provider: Literal["deepseek", "mock"] = "deepseek"
    deepseek_api_key: str = ""
    deepseek_base_url: str = "https://api.deepseek.com"
    deepseek_model: str = "deepseek-v4-flash"
    deepseek_timeout_seconds: float = 90.0
    deepseek_max_retries: int = 2
    deepseek_thinking_enabled: bool = False
    deepseek_reasoning_effort: Literal["low", "high", "max"] = "high"

    qdrant_url: str = "http://192.168.112.134:6333"
    qdrant_api_key: str = ""
    qdrant_collection: str = "retailmind_knowledge"
    qdrant_vector_size: int = 384
    qdrant_top_k: int = 5
    qdrant_required: bool = False

    redis_url: str = "redis://192.168.112.134:6379/1"
    redis_password: str = ""
    redis_required: bool = False
    session_ttl_seconds: int = 86400

    checkpoint_sqlite_path: Path = Path("./data/langgraph_checkpoints.sqlite")
    knowledge_dir: Path = Path("../knowledge")
    auto_ingest_knowledge: bool = True
    auto_prepare_write: bool = True
    max_tool_calls: int = 12
    log_level: str = "INFO"

    @field_validator("app_cors_origins", mode="before")
    @classmethod
    def parse_origins(cls, value: object) -> object:
        if isinstance(value, str):
            raw = value.strip()
            if not raw:
                return []
            if raw.startswith("["):
                import json

                parsed = json.loads(raw)
                if not isinstance(parsed, list):
                    raise ValueError("APP_CORS_ORIGINS 的 JSON 值必须是字符串数组")
                return [str(item).strip() for item in parsed if str(item).strip()]
            return [item.strip() for item in raw.split(",") if item.strip()]
        return value

    @field_validator("java_base_url", "deepseek_base_url", "qdrant_url", mode="after")
    @classmethod
    def strip_url(cls, value: str) -> str:
        return value.rstrip("/")

    def ensure_directories(self) -> None:
        self.checkpoint_sqlite_path.parent.mkdir(parents=True, exist_ok=True)

    def validate_runtime(self) -> None:
        if self.llm_provider == "deepseek" and not self.deepseek_api_key.strip():
            raise RuntimeError(
                "LLM_PROVIDER=deepseek 时必须在 .env 中填写 DEEPSEEK_API_KEY；"
                "首次无密钥验收可临时设置 LLM_PROVIDER=mock。"
            )


@lru_cache(maxsize=1)
def get_settings() -> Settings:
    settings = Settings()
    settings.ensure_directories()
    return settings
