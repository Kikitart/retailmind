from types import SimpleNamespace

from app.graph.nodes import AgentNodes
from app.models.schemas import ChatRequest


class FakeJava:
    def __init__(self):
        self.idempotency_key = None

    def create_task(
        self,
        token,
        *,
        question,
        intent,
        context,
        idempotency_key,
        max_tool_calls,
    ):
        self.idempotency_key = idempotency_key
        return {"task": {"id": "101", "taskNo": "AT-TEST-101"}}


def build_nodes(java=None):
    return AgentNodes(
        SimpleNamespace(max_tool_calls=12),
        java or FakeJava(),
        None,
        None,
        lambda _: "token",
    )


def test_each_chat_request_has_independent_turn_id():
    first = ChatRequest(message="第一次分析", threadId="same-conversation")
    second = ChatRequest(message="第二次准备草稿", threadId="same-conversation")
    assert first.thread_id == second.thread_id
    assert first.turn_id != second.turn_id


def test_bootstrap_clears_previous_terminal_task():
    nodes = build_nodes()
    result = nodes.bootstrap(
        {
            "thread_id": "conversation-1",
            "turn_id": "turn-2",
            "task_id": 99,
            "task_no": "AT-OLD",
            "status": "SUCCEEDED",
            "confirmation": {"id": 1},
            "context": {"horizonDays": 7},
        }
    )
    assert result["task_id"] is None
    assert result["task_no"] is None
    assert result["status"] == "RUNNING"
    assert result["confirmation"] is None


def test_explicit_requested_task_can_still_be_reused():
    nodes = build_nodes()
    result = nodes.bootstrap(
        {
            "thread_id": "conversation-1",
            "turn_id": "turn-2",
            "requested_task_id": 88,
            "task_id": 99,
            "context": {},
        }
    )
    assert result["task_id"] == 88


def test_java_task_idempotency_is_per_turn_not_per_conversation():
    java = FakeJava()
    nodes = build_nodes(java)
    result = nodes.create_task(
        {
            "thread_id": "conversation-1",
            "turn_id": "turn-2",
            "message": "准备补货草稿",
            "intent": "REPLENISHMENT_PLAN",
            "context": {"storeId": 4, "productId": 47},
            "task_id": None,
            "events": [],
        }
    )
    assert result["task_id"] == 101
    assert java.idempotency_key == "PY-AGENT-TASK-conversation-1-turn-2"
