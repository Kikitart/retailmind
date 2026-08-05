from __future__ import annotations

from typing import Annotated

from fastapi import HTTPException, Request, Security
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from app.services.runtime import AgentRuntime


# 使用标准 OpenAPI HTTP Bearer 安全方案。
# Swagger UI 会显示 Authorize 按钮，并自动发送 Authorization 请求头。
bearer_scheme = HTTPBearer(
    scheme_name="BearerAuth",
    bearerFormat="JWT",
    description="粘贴 Java 后端登录返回的 accessToken。Swagger 会自动添加 Bearer 前缀。",
    auto_error=False,
)


def get_runtime(request: Request) -> AgentRuntime:
    return request.app.state.runtime


def get_access_token(
    credentials: Annotated[
        HTTPAuthorizationCredentials | None,
        Security(bearer_scheme),
    ],
) -> str:
    if credentials is None:
        raise HTTPException(status_code=401, detail="缺少Bearer Token")

    if credentials.scheme.lower() != "bearer":
        raise HTTPException(status_code=401, detail="Authorization必须使用Bearer Token")

    token = credentials.credentials.strip()
    if not token:
        raise HTTPException(status_code=401, detail="Bearer Token不能为空")
    return token
