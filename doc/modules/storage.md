# 模块：Storage（本地文件存储）

- 目标：持久化上传文件、输出文件、预览图与任务 JSON。
- 入口：`StorageService`。
- 目录：
  - `data/uploads/` 上传 PDF
  - `data/outputs/` 输出 docx
  - `data/previews/` PDF 预览图
  - `data/jobs/` 任务元数据
  - `data/logs/` 任务日志
  - `data/xml/` Gemini 生成的 XML 片段
