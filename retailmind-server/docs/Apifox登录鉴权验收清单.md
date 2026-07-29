# RetailMind 登录鉴权验收清单

## 1. 正确登录

`POST /api/auth/login`

```json
{
  "username": "operator01",
  "password": "password"
}
```

预期：

- HTTP 200
- `code = 0`
- 返回 `accessToken`
- `user.roleCode = OPERATOR`

## 2. 错误密码

```json
{
  "username": "operator01",
  "password": "wrong-password"
}
```

预期：

- `code = 40101`
- 提示用户名或密码错误
- 不返回Token

## 3. 未登录访问

`GET /api/auth/me`

不携带Authorization。

预期：

- HTTP 401
- `code = 401`

## 4. 当前用户

携带：

`Authorization: Bearer <token>`

访问：

`GET /api/auth/me`

预期返回当前用户ID、用户名、姓名和角色。

## 5. 角色隔离

运营账号：

- `/api/test/operator`：成功
- `/api/test/purchaser`：HTTP 403

采购账号：

- `/api/test/purchaser`：成功
- `/api/test/operator`：HTTP 403

## 6. 退出与Token黑名单

携带Token调用：

`POST /api/auth/logout`

再使用相同Token请求：

`GET /api/auth/me`

预期：

- HTTP 401
- 旧Token不可继续使用
- Redis中出现前缀为 `retailmind:auth:blacklist:` 的临时键
