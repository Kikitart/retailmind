from __future__ import annotations

from difflib import SequenceMatcher
import json
import re
from typing import Any, Literal
from uuid import uuid4

from pydantic import BaseModel, Field
from langgraph.types import Command, interrupt

from app.clients.deepseek_client import DeepSeekClient, MockLlmClient
from app.clients.java_client import JavaBusinessClient
from app.config import Settings
from app.graph.state import AgentState
from app.retrieval.knowledge import KnowledgeRepository


class UnderstandingOutput(BaseModel):
    intent: Literal["INVENTORY_ANALYSIS", "REPLENISHMENT_PLAN", "PLAN_QUERY", "BUSINESS_ANALYSIS"]
    store_name: str | None = Field(default=None, alias="storeName")
    product_name: str | None = Field(default=None, alias="productName")
    horizon_days: int = Field(default=7, alias="horizonDays")
    plan_no: str | None = Field(default=None, alias="planNo")
    prepare_draft: bool = Field(default=False, alias="prepareDraft")

    model_config = {"populate_by_name": True}


_NO_WRITE_PHRASES = (
    "不创建草稿",
    "不要创建草稿",
    "无需创建草稿",
    "不用创建草稿",
    "不生成草稿",
    "不要生成草稿",
    "不准备草稿",
    "不要准备草稿",
    "只分析",
    "仅分析",
    "只查询",
    "仅查询",
    "不执行补货",
)

_WRITE_DRAFT_PATTERN = re.compile(
    r"(?:创建|生成|准备|建立|发起).{0,8}(?:补货)?草稿|"
    r"(?:补货)?草稿.{0,8}(?:创建|生成|准备|建立|发起)"
)


def resolve_write_intent(
    message: str,
    parsed_intent: str,
    parsed_prepare_draft: bool,
) -> tuple[str, bool, str]:
    """用确定性规则约束模型意图，避免写操作被误分类或误触发。"""
    normalized = re.sub(r"\s+", "", message or "")
    if any(phrase in normalized for phrase in _NO_WRITE_PHRASES):
        intent = (
            "INVENTORY_ANALYSIS"
            if parsed_intent == "REPLENISHMENT_PLAN"
            else parsed_intent
        )
        return intent, False, "explicit_no_write"

    if _WRITE_DRAFT_PATTERN.search(normalized):
        return "REPLENISHMENT_PLAN", True, "explicit_write"

    if parsed_prepare_draft:
        return "REPLENISHMENT_PLAN", True, "model_prepare_draft"

    return parsed_intent, False, "read_only"


_PENDING_CONFIRMATION_SUFFIX = re.compile(
    r"\n\n系统已准备写操作确认：.*?"
    r"当前尚未创建补货计划，必须人工批准后才会创建 DRAFT 草稿。$",
    re.DOTALL,
)


def remove_pending_confirmation_suffix(answer: str) -> str:
    """恢复执行后删除 WAITING_CONFIRMATION 阶段的临时提示。"""
    return _PENDING_CONFIRMATION_SUFFIX.sub("", answer or "").rstrip()


def event(node: str, message: str, data: dict[str, Any] | None = None) -> dict[str, Any]:
    return {"eventType": "node", "node": node, "message": message, "data": data or {}}


