# 模块：Processing（PDF → XML → DOCX）

- 目标：完成 PDF 渲染、Gemini 生成 Word XML 片段、docx4j 组装 Word。
- 入口：`ProcessingService`、`PdfService`、`GeminiXmlService`、`XmlFragmentService`、`DocxService`。
- 关键逻辑：
  - PDFBox 渲染页面为图片，用 Gemini 直接生成 WordprocessingML XML 片段（单页、无上下文）。
  - 图片以 JPEG Base64 提交，优先使用 `gemini.imageModel` 作为图片模型。
  - XML 片段通过 `XmlFragmentService` 进行清洗/解析，过滤非允许节点，并在必要时抽取可解析块。
  - XML 解析失败时，优先调用 Gemini OCR 生成简化 XML，仍失败再降级为 PDF 文本抽取。
  - docx4j 以模板包为基础组装 `document.xml`，按配置插入分页符或分节符。
  - FollowPdf 模式下按每页尺寸写入 SectionBreak，保证页面尺寸接近原 PDF。
  - 处理过程中写入任务日志，记录阶段、页码与异常。
