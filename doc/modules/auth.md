# 模块：Auth（登录鉴权）

- 目标：固定密码登录，返回临时 Token。
- 入口：`AuthController`、`AuthService`、`AuthFilter`。
- 关键逻辑：
  - 登录校验固定密码，生成 12 小时 Token。
  - API 请求默认校验 `X-Auth-Token` 或 `Authorization: Bearer`。
  - SSE/下载/预览支持 `?token=` 参数。
