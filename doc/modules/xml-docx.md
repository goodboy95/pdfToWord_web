# 模块：XML DOCX（XML 片段生成与组装）

- 目标：以单页 XML 片段为输入，组装最终 docx。
- 入口：
  - `GeminiXmlService`：单页图片 → XML 片段
  - `XmlFragmentService`：XML 清洗、解析、过滤
  - `DocxService`：模板加载与 docx 组装
- 关键逻辑：
  - 每页调用 Gemini 输出 `w:p`/`w:tbl` 等片段，不含 `w:document`/`w:body`。
  - 片段统一包裹在 `<w:body>` 下解析，过滤非允许节点，必要时抽取可解析块。
  - 清洗阶段会修复裸露的 `w:br`/`w:tab`，避免解析失败。
  - XML 无法解析时尝试 OCR 简化输出，再降级为 PDF 文本抽取段落。
  - 组装时依次追加片段，必要时插入分页符。
  - 模板路径可配置，缺省使用 docx4j 默认包。
- 版式还原关键点：
  - FollowPdf 需要每页 SectionBreak(NextPage)，A4 用 PageBreak。
  - 模板样式与默认字体必须统一，否则视觉差异明显。
  - 表格必须包含 `w:tblGrid` 与合并信息，避免宽度与合并错位。
  - `processing.xml.pageSizeMode=FollowPdf` 时按页写入 `SectPr.PgSz`。
