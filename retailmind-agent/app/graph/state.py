from __future__ import annotations

from typing import Any, TypedDict


class AgentState(TypedDict, total=False):
    thread_id: str
    turn_id: str
    message: str
    requested_intent: str | None
    requested_task_id: int | None
    intent: str
    context: dict[str, Any]
    auto_prepare_write: bool
    prepare_draft: bool
    task_id: int | None
    task_no: str | None
    user_role: str
    missing_parameters: list[str]
    clarification_question: str
    tool_plan: list[str]
    tool_results: dict[str, Any]
    knowledge_hits: list[dict[str, Any]]
    answer: str
    confirmation: dict[str, Any] | None
    approved: bool | None
    status: str
    error: str | None
    events: list[dict[str, Any]]
