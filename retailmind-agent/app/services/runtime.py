from __future__ import annotations

from contextlib import suppress
import sqlite3
from threading import Lock, RLock
from typing import Any

from langgraph.checkpoint.sqlite import SqliteSaver
from langgraph.types import Command

from app.clients.deepseek_client import DeepSeekClient, MockLlmClient
from app.clients.java_client import JavaBusinessClient
from app.config import Settings
from app.graph.builder import build_graph
from app.graph.nodes import AgentNodes
from app.models.schemas import ChatRequest, ChatResponse, Citation, ConfirmationInfo
from app.retrieval.knowledge import KnowledgeRepository
from app.services.session_store import SessionStore


class ThreadLocks:
    def __init__(self):
        self._guard = Lock()
        self._locks: dict[str, RLock] = {}

    def get(self, thread_id: str) -> RLock:
        with self._guard:
            return self._locks.setdefault(thread_id, RLock())


class AccessTokenVault:
    """In-process token holder.

    User JWTs are deliberately excluded from LangGraph checkpoints, Redis session payloads,
    logs and knowledge documents. A resume request must provide Authorization again.
    """

    def __init__(self):
        self._guard = Lock()
        self._tokens: dict[str, str] = {}

    def put(self, thread_id: str, token: str) -> None:
        with self._guard:
            self._tokens[thread_id] = token

    def get(self, thread_id: str) -> str | None:
        with self._guard:
            return self._tokens.get(thread_id)

    def remove(self, thread_id: str) -> None:
        with self._guard:
            self._tokens.pop(thread_id, None)


class AgentRuntime:
    def __init__(self, settings: Settings):
        self.settings = settings
        self.java = JavaBusinessClient(settings)
        self.llm = DeepSeekClient(settings) if settings.llm_provider == "deepseek" else MockLlmClient()
        self.knowledge = KnowledgeRepository(settings)
        self.sessions = SessionStore(settings)
        self.tokens = AccessTokenVault()
        self.sqlite = sqlite3.connect(
            settings.checkpoint_sqlite_path,
            check_same_thread=False,
        )
        self.sqlite.execute("PRAGMA journal_mode=WAL")
        self.checkpointer = SqliteSaver(self.sqlite)
        self.nodes = AgentNodes(
            settings,
            self.java,
            self.llm,
            self.knowledge,
            self.tokens.get,
        )
        self.graph = build_graph(self.nodes, self.checkpointer)
        self.locks = ThreadLocks()

    def start(self) -> None:
        if self.settings.auto_ingest_knowledge:
            self.knowledge.ensure_index(force=False)

    def close(self) -> None:
        self.java.close()
        self.llm.close()
        self.sessions.close()
        with suppress(Exception):
            self.sqlite.close()

    def run(self, request: ChatRequest, access_token: str) -> ChatResponse:
        thread_id = request.thread_id
        self.tokens.put(thread_id, access_token)
        config = {"configurable": {"thread_id": thread_id}}
        initial = self._initial_state(request)
        try:
            with self.locks.get(thread_id):
                result = self.graph.invoke(initial, config=config)
        except Exception as exc:
            self._mark_failed_from_checkpoint(thread_id, access_token, exc)
            raise
        response = self._to_response(thread_id, result)
        self.sessions.put(thread_id, response.model_dump(by_alias=True))
        return response

    def resume(self, thread_id: str, approved: bool, access_token: str) -> ChatResponse:
        self.tokens.put(thread_id, access_token)
        config = {"configurable": {"thread_id": thread_id}}
        try:
            with self.locks.get(thread_id):
                result = self.graph.invoke(Command(resume=approved), config=config)
        except Exception as exc:
            self._mark_failed_from_checkpoint(thread_id, access_token, exc)
            raise
        response = self._to_response(thread_id, result)
        self.sessions.put(thread_id, response.model_dump(by_alias=True))
        if response.status in {"SUCCEEDED", "FAILED", "CANCELLED"}:
            self.tokens.remove(thread_id)
        return response

    def stream(self, request: ChatRequest, access_token: str):
        thread_id = request.thread_id
        self.tokens.put(thread_id, access_token)
        config = {"configurable": {"thread_id": thread_id}}
        initial = self._initial_state(request)
        interrupt_payload = None
        try:
            with self.locks.get(thread_id):
                for update in self.graph.stream(initial, config=config, stream_mode="updates"):
                    if "__interrupt__" in update:
                        interrupt_payload = update["__interrupt__"]
                    yield update
                state = dict(self.graph.get_state(config).values)
        except Exception as exc:
            self._mark_failed_from_checkpoint(thread_id, access_token, exc)
            raise
        if interrupt_payload:
            state["__interrupt__"] = interrupt_payload
        response = self._to_response(thread_id, state)
        self.sessions.put(thread_id, response.model_dump(by_alias=True))
        yield {"final": response.model_dump(by_alias=True)}

    def get_session(self, thread_id: str) -> dict[str, Any] | None:
        return self.sessions.get(thread_id)

    def _initial_state(self, request: ChatRequest) -> dict[str, Any]:
        return {
            "thread_id": request.thread_id,
            "turn_id": request.turn_id,
            "message": request.message,
            "requested_intent": request.intent,
            # requested_task_id 仅用于显式接管既有 Java 任务。
            # 普通多轮对话每一轮均为 None，bootstrap 会清除上一轮 task_id。
            "requested_task_id": request.task_id,
            "task_id": request.task_id,
            "auto_prepare_write": (
                self.settings.auto_prepare_write
                if request.auto_prepare_write is None
                else request.auto_prepare_write
            ),
            "events": [],
        }

    def _mark_failed_from_checkpoint(self, thread_id: str, token: str, exc: Exception) -> None:
        config = {"configurable": {"thread_id": thread_id}}
        try:
            state = self.graph.get_state(config).values
            task_id = state.get("task_id") if state else None
            if task_id:
                self.java.fail_task(token, int(task_id), "PYTHON_AGENT_ERROR", str(exc)[:1000])
        except Exception:
            pass

    def _to_response(self, thread_id: str, state: dict[str, Any]) -> ChatResponse:
        interrupts = state.get("__interrupt__") or []
        confirmation = state.get("confirmation")
        if interrupts and not confirmation:
            value = interrupts[0].value
            confirmation = {
                "id": value.get("confirmationId"),
                "taskId": value.get("taskId"),
                "summary": value.get("summary"),
                "status": "PENDING",
            }
        citations = [
            Citation(
                title=hit.get("title", ""),
                section=hit.get("section", ""),
                source=hit.get("source", ""),
                score=float(hit.get("score") or 0),
                excerpt=str(hit.get("text") or "")[:280],
            )
            for hit in state.get("knowledge_hits") or []
        ]
        confirmation_info = None
        if confirmation:
            confirmation_info = ConfirmationInfo(
                confirmationId=str(confirmation.get("id") or confirmation.get("confirmationId")),
                summary=str(confirmation.get("summary") or ""),
                status=str(confirmation.get("status") or "PENDING"),
                taskId=str(confirmation.get("taskId") or state.get("task_id") or ""),
            )
        status = state.get("status") or ("WAITING_CONFIRMATION" if interrupts else "SUCCEEDED")
        return ChatResponse(
            threadId=thread_id,
            taskId=str(state["task_id"]) if state.get("task_id") else None,
            status=status,
            intent=state.get("intent"),
            answer=state.get("answer") or "",
            missingParameters=state.get("missing_parameters") or [],
            confirmation=confirmation_info,
            citations=citations,
            events=state.get("events") or [],
        )
