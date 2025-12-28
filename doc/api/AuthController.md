# AuthController 接口说明

## POST /api/v1/auth/login
- 用途：固定密码登录，返回临时 Token
- Content-Type：application/json
- 请求参数：
  - `password` string 必填，固定密码
- 返回：
  - `code` string，`0` 表示成功
  - `message` string
  - `data.token` string 登录 Token
  - `data.expiresAt` string ISO 时间
- 示例：
```json
{
  "password": "changeme"
}
```
