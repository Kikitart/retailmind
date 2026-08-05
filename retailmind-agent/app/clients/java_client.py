from __future__ import annotations

from typing import Any, Iterable

import httpx
from tenacity import retry, retry_if_exception_type, stop_after_attempt, wait_exponential

from app.config import Settings


class JavaApiError(RuntimeError):
    def __init__(self, message: str, *, status_code: int | None = None, code: int | None = None):
        super().__init__(message)
        self.status_code = status_code
        self.code = code


class JavaBusinessClient:
    def __init__(self, settings: Settings):
        self.settings = settings
        self.client = httpx.Client(
            base_url=settings.java_base_url,
            # Java 业务后端通常位于 localhost 或局域网。
            # 禁止继承系统 HTTP(S)_PROXY，避免本机请求被代理后返回 502。
            trust_env=False,
            timeout=httpx.Timeout(
                connect=settings.java_connect_timeout_seconds,
                read=settings.java_read_timeout_seconds,
                write=30.0,
                pool=5.0,
            ),
            headers={"Content-Type": "application/json"},
        )

    def close(self) -> None:
        self.client.close()

    def _headers(self, access_token: str) -> dict[str, str]:
        token = access_token.removeprefix("Bearer ").strip()
        if not token:
            raise JavaApiError("缺少用户JWT，无法调用Java受控业务工具", status_code=401)
        return {"Authorization": f"Bearer {token}"}

    @retry(
        retry=retry_if_exception_type((httpx.ConnectError, httpx.ReadTimeout)),
        stop=stop_after_attempt(3),
        wait=wait_exponential(multiplier=0.3, min=0.3, max=2),
        reraise=True,
    )
    def _request(
        self,
        method: str,
        path: str,
        access_token: str,
        *,
        json_body: dict[str, Any] | None = None,
        params: dict[str, Any] | None = None,
    ) -> Any:
        response = self.client.request(
            method,
            path,
            headers=self._headers(access_token),
            json=json_body,
            params=params,
        )
        try:
            payload = response.json()
        except ValueError as exc:
            raise JavaApiError(
                f"Java后端返回非JSON响应：HTTP {response.status_code}",
                status_code=response.status_code,
            ) from exc
        if response.status_code >= 400:
            raise JavaApiError(
                payload.get("message") or f"Java后端HTTP {response.status_code}",
                status_code=response.status_code,
                code=payload.get("code"),
            )
        if payload.get("code") != 0:
            raise JavaApiError(
                payload.get("message") or "Java业务接口调用失败",
                status_code=response.status_code,
                code=payload.get("code"),
            )
        return payload.get("data")

    def me(self, token: str) -> dict[str, Any]:
        return self._request("GET", "/api/auth/me", token)

    def list_stores(self, token: str) -> list[dict[str, Any]]:
        return self._request("GET", "/api/stores", token)

    def list_products(self, token: str, *, keyword: str | None = None) -> list[dict[str, Any]]:
        records: list[dict[str, Any]] = []
        page = 1
        while True:
            data = self._request(
                "GET",
                "/api/products",
                token,
                params={"page": page, "size": 100, "keyword": keyword or ""},
            )
            records.extend(data.get("records") or [])
            if page >= int(data.get("totalPages") or 0):
                break
            page += 1
        return records

    def create_task(
        self,
        token: str,
        *,
        question: str,
        intent: str,
        context: dict[str, Any],
        idempotency_key: str,
        max_tool_calls: int,
    ) -> dict[str, Any]:
        return self._request(
            "POST",
            "/api/agent-tasks",
            token,
            json_body={
                "question": question,
                "intent": intent,
                "context": context,
                "maxToolCalls": max_tool_calls,
                "idempotencyKey": idempotency_key,
            },
        )

    def get_task(self, token: str, task_id: int) -> dict[str, Any]:
        return self._request("GET", f"/api/agent-tasks/{task_id}", token)

    def append_orchestration_step(
        self,
        token: str,
        task_id: int,
        *,
        node_name: str,
        step_type: str,
        status: str,
        request_data: dict[str, Any] | None = None,
        response_data: dict[str, Any] | None = None,
        error_code: str | None = None,
        error_message: str | None = None,
    ) -> dict[str, Any]:
        return self._request(
            "POST",
            f"/api/agent-tasks/{task_id}/orchestration-steps",
            token,
            json_body={
                "nodeName": node_name,
                "stepType": step_type,
                "status": status,
                "request": request_data or {},
                "response": response_data or {},
                "errorCode": error_code,
                "errorMessage": error_message,
            },
        )

    def complete_task(self, token: str, task_id: int, result: dict[str, Any]) -> dict[str, Any]:
        return self._request(
            "POST",
            f"/api/agent-tasks/{task_id}/complete",
            token,
            json_body={"result": result},
        )

    def fail_task(self, token: str, task_id: int, error_code: str, message: str) -> dict[str, Any]:
        return self._request(
            "POST",
            f"/api/agent-tasks/{task_id}/fail",
            token,
            json_body={"errorCode": error_code, "errorMessage": message},
        )

    def query_inventory_risk(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request("POST", "/api/agent-tools/query-inventory-risk", token, json_body=body)

    def query_store_inventory(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request("POST", "/api/agent-tools/query-store-inventory", token, json_body=body)

    def query_product_sales(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request("POST", "/api/agent-tools/query-product-sales", token, json_body=body)

    def query_supplier_rule(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request("POST", "/api/agent-tools/query-supplier-rule", token, json_body=body)

    def calculate_replenishment(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request("POST", "/api/agent-tools/calculate-replenishment", token, json_body=body)

    def get_replenishment_by_no(self, token: str, plan_no: str) -> dict[str, Any]:
        return self._request(
            "GET",
            f"/api/replenishment-plans/by-no/{plan_no}",
            token,
        )

    def get_replenishment_detail(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request("POST", "/api/agent-tools/get-replenishment-detail", token, json_body=body)

    def prepare_replenishment_draft(self, token: str, body: dict[str, Any]) -> dict[str, Any]:
        return self._request(
            "POST", "/api/agent-tools/create-replenishment-draft/prepare", token, json_body=body
        )

    def confirm_replenishment_draft(self, token: str, confirmation_id: int) -> dict[str, Any]:
        return self._request(
            "POST",
            f"/api/agent-tools/create-replenishment-draft/confirm/{confirmation_id}",
            token,
        )

    def reject_replenishment_draft(
        self, token: str, confirmation_id: int, reason: str
    ) -> dict[str, Any]:
        return self._request(
            "POST",
            f"/api/agent-tools/create-replenishment-draft/reject/{confirmation_id}",
            token,
            json_body={"reason": reason},
        )
