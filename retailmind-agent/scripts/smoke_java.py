from __future__ import annotations

import getpass

from app.clients.java_client import JavaBusinessClient
from app.config import get_settings


if __name__ == "__main__":
    settings = get_settings()
    client = JavaBusinessClient(settings)
    username = input("Java登录用户名 [operator01]: ").strip() or "operator01"
    password = getpass.getpass("密码 [password]: ") or "password"
    login = client.client.post("/api/auth/login", json={"username": username, "password": password})
    login.raise_for_status()
    token = login.json()["data"]["accessToken"]
    print("用户:", client.me(token))
    print("门店数:", len(client.list_stores(token)))
    print("商品数:", len(client.list_products(token)))
    client.close()
