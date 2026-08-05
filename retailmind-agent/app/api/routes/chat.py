from __future__ import annotations

import asyncio
import json
from threading import Thread

from fastapi import APIRouter, Depends, HTTPException
from fastapi.responses import StreamingResponse

from app.api.deps import get_access_token, get_runtime
from app.clients.java_client import JavaApiError
from app.models.schemas import ChatRequest, ChatResponse, ResumeRequest
from app.services.runtime import AgentRuntime

router = APIRouter(prefix="/api/v1/agent", tags=["agent"])


@router.post("/chat", response_model=ChatResponse)
def chat(
    request: ChatRequest,
    token: str = Depends(get_access_token),
    runtime: AgentRuntime = Depends(get_runtime),
):
    try:
        runtime.java.me(token)
        return runtime.run(request, token)
    except JavaApiError as exc:
        raise HTTPException(status_code=exc.status_code or 502, detail=str(exc)) from exc
    except RuntimeError as exc:
        raise HTTPException(status_code=502, detail=str(exc)) from exc


@router.post("/chat/stream")
async def chat_stream(
    request: ChatRequest,
    token: str = Depends(get_access_token),
    runtime: AgentRuntime = Depends(get_runtime),
):
    try:
        await asyncio.to_thread(runtime.java.me, token)
    except JavaApiError as exc:
        raise HTTPException(status_code=exc.status_code or 502, detail=str(exc)) from exc

    # LangGraph/DeepSeek 在独立线程中执行。
    # 即使浏览器、Vite 代理或 SSE 客户端中途断开，后台任务仍会继续完成，
    # 并由 AgentRuntime 写入会话快照，前端随后可按 threadId 恢复结果。
    channel: asyncio.Queue[tuple[str, object | None]] = asyncio.Queue()
    loop = asyncio.get_running_loop()

    def publish(kind: str, payload: object | None = None) -> None:
        try:
            loop.call_soon_threadsafe(channel.put_nowait, (kind, payload))
        except RuntimeError:
            # 应用关闭时事件循环可能已经结束；后台执行本身无需因此失败。
            pass

    def run_agent() -> None:
        try:
            for update in runtime.stream(request, token):
                publish("agent", update)
        except Exception as exc:
            publish("error", {"message": str(exc)})
        finally:
            publish("done")

    Thread(
        target=run_agent,
        name=f"retailmind-agent-stream-{request.thread_id}",
        daemon=True,
    ).start()

    async def generate():
        # 立即发送一条注释，促使浏览器和代理尽快建立流式响应。
        yield ": connected\n\n"
        while True:
            try:
                kind, payload = await asyncio.wait_for(channel.get(), timeout=10)
            except asyncio.TimeoutError:
                # DeepSeek 单次生成期间可能几十秒没有 LangGraph 节点更新。
                # 心跳避免 Vite、反向代理或浏览器将空闲连接误判为中断。
                yield ": heartbeat\n\n"
                continue

            if kind == "done":
                break

            event_name = "agent" if kind == "agent" else "error"
            yield f"event: {event_name}\n"
            yield "data: " + json.dumps(
                payload,
                ensure_ascii=False,
                default=str,
            ) + "\n\n"

    return StreamingResponse(
        generate(),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache, no-transform",
            "Connection": "keep-alive",
            "X-Accel-Buffering": "no",
        },
    )


@router.post("/threads/{thread_id}/resume", response_model=ChatResponse)
def resume(
    thread_id: str,
    request: ResumeRequest,
    token: str = Depends(get_access_token),
    runtime: AgentRuntime = Depends(get_runtime),
):
    try:
        runtime.java.me(token)
        return runtime.resume(thread_id, request.approved, token)
    except JavaApiError as exc:
        raise HTTPException(status_code=exc.status_code or 502, detail=str(exc)) from exc
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc


@router.get("/threads/{thread_id}")
def get_thread(
    thread_id: str,
    token: str = Depends(get_access_token),
    runtime: AgentRuntime = Depends(get_runtime),
):
    session = runtime.get_session(thread_id)
    if session is None:
        raise HTTPException(status_code=404, detail="Agent会话不存在或已过期")
    task_id = session.get("taskId")
    try:
        if task_id:
            runtime.java.get_task(token, int(task_id))
        else:
            runtime.java.me(token)
    except JavaApiError as exc:
        raise HTTPException(status_code=exc.status_code or 403, detail=str(exc)) from exc
    return session