class AgentNodes:
    def __init__(
        self,
        settings: Settings,
        java: JavaBusinessClient,
        llm: DeepSeekClient | MockLlmClient,
        knowledge: KnowledgeRepository,
        token_resolver,
    ):
        self.settings = settings
        self.java = java
        self.llm = llm
        self.knowledge = knowledge
        self.token_resolver = token_resolver

    def bootstrap(self, state: AgentState) -> dict[str, Any]:
        context = dict(state.get("context") or {})
        context.setdefault("horizonDays", 7)
        context.setdefault("forecastMethod", "MOVING_AVERAGE")

        # 同一个 LangGraph thread 可保存前端对话历史，但每一轮新问题必须
        # 清除上一轮已经终态化的 Java taskId。人工确认恢复不会经过 bootstrap，
        # 因此 WAITING_CONFIRMATION -> resume 仍会继续原任务。
        requested_task_id = state.get("requested_task_id")
        return {
            "context": context,
            "task_id": requested_task_id,
            "task_no": None,
            "intent": None,
            "prepare_draft": False,
            "status": "RUNNING",
            "missing_parameters": [],
            "clarification_question": "",
            "tool_plan": [],
            "tool_results": {},
            "knowledge_hits": [],
            "answer": "",
            "confirmation": None,
            "approved": None,
            "error": None,
            "events": [
                event(
                    "bootstrap",
                    "已接收用户问题并初始化新一轮Agent任务",
                    {"turnId": state.get("turn_id")},
                )
            ],
        }

    def understand(self, state: AgentState) -> dict[str, Any]:
        requested = state.get("requested_intent")
        context = dict(state.get("context") or {})
        if requested:
            parsed = UnderstandingOutput(
                intent=requested,
                storeName=context.get("storeName"),
                productName=context.get("productName"),
                horizonDays=int(context.get("horizonDays") or 7),
                planNo=context.get("planNo"),
                prepareDraft=requested == "REPLENISHMENT_PLAN",
            )
        else:
            parsed = self.llm.structured(
                system=(
                    "你是RetailMind意图解析器。只做意图分类和实体抽取，不计算库存，"
                    "不编造门店、商品、计划或数量。意图只能是 INVENTORY_ANALYSIS、"
                    "REPLENISHMENT_PLAN、PLAN_QUERY、BUSINESS_ANALYSIS。"
                ),
                user=state["message"],
                schema=UnderstandingOutput,
            )
        intent, prepare_draft, intent_source = resolve_write_intent(
            state["message"],
            parsed.intent,
            bool(parsed.prepare_draft),
        )
        for key, value in {
            "storeName": parsed.store_name,
            "productName": parsed.product_name,
            "horizonDays": parsed.horizon_days,
            "planNo": parsed.plan_no,
        }.items():
            if value not in (None, "") and context.get(key) in (None, ""):
                context[key] = value
        return {
            "intent": intent,
            "prepare_draft": prepare_draft,
            "context": context,
            "events": state.get("events", [])
            + [
                event(
                    "understand",
                    f"已识别意图：{intent}",
                    {
                        "context": context,
                        "prepareDraft": prepare_draft,
                        "intentSource": intent_source,
                    },
                )
            ],
        }

    def resolve_entities(self, state: AgentState) -> dict[str, Any]:
        token = self._token(state)
        context = dict(state.get("context") or {})
        missing: list[str] = []
        options: dict[str, Any] = {}
        intent = state["intent"]

        # Replenishment writes need an exact store and product. Read-only analysis may be global.
        stores = self.java.list_stores(token)
        if not context.get("storeId"):
            store_match = self._match_entity(
                state["message"],
                context.get("storeName"),
                stores,
                name_key="storeName",
                code_key="storeCode",
            )
            if store_match:
                context["storeId"] = int(store_match["id"])
                context["storeName"] = store_match["storeName"]
            elif intent == "REPLENISHMENT_PLAN":
                missing.append("storeId")
                options["stores"] = [
                    {"id": str(item["id"]), "name": item["storeName"], "code": item["storeCode"]}
                    for item in stores[:12]
                ]

        if not context.get("productId"):
            products = self.java.list_products(token, keyword=context.get("productName"))
            product_match = self._match_entity(
                state["message"],
                context.get("productName"),
                products,
                name_key="productName",
                code_key="productCode",
            )
            if product_match:
                context["productId"] = int(product_match["id"])
                context["productName"] = product_match["productName"]
            elif intent == "REPLENISHMENT_PLAN":
                missing.append("productId")
                options["products"] = [
                    {"id": str(item["id"]), "name": item["productName"], "code": item["productCode"]}
                    for item in products[:12]
                ]

        if intent == "PLAN_QUERY" and not context.get("planId"):
            if context.get("planNo"):
                detail = self.java.get_replenishment_by_no(token, str(context["planNo"]))
                plan = detail.get("plan") or {}
                context["planId"] = int(plan["id"])
            else:
                missing.append("planId")

        question = ""
        if missing:
            names = {"storeId": "目标门店", "productId": "目标商品", "planId": "补货计划ID或计划编号"}
            question = "请补充：" + "、".join(names[item] for item in missing) + "。"
        return {
            "context": context,
            "missing_parameters": missing,
            "clarification_question": question,
            "events": state.get("events", [])
            + [event("resolve_entities", "实体解析完成", {"missing": missing, **options})],
        }

    def clarify(self, state: AgentState) -> dict[str, Any]:
        return {
            "status": "NEEDS_CLARIFICATION",
            "answer": state.get("clarification_question") or "需要补充必要参数。",
            "events": state.get("events", [])
            + [event("clarify", "缺少业务参数，暂停工具调用")],
        }

    def create_task(self, state: AgentState) -> dict[str, Any]:
        if state.get("task_id"):
            return {
                "events": state.get("events", [])
                + [event("create_task", "复用已有Java Agent任务", {"taskId": str(state["task_id"])})]
            }
        context = state["context"]
        detail = self.java.create_task(
            self._token(state),
            question=state["message"],
            intent=state["intent"],
            context=context,
            # threadId 表示前端会话；turnId 表示本轮执行。
            # 同一会话连续提问时必须生成新的 Java 任务，不能复用已结束任务。
            idempotency_key=f"PY-AGENT-TASK-{state['thread_id']}-{state['turn_id']}",
            max_tool_calls=self.settings.max_tool_calls,
        )
        task = detail["task"]
        return {
            "task_id": int(task["id"]),
            "task_no": task["taskNo"],
            "events": state.get("events", [])
            + [event("create_task", "Java Agent任务已创建", {"taskId": str(task["id"]), "taskNo": task["taskNo"]})],
        }

    def plan_tools(self, state: AgentState) -> dict[str, Any]:
        intent = state["intent"]
        context = state.get("context") or {}
        if intent == "REPLENISHMENT_PLAN":
            plan = [
                "query_inventory_risk",
                "query_store_inventory",
                "query_product_sales",
                "query_supplier_rule",
                "calculate_replenishment",
            ]
        elif intent == "INVENTORY_ANALYSIS" and context.get("storeId") and context.get("productId"):
            plan = [
                "query_inventory_risk",
                "query_store_inventory",
                "query_product_sales",
                "query_supplier_rule",
                "calculate_replenishment",
            ]
        elif intent == "PLAN_QUERY":
            plan = ["get_replenishment_detail"]
        else:
            plan = ["query_inventory_risk"]
        self._record_step(
            state,
            node="tool_planning",
            step_type="PLANNING",
            response={"tools": plan},
        )
        return {
            "tool_plan": plan,
            "events": state.get("events", [])
            + [event("plan_tools", "已生成受控工具计划", {"tools": plan})],
        }

    def execute_tools(self, state: AgentState) -> dict[str, Any]:
        token = self._token(state)
        task_id = state["task_id"]
        context = state["context"]
        base = {
            "taskId": task_id,
            "storeId": context.get("storeId"),
            "productId": context.get("productId"),
            "horizonDays": context.get("horizonDays", 7),
            "forecastMethod": context.get("forecastMethod", "MOVING_AVERAGE"),
        }
        results: dict[str, Any] = {}
        for tool in state["tool_plan"]:
            if tool == "query_inventory_risk":
                body = {
                    "taskId": task_id,
                    "storeId": context.get("storeId"),
                    "keyword": context.get("productName"),
                    "horizonDays": context.get("horizonDays", 7),
                    "forecastMethod": context.get("forecastMethod", "MOVING_AVERAGE"),
                    "page": 1,
                    "size": 100,
                }
                results[tool] = self.java.query_inventory_risk(token, body)
            elif tool == "query_store_inventory":
                results[tool] = self.java.query_store_inventory(token, base)
            elif tool == "query_product_sales":
                results[tool] = self.java.query_product_sales(token, {
                    "taskId": task_id,
                    "storeId": context["storeId"],
                    "productId": context["productId"],
                })
            elif tool == "query_supplier_rule":
                results[tool] = self.java.query_supplier_rule(token, {
                    "taskId": task_id,
                    "productId": context["productId"],
                })
            elif tool == "calculate_replenishment":
                results[tool] = self.java.calculate_replenishment(token, base)
            elif tool == "get_replenishment_detail":
                results[tool] = self.java.get_replenishment_detail(token, {
                    "taskId": task_id,
                    "planId": context["planId"],
                })
        return {
            "tool_results": results,
            "events": state.get("events", [])
            + [event("execute_tools", "Java受控工具调用完成", {"tools": list(results)})],
        }

    def retrieve_rules(self, state: AgentState) -> dict[str, Any]:
        query = state["message"] + "\n" + json.dumps(
            self._tool_summary(state.get("tool_results") or {}), ensure_ascii=False
        )
        hits = self.knowledge.search(query)
        self._record_step(
            state,
            node="rag_retrieval",
            step_type="RETRIEVAL",
            response={"citations": [{"source": h["source"], "section": h["section"]} for h in hits]},
        )
        return {
            "knowledge_hits": hits,
            "events": state.get("events", [])
            + [event("retrieve_rules", f"已检索到 {len(hits)} 条业务规则", {"sources": [h["source"] for h in hits]})],
        }

    def compose_answer(self, state: AgentState) -> dict[str, Any]:
        summary = self._tool_summary(state.get("tool_results") or {})
        rules = [
            {
                "title": hit["title"],
                "section": hit["section"],
                "source": hit["source"],
                "text": hit["text"][:1200],
            }
            for hit in state.get("knowledge_hits") or []
        ]
        write_requested = (
            bool(state.get("auto_prepare_write"))
            and bool(state.get("prepare_draft"))
            and state.get("intent") == "REPLENISHMENT_PLAN"
        )
        write_status_instruction = (
            "用户明确请求准备补货草稿，但当前尚未调用写工具。"
            "只能称为“建议补货数量”，不得声称草稿已经创建、已经提交或已经修改库存；"
            "回答完成后系统将生成写操作确认并等待人工批准。"
            if write_requested
            else
            "当前是只读分析，不得声称已创建补货草稿、已提交计划或已修改库存。"
        )
        user = (
            f"用户问题：{state['message']}\n"
            f"意图：{state['intent']}\n"
            f"上下文：{json.dumps(state['context'], ensure_ascii=False)}\n"
            f"Java工具事实：{json.dumps(summary, ensure_ascii=False)}\n"
            f"检索规则：{json.dumps(rules, ensure_ascii=False)}\n"
            f"写操作状态约束：{write_status_instruction}\n\n"
            "请用中文回答。先给结论，再列关键依据。所有库存、销量、风险、建议数量必须只引用Java工具事实；"
            "规则解释必须标注[规则: 文件#章节]。不要自行改写补货数量，不要声称已修改库存或已审批。"
        )
        answer = self.llm.answer(
            system=(
                "你是RetailMind零售补货决策助手。Java工具结果是唯一业务事实来源；"
                "RAG文档是规则来源。你负责解释，不负责重新计算或绕过审批。"
            ),
            user=user,
        )
        self._record_step(
            state,
            node="answer_generation",
            step_type="LLM",
            response={"answer": answer[:4000]},
        )
        return {
            "answer": answer,
            "events": state.get("events", [])
            + [event("compose_answer", "DeepSeek已生成基于工具事实和规则引用的回答")],
        }

    def prepare_write(self, state: AgentState) -> dict[str, Any]:
        calculation = (state.get("tool_results") or {}).get("calculate_replenishment") or {}
        data = calculation.get("data") or {}
        quantity = int(data.get("suggestedQuantity") or 0)
        if quantity <= 0:
            return {
                "prepare_draft": False,
                "status": "SUCCEEDED",
                "events": state.get("events", [])
                + [event("prepare_write", "Java计算建议量为0，不创建写操作确认")],
            }
        context = state["context"]
        prepared = self.java.prepare_replenishment_draft(
            self._token(state),
            {
                "taskId": state["task_id"],
                "storeId": context["storeId"],
                "remark": "由RetailMind Python Agent分析后等待人工确认",
                "items": [
                    {
                        "productId": context["productId"],
                        "requestedQuantity": quantity,
                        "reason": "Java确定性规则计算建议",
                    }
                ],
                "idempotencyKey": f"PY-AGENT-DRAFT-{state['thread_id']}",
            },
        )
        confirmation = prepared["confirmation"]
        answer = (
            state.get("answer", "")
            + "\n\n系统已准备写操作确认："
            + str(confirmation.get("summary") or "创建补货草稿")
            + "。当前尚未创建补货计划，必须人工批准后才会创建 DRAFT 草稿。"
        )
        return {
            "answer": answer,
            "confirmation": confirmation,
            "status": "WAITING_CONFIRMATION",
            "events": state.get("events", [])
            + [event("prepare_write", "已生成Java写操作确认，等待用户决定", {"confirmationId": str(confirmation["id"])})],
        }

    def approval_gate(self, state: AgentState) -> dict[str, Any]:
        confirmation = state["confirmation"]
        approved = interrupt(
            {
                "action": "create_replenishment_draft",
                "confirmationId": str(confirmation["id"]),
                "summary": confirmation["summary"],
                "taskId": str(state["task_id"]),
                "message": "该操作将创建DRAFT补货计划，是否确认执行？",
            }
        )
        return {"approved": bool(approved)}

    def confirm_write(self, state: AgentState) -> dict[str, Any]:
        confirmation_id = int(state["confirmation"]["id"])
        result = self.java.confirm_replenishment_draft(self._token(state), confirmation_id)
        plan = (result.get("data") or {}).get("plan") or {}

        confirmation = dict(state.get("confirmation") or {})
        confirmation["status"] = "EXECUTED"
        confirmation["resultBusinessType"] = "REPLENISHMENT_PLAN"
        confirmation["resultBusinessId"] = str(plan.get("id") or "")
        confirmation["planNo"] = str(plan.get("planNo") or "")

        answer = remove_pending_confirmation_suffix(state.get("answer", "")) + (
            f"\n\n人工确认已通过，补货草稿已创建。"
            f"计划编号：{plan.get('planNo', '')}；状态：DRAFT。"
            "后续仍需运营人员提交审批、采购管理员审批，Agent没有绕过状态机。"
        )
        return {
            "answer": answer,
            "confirmation": confirmation,
            "status": "SUCCEEDED",
            "events": state.get("events", [])
            + [
                event(
                    "confirm_write",
                    "人工确认完成，补货草稿已创建",
                    {
                        "confirmationId": str(confirmation_id),
                        "confirmationStatus": "EXECUTED",
                        "planNo": plan.get("planNo"),
                    },
                )
            ],
        }

    def reject_write(self, state: AgentState) -> dict[str, Any]:
        confirmation_id = int(state["confirmation"]["id"])
        self.java.reject_replenishment_draft(
            self._token(state), confirmation_id, "用户在LangGraph人工确认节点拒绝执行"
        )

        confirmation = dict(state.get("confirmation") or {})
        confirmation["status"] = "REJECTED"

        answer = remove_pending_confirmation_suffix(state.get("answer", "")) + (
            "\n\n用户已拒绝创建补货草稿，未发生业务写入。"
        )
        return {
            "answer": answer,
            "confirmation": confirmation,
            "status": "CANCELLED",
            "events": state.get("events", [])
            + [
                event(
                    "reject_write",
                    "用户拒绝写操作，Java未创建补货草稿",
                    {
                        "confirmationId": str(confirmation_id),
                        "confirmationStatus": "REJECTED",
                    },
                )
            ],
        }

    def complete_read_task(self, state: AgentState) -> dict[str, Any]:
        if state.get("task_id"):
            self.java.complete_task(
                self._token(state),
                state["task_id"],
                {
                    "answer": state.get("answer", ""),
                    "intent": state.get("intent"),
                    "citations": [
                        {"source": hit["source"], "section": hit["section"]}
                        for hit in state.get("knowledge_hits") or []
                    ],
                },
            )
        return {
            "status": "SUCCEEDED",
            "events": state.get("events", [])
            + [event("complete", "Agent任务已完成并写回Java任务中心")],
        }

    def handle_error(self, state: AgentState) -> dict[str, Any]:
        message = state.get("error") or "Agent执行失败"
        if state.get("task_id"):
            try:
                self.java.fail_task(self._token(state), state["task_id"], "PYTHON_AGENT_ERROR", message)
            except Exception:
                pass
        return {
            "status": "FAILED",
            "answer": f"Agent执行失败：{message}",
            "events": state.get("events", []) + [event("error", message)],
        }

    def should_prepare_write(self, state: AgentState) -> bool:
        requested = bool(state.get("auto_prepare_write"))
        explicit_draft_intent = bool(state.get("prepare_draft"))
        if (
            not requested
            or not explicit_draft_intent
            or state.get("intent") != "REPLENISHMENT_PLAN"
        ):
            return False
        calculation = (state.get("tool_results") or {}).get("calculate_replenishment") or {}
        data = calculation.get("data") or {}
        return int(data.get("suggestedQuantity") or 0) > 0

    def _token(self, state: AgentState) -> str:
        token = self.token_resolver(state["thread_id"])
        if not token:
            raise RuntimeError("当前Agent会话缺少用户JWT，请重新携带Authorization后继续")
        return token

    def _record_step(
        self,
        state: AgentState,
        *,
        node: str,
        step_type: str,
        request: dict[str, Any] | None = None,
        response: dict[str, Any] | None = None,
    ) -> None:
        if not state.get("task_id"):
            return
        self.java.append_orchestration_step(
            self._token(state),
            state["task_id"],
            node_name=node,
            step_type=step_type,
            status="SUCCEEDED",
            request_data=request,
            response_data=response,
        )

    def _match_entity(
        self,
        message: str,
        explicit_name: str | None,
        items: list[dict[str, Any]],
        *,
        name_key: str,
        code_key: str,
    ) -> dict[str, Any] | None:
        target = (explicit_name or "").strip().lower()
        haystack = message.lower()
        exact = [
            item
            for item in items
            if str(item.get(name_key, "")).lower() in haystack
            or str(item.get(code_key, "")).lower() in haystack
            or (target and target in str(item.get(name_key, "")).lower())
            or (target and target == str(item.get(code_key, "")).lower())
        ]
        if len(exact) == 1:
            return exact[0]
        if target:
            ranked = sorted(
                items,
                key=lambda item: SequenceMatcher(
                    None, target, str(item.get(name_key, "")).lower()
                ).ratio(),
                reverse=True,
            )
            if ranked and SequenceMatcher(
                None, target, str(ranked[0].get(name_key, "")).lower()
            ).ratio() >= 0.72:
                return ranked[0]
        return None

    def _tool_summary(self, results: dict[str, Any]) -> dict[str, Any]:
        summary: dict[str, Any] = {}
        for name, result in results.items():
            data = result.get("data") if isinstance(result, dict) else result
            if name == "query_inventory_risk" and isinstance(data, dict):
                page = data.get("page") or {}
                summary[name] = {
                    "summary": data.get("summary"),
                    "records": (page.get("records") or [])[:5],
                }
            elif name == "query_product_sales" and isinstance(data, dict):
                summary[name] = data
            elif name == "query_supplier_rule" and isinstance(data, list):
                summary[name] = data[:5]
            else:
                summary[name] = data
        return summary
