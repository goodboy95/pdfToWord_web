# JobController 接口说明

> 默认所有接口需携带 `X-Auth-Token` 头；SSE/下载/预览可使用 `?token=` 参数。

## POST /api/v1/jobs
- 用途：上传 PDF，创建转换任务
- Content-Type：multipart/form-data
- 表单参数：
  - `file` 文件 必填 PDF
  - `pageRange` string 可选，页码范围（示例：`1-3,5`）
- 返回：任务对象

## GET /api/v1/jobs
- 用途：分页获取任务列表
- Query 参数：
  - `page` int 默认 0
  - `size` int 默认 20
- 返回：分页结构 `{items, page, size, total}`

## GET /api/v1/jobs/{id}
- 用途：获取任务详情

## GET /api/v1/jobs/{id}/download
- 用途：下载 docx
- 条件：任务状态为 COMPLETED

## GET /api/v1/jobs/{id}/preview
- 用途：获取预览页列表
- 返回：`[{page, url}]`

## GET /api/v1/jobs/{id}/preview/{page}
- 用途：获取预览页图片

## GET /api/v1/jobs/{id}/pages/{page}/xml
- 用途：获取单页 XML 片段（内部调试）
- 返回：XML 片段文本

## GET /api/v1/jobs/{id}/events
- 用途：SSE 实时任务推送
- 事件：
  - `job`：任务状态更新
  - `heartbeat`：心跳

## GET /api/v1/jobs/{id}/logs
- 用途：获取任务日志
- Query 参数：
  - `limit` int 可选，默认 200
- 返回：字符串数组（时间 + 级别 + 文本）

## POST /api/v1/jobs/{id}/cancel
- 用途：取消任务（处理中会尽快停止）

## DELETE /api/v1/jobs/{id}
- 用途：删除任务与文件
