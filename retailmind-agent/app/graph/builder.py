from __future__ import annotations

from langgraph.graph import END, START, StateGraph

from app.graph.nodes import AgentNodes
from app.graph.state import AgentState


def build_graph(nodes: AgentNodes, checkpointer):
    builder = StateGraph(AgentState)
    builder.add_node("bootstrap", nodes.bootstrap)
    builder.add_node("understand", nodes.understand)
    builder.add_node("resolve_entities", nodes.resolve_entities)
    builder.add_node("clarify", nodes.clarify)
    builder.add_node("create_task", nodes.create_task)
    builder.add_node("plan_tools", nodes.plan_tools)
    builder.add_node("execute_tools", nodes.execute_tools)
    builder.add_node("retrieve_rules", nodes.retrieve_rules)
    builder.add_node("compose_answer", nodes.compose_answer)
    builder.add_node("prepare_write", nodes.prepare_write)
    builder.add_node("approval_gate", nodes.approval_gate)
    builder.add_node("confirm_write", nodes.confirm_write)
    builder.add_node("reject_write", nodes.reject_write)
    builder.add_node("complete_read_task", nodes.complete_read_task)
    builder.add_node("handle_error", nodes.handle_error)

    builder.add_edge(START, "bootstrap")
    builder.add_edge("bootstrap", "understand")
    builder.add_edge("understand", "resolve_entities")
    builder.add_conditional_edges(
        "resolve_entities",
        lambda state: "clarify" if state.get("missing_parameters") else "create_task",
        {"clarify": "clarify", "create_task": "create_task"},
    )
    builder.add_edge("clarify", END)
    builder.add_edge("create_task", "plan_tools")
    builder.add_edge("plan_tools", "execute_tools")
    builder.add_edge("execute_tools", "retrieve_rules")
    builder.add_edge("retrieve_rules", "compose_answer")
    builder.add_conditional_edges(
        "compose_answer",
        lambda state: "prepare_write" if nodes.should_prepare_write(state) else "complete_read_task",
        {"prepare_write": "prepare_write", "complete_read_task": "complete_read_task"},
    )
    builder.add_edge("prepare_write", "approval_gate")
    builder.add_conditional_edges(
        "approval_gate",
        lambda state: "confirm_write" if state.get("approved") else "reject_write",
        {"confirm_write": "confirm_write", "reject_write": "reject_write"},
    )
    builder.add_edge("confirm_write", END)
    builder.add_edge("reject_write", END)
    builder.add_edge("complete_read_task", END)
    builder.add_edge("handle_error", END)
    return builder.compile(checkpointer=checkpointer)
