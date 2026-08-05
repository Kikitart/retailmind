from __future__ import annotations

import json
from typing import Any

import httpx
from pydantic import BaseModel, ValidationError
from tenacity import retry, retry_if_exception_type, stop_after_attempt, wait_exponential

from app.config import Settings


class LlmError(RuntimeError):
    pass


class DeepSeekClient:
    def __init__(self, settings: Settings):
        self.settings = settings
        self.client = httpx.Client(
            base_url=settings.deepseek_base_url,
            timeout=settings.deepseek_timeout_seconds,
            headers={
                "Authorization": f"Bearer {settings.deepseek_api_key}",
                "Content-Type": "application/json",
            },
        )

    def close(self) -> None:
        self.client.close()

    @retry(
        retry=retry_if_exception_type((httpx.ConnectError, httpx.ReadTimeout, LlmError)),
        stop=stop_after_attempt(3),
        wait=wait_exponential(multiplier=0.5, min=0.5, max=4),
        reraise=True,
    )
    def _complete(self, messages: list[dict[str, str]], *, json_mode: bool, max_tokens: int) -> str:
        body: dict[str, Any] = {
            "model": self.settings.deepseek_model,
            "messages": messages,
            "temperature": 0.1,
            "max_tokens": max_tokens,
            "stream": False,
        }
        if json_mode:
            body["response_format"] = {"type": "json_object"}
        if self.settings.deepseek_thinking_enabled:
            body["thinking"] = {"type": "enabled"}
            body["reasoning_effort"] = self.settings.deepseek_reasoning_effort
        response = self.client.post("/chat/completions", json=body)
        if response.status_code >= 400:
            raise LlmError(f"DeepSeek HTTP {response.status_code}: {response.text[:500]}")
        payload = response.json()
        try:
            content = payload["choices"][0]["message"]["content"]
        except (KeyError, IndexError, TypeError) as exc:
            raise LlmError("DeepSeek响应缺少 choices[0].message.content") from exc
        if not isinstance(content, str) or not content.strip():
            raise LlmError("DeepSeek返回了空内容")
        return content.strip()

    def structured(self, *, system: str, user: str, schema: type[BaseModel]) -> BaseModel:
        prompt = (
            f"{user}\n\n只输出一个JSON对象，不要使用Markdown代码块。"
            f"JSON必须符合以下字段说明：{json.dumps(schema.model_json_schema(), ensure_ascii=False)}"
        )
        raw = self._complete(
            [{"role": "system", "content": system}, {"role": "user", "content": prompt}],
            json_mode=True,
            max_tokens=1200,
        )
        try:
            return schema.model_validate_json(raw)
        except ValidationError as exc:
            raise LlmError(f"DeepSeek结构化输出校验失败：{exc}") from exc

    def answer(self, *, system: str, user: str) -> str:
        return self._complete(
            [{"role": "system", "content": system}, {"role": "user", "content": user}],
            json_mode=False,
            max_tokens=1800,
        )


class MockLlmClient:
    def close(self) -> None:
        return None

    def structured(self, *, system: str, user: str, schema: type[BaseModel]) -> BaseModel:
        del system
        data: dict[str, Any] = {}
        text = user.lower()
        if "补货" in user or "草稿" in user:
            data["intent"] = "REPLENISHMENT_PLAN"
            data["prepareDraft"] = True
        elif "计划" in user and ("查询" in user or "详情" in user):
            data["intent"] = "PLAN_QUERY"
            data["prepareDraft"] = False
        elif "经营" in user or "排行" in user or "全局" in user:
            data["intent"] = "BUSINESS_ANALYSIS"
            data["prepareDraft"] = False
        else:
            data["intent"] = "INVENTORY_ANALYSIS"
            data["prepareDraft"] = False
        data.update({
            "storeName": None,
            "productName": None,
            "horizonDays": 14 if "14天" in user else 7,
            "planNo": None,
        })
        return schema.model_validate(data)

    def answer(self, *, system: str, user: str) -> str:
        del system
        return "[Mock模式] 已完成受控工具调用。\n\n" + user[:1500]
