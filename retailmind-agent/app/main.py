from __future__ import annotations

from contextlib import asynccontextmanager

from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import ORJSONResponse

from app.api.routes import chat, health, knowledge
from app.config import get_settings
from app.logging_config import configure_logging
from app.services.runtime import AgentRuntime


@asynccontextmanager
async def lifespan(app: FastAPI):
    settings = get_settings()
    configure_logging(settings.log_level)
    settings.validate_runtime()
    runtime = AgentRuntime(settings)
    runtime.start()
    app.state.runtime = runtime
    try:
        yield
    finally:
        runtime.close()


settings = get_settings()
app = FastAPI(
    title=settings.app_name,
    version="0.1.0",
    description="RetailMind LangGraph Agent service",
    default_response_class=ORJSONResponse,
    lifespan=lifespan,
)
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.app_cors_origins,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)
app.include_router(health.router)
app.include_router(chat.router)
app.include_router(knowledge.router)
