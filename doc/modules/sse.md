# 模块：SSE（任务实时推送）

- 目标：前端实时获取任务状态变更。
- 入口：`SseService`、`JobController`。
- 关键逻辑：
  - `/api/v1/jobs/{id}/events` 建立 SSE。
  - 推送事件 `job` 与 `heartbeat`。
