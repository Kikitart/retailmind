from fastapi import APIRouter, Depends

from app.api.deps import get_runtime
from app.services.runtime import AgentRuntime

router = APIRouter(tags=["health"])


@router.get("/health")
def health(runtime: AgentRuntime = Depends(get_runtime)):
    java_status = "UP"
    try:
        response = runtime.java.client.get("/actuator/health", timeout=5)
        if response.status_code >= 400:
            java_status = "DOWN"
    except Exception:
        java_status = "DOWN"
    return {
        "status": "UP",
        "service": runtime.settings.app_name,
        "llmProvider": runtime.settings.llm_provider,
        "javaBackend": java_status,
        "knowledge": runtime.knowledge.status(),
    }
