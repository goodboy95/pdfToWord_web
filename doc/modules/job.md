# 模块：Job（任务管理）

- 目标：上传、排队、处理、查询、取消、删除任务。
- 入口：`JobController`、`JobService`、`JobQueueService`、`JobStore`。
- 关键逻辑：
  - 上传即创建任务，状态 `QUEUED`，单线程排队处理。
  - `JobStore` 将任务元数据持久化到 `data/jobs/*.json`。
  - `JobLogService` 维护任务日志到 `data/logs/*.log`，提供查询接口。
  - 支持分页查询、取消任务、删除任务及文件。
