from __future__ import annotations

import getpass
import os

import httpx


if __name__ == "__main__":
    username = input("Java登录用户名 [operator01]: ").strip() or "operator01"
    password = getpass.getpass("密码 [password]: ") or "password"
    # 本机 Java 与 Python Agent 服务必须直连，不继承 Windows/PyCharm 系统代理。
    with httpx.Client(trust_env=False) as client:
        java = client.post(
            "http://localhost:8080/api/auth/login",
            json={"username": username, "password": password},
            timeout=10,
        )
        java.raise_for_status()
        token = java.json()["data"]["accessToken"]

        result = client.post(
            "http://localhost:8090/api/v1/agent/chat",
            headers={"Authorization": f"Bearer {token}"},
            json={
                "message": "分析杭州滨江店薯片番茄味70g未来7天库存风险，不创建草稿",
                "autoPrepareWrite": False,
            },
            timeout=120,
        )
        result.raise_for_status()
        print(result.status_code)
        print(result.json())
