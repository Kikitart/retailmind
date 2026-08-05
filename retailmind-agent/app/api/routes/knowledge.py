from fastapi import APIRouter, Depends, HTTPException

from app.api.deps import get_access_token, get_runtime
from app.clients.java_client import JavaApiError
from app.models.schemas import KnowledgeStatus
from app.services.runtime import AgentRuntime

router = APIRouter(prefix="/api/v1/knowledge", tags=["knowledge"])


@router.get("/status", response_model=KnowledgeStatus)
def status(runtime: AgentRuntime = Depends(get_runtime)):
    return runtime.knowledge.status()


@router.post("/reindex", response_model=KnowledgeStatus)
def reindex(
    token: str = Depends(get_access_token),
    runtime: AgentRuntime = Depends(get_runtime),
):
    try:
        user = runtime.java.me(token)
    except JavaApiError as exc:
        raise HTTPException(status_code=exc.status_code or 403, detail=str(exc)) from exc
    if user.get("roleCode") != "PURCHASER":
        raise HTTPException(status_code=403, detail="只有采购管理员可以重建知识库索引")
    return runtime.knowledge.ensure_index(force=True)
