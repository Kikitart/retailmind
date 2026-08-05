from __future__ import annotations

from typing import Any, Literal
from uuid import uuid4

from pydantic import BaseModel, Field


Intent = Literal[
    "INVENTORY_ANALYSIS",
    "REPLENISHMENT_PLAN",
    "PLAN_QUERY",
    "BUSINESS_ANALYSIS",
]


class AgentContext(BaseModel):
    store_id: int | None = Field(default=None, alias="storeId")
    store_name: str | None = Field(default=None, alias="storeName")
    product_id: int | None = Field(default=None, alias="productId")
    product_name: str | None = Field(default=None, alias="productName")
    category_id: int | None = Field(default=None, alias="categoryId")
    horizon_days: int = Field(default=7, ge=1, le=30, alias="horizonDays")
    forecast_method: str = Field(default="MOVING_AVERAGE", alias="forecastMethod")
    plan_id: int | None = Field(default=None, alias="planId")
    plan_no: str | None = Field(default=None, alias="planNo")

    model_config = {"populate_by_name": True, "extra": "ignore"}


class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=2000)
    thread_id: str = Field(default_factory=lambda: f"rm-{uuid4().hex}", alias="threadId")
    # 同一会话可包含多轮问题；每一轮都使用独立 turnId 创建新的 Java Agent 任务。
    turn_id: str = Field(default_factory=lambda: f"rm-turn-{uuid4().hex}", alias="turnId")
    task_id: int | None = Field(default=None, alias="taskId")
    intent: Intent | None = None
    context: AgentContext = Field(default_factory=AgentContext)
    auto_prepare_write: bool | None = Field(default=None, alias="autoPrepareWrite")

    model_config = {"populate_by_name": True}




class Citation(BaseModel):
    title: str
    section: str
    source: str
    score: float
    excerpt: str


class ConfirmationInfo(BaseModel):
    confirmation_id: str = Field(alias="confirmationId")
    summary: str
    status: str
    task_id: str = Field(alias="taskId")

    model_config = {"populate_by_name": True}


class AgentEvent(BaseModel):
    event_type: str = Field(alias="eventType")
    node: str
    message: str
    data: dict[str, Any] = Field(default_factory=dict)

    model_config = {"populate_by_name": True}


class ChatResponse(BaseModel):
    thread_id: str = Field(alias="threadId")
    task_id: str | None = Field(default=None, alias="taskId")
    status: str
    intent: Intent | None = None
    answer: str
    missing_parameters: list[str] = Field(default_factory=list, alias="missingParameters")
    confirmation: ConfirmationInfo | None = None
    citations: list[Citation] = Field(default_factory=list)
    events: list[AgentEvent] = Field(default_factory=list)

    model_config = {"populate_by_name": True}


class ResumeRequest(BaseModel):
    approved: bool


class RejectRequest(BaseModel):
    reason: str = Field(default="用户拒绝Agent写操作", max_length=500)


class KnowledgeStatus(BaseModel):
    qdrant_available: bool = Field(alias="qdrantAvailable")
    collection: str
    point_count: int = Field(alias="pointCount")
    local_chunk_count: int = Field(alias="localChunkCount")
    embedding_provider: str = Field(alias="embeddingProvider")

    model_config = {"populate_by_name": True}
