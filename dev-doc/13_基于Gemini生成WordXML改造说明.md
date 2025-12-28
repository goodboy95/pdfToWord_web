# 基于 Gemini 逐页生成 Word XML 的改造说明

> 本文档用于替换现有“OCR → IR → docx4j 组装”链路中的核心输出方式，改为“Gemini 逐页输出 WordprocessingML 片段 → 程序组装 docx”。保持单并发与全部现有功能（上传、历史记录、下载、状态与日志、OCR/表格识别等）。

## 1. 改造目标与约束

- 每次只给 Gemini 一页 PDF 内容（单页图像），不提供上下文。
- Gemini 返回该页对应的 WordprocessingML XML 片段（不含页眉页脚、`w:document`、`w:body`、`w:sectPr`）。
- 版式尽可能一致；图片用占位符，不保留原图。
- 严格分页：每页必须落在固定分页位置。
- 仍需使用 Gemini 进行 OCR 与表格排版识别。
- docx 其他 XML 由系统模板提供（styles/theme/numbering 等）。

## 2. 总体流程调整（从端到端视角）

### 2.1 新流程（高层）

1. PDF 预处理：按页渲染成图（保持原分辨率策略）。
2. 单页请求 Gemini：输入该页图像与统一提示词，输出 XML 片段（仅 `w:p` / `w:tbl` 等主体节点）。
3. XML 校验与清洗：解析片段，过滤不允许节点，必要时抽取可解析块并修复非法字符。
4. 片段拼接：将每页片段插入到 `document.xml` 的 `<w:body>` 中，并在每页末尾插入强制分页。
5. 组合 docx：以模板包为基础，替换/生成 `word/document.xml`，输出最终 docx。

### 2.2 关键变化

- **不再生成 IR / OCR 元素树**作为 docx 排版的唯一输入；改为“页级 XML 片段”。
- **docx4j 主要负责包结构与资源装配**，不再做细粒度排版映射。
- **表格来源可混合**：若程序解析更准确则用本地生成 `w:tbl`；否则依赖 Gemini 输出的表格 XML。
- **OCR 降级保底**：XML 解析失败时调用 Gemini OCR 生成简化段落/表格 XML。

### 2.3 版式还原质量检查清单（实现与配置）

下列项若未满足，最容易导致“格式不像原扫描件”的主观感受偏差：

1. **页面尺寸与分页**
   - `layout.pageSizeMode=FollowPdf` 时，每页需要 **SectionBreak(NextPage)**；A4 模式用 PageBreak。
   - 页眉页脚裁切若启用，FollowPdf 的页面高度必须使用“裁切后高度”。
2. **渲染与图像输入**
   - 渲染 DPI 建议 300；避免过度缩放导致文字粘连或断裂。
   - `gemini.image.maxLongEdgePx` 与 `gemini.image.jpegQuality` 不宜过低，防止细节丢失。
3. **模板与样式**
   - 模板 `styles.xml` 必须设置默认字体/字号（`docx.fontEastAsia`/`docx.fontAscii`/`docx.defaultFontSizeHalfPoints`）。
   - 禁止模板内启用页眉/页脚与多余段落样式，避免影响分页。
4. **XML 片段结构**
   - 每个段落必须是 `w:p > w:r > w:t` 的完整结构，行内换行使用 `w:br`。
   - 表格必须包含 `w:tblGrid` 与 `w:tcPr` 的 `w:gridSpan`/`w:vMerge`，否则表格宽度与合并会错位。
5. **校验与降级**
   - 片段必须通过 XML 解析与白名单过滤；失败页必须输出最小占位段落并记录日志，避免 docx 损坏。

## 3. XML 片段规范（Gemini 输出要求）

Gemini 返回内容必须严格为 WordprocessingML 片段，允许的顶级节点：

- `w:p`（段落）
- `w:tbl`（表格）
- `w:sdt`（内容控件，可选）
- `w:bookmarkStart`/`w:bookmarkEnd`（可选）

禁止输出：

- `w:document`、`w:body`、`w:sectPr`、`w:hdr`、`w:ftr`、`w:footnote`、`w:endnote` 等。

**图片占位符**规则（不保留原图）：

- 统一使用占位段落，例如：
  - 段落文本：`[IMAGE]` 或 `[IMAGE: 1]`
  - 可选添加专用样式（如 `ImagePlaceholder`）方便后处理或视觉区分。

## 4. 分页策略（严格分页）

为了确保每页落在固定位置：

- `FollowPdf` 模式：每页插入 SectionBreak(NextPage)，并按页写入 `SectPr.PgSz`。
- `A4` 模式：在每页 XML 片段尾部插入分页段落：
  ```xml
  <w:p>
    <w:r><w:br w:type="page"/></w:r>
  </w:p>
  ```
- 最后一页可不追加分页符（但建议统一插入，防止 Word 自动压缩）。

模板 `sectPr` 统一放在 `document.xml` 最末尾，仅保留一次，避免页眉/页脚配置干扰分页。

## 5. 模板 docx 结构与组装逻辑

### 5.1 模板要求

模板包至少包含：

- `word/document.xml`（可含空 `<w:body>`）
- `word/styles.xml`（统一样式）
- `word/numbering.xml`（如需要）
- `word/theme/theme1.xml`（可选）
- `_rels/.rels`、`word/_rels/document.xml.rels`

### 5.2 组装逻辑

1. 读取模板包。
2. 生成新的 `document.xml`：
   - `<w:body>` 内为所有页片段顺序拼接 + 页尾分页符。
   - 保留模板的 `w:sectPr`（统一页面大小、边距）。
3. 使用 docx4j 重新打包输出。

## 6. 表格处理策略

针对每页：

1. 若**程序表格解析更准确**：将解析结果直接生成 `w:tbl` 并插入。
2. 否则：依赖 Gemini 输出 `w:tbl`。

需要引入判断策略（可配置）：

- `table.strategy=auto|local|gemini`
- `auto` 模式：根据解析置信度或结构完整性决定。

## 7. Gemini 提示词规范（单页、无上下文）

**输入**：

- 单页渲染图（PNG/JPEG）
- 固定系统提示词（不带历史）

**输出**：

- 仅返回 XML 片段，不要包含任何解释或 markdown。

示例提示词（要点）：

- 识别页面所有文本与表格，生成 WordprocessingML 片段。
- 不要输出 `w:document`/`w:body`/`w:sectPr`。
- 保持视觉排版（段落对齐、缩进、列表、标题层级等）。
- 图片用 `[IMAGE]` 文本占位，不嵌入图片。
- 表格尽量使用 `w:tbl`，必要时合并单元格并设置网格。

### 7.1 推荐提示词模板（单页）

```
你是 WordprocessingML 排版引擎。请根据提供的单页扫描图生成 Word XML 片段。
要求：
1) 仅输出 XML 片段（允许顶级节点：w:p、w:tbl、w:sdt、w:bookmarkStart/End）
2) 不要输出 w:document / w:body / w:sectPr / 页眉页脚 / 批注 / 脚注
3) 逐行识别文字，保持段落、对齐、缩进、编号、表格结构尽量接近原图
4) 换行用 w:br；新段落用 w:p；表格必须包含 w:tblGrid 与合并单元格信息
5) 图片不输出，遇到图片用一个段落文本 [IMAGE] 代替
6) 不要添加解释、注释、markdown、代码围栏
```

### 7.2 XML 约束补充（影响版式的要点）

- `w:p` 内必须有 `w:r` 与 `w:t`；空段落用空 `w:t`。
- 多行文本优先用多个 `w:r` + `w:br`，避免将整页拼成单段。
- 表格必须包含：`w:tblPr`、`w:tblGrid`、`w:tr`、`w:tc`。
- 单元格合并：横向用 `w:gridSpan`，纵向用 `w:vMerge`。
- 需要对齐时使用 `w:jc`（left/center/right），不要依赖大量空格。
- 不生成图片/形状/绘图相关节点（如 `w:drawing`、`w:pict`）。

## 8. XML 校验与修复策略

1. **基础校验**：XML 可解析、命名空间完整、顶层节点为允许集合。
2. **过滤清理**：
   - 移除 `w:sectPr`、`w:hdr`、`w:ftr`、`w:comment` 等非主体元素。
3. **轻量修复**：
   - 去除非法控制字符、补齐裸露 `&`，必要时从响应中抽取可解析的 `w:p`/`w:tbl` 片段。
   - 将裸露的 `w:br`/`w:tab` 包裹进 `w:r`，避免 JAXB 解析失败。
4. **失败降级**：
   - 单页 XML 解析失败：先走 OCR 识别生成简化 XML；若仍失败再输出最小段落并记录日志。

## 9. 数据结构与存储调整

新增或调整的内部结构（示意）：

- `PageXml`：`pageIndex`、`xmlFragment`、`sourceType(gemini|local)`、`parseWarnings`
- `Job` 结构中保留每页 XML 的状态统计（成功页数、失败页数）

文件存储（建议）：

- `data/xml/{jobId}/{page}.xml`：保存每页 XML 片段，用于审计与复现。
- `data/outputs/{jobId}.docx`：最终 docx 输出。

## 10. 模块级改造建议

### 10.1 Gemini 模块

- 新增“生成 XML 片段”能力，与 OCR/表格识别共用同一客户端。
- 支持 **单页调用**、无上下文、可配置模型与超时。

### 10.2 处理流程模块

- `ProcessingService`：改为“渲染页 → Gemini 生成 XML → 校验 → 存储 → 拼装 docx”。
- 保留原有状态/日志输出，新增“XML 生成/校验/拼装”阶段状态。

### 10.3 docx 组装模块

- 新增 `XmlDocxAssembler`（或在现有 `DocxService` 中扩展）：
  - 读取模板 docx；
  - 合成 `document.xml`；
  - 追加分页符；
  - 打包输出。

### 10.4 表格解析模块

- 加入 `table.strategy` 判断逻辑：
  - `local`：全用本地解析；
  - `gemini`：全用 Gemini；
  - `auto`：根据置信度与结构完整度选择。

## 11. 配置项新增/调整

建议新增配置：

- `processing.xml.enabled=true`
- `processing.xml.templatePath=...`（模板 docx）
- `processing.xml.pageBreak=true`
- `processing.xml.pageSizeMode=FollowPdf|A4`
- `gemini.xmlPromptPath=...`
- `table.strategy=auto|local|gemini`
- `storage.xmlDir=...`

## 12. UI 与 API 变化

UI 与 API 接口可保持不变（仍输出 docx），但**日志与进度**需新增：

- `阶段：XML 生成`、`阶段：XML 校验`、`阶段：docx 拼装`。

若需要调试接口，可新增：

- `GET /api/v1/jobs/{id}/pages/{page}/xml`：查看单页 XML（仅内部使用）。

## 13. 测试与验收建议

最小验收集：

1. 纯文本页（段落/标题/列表）
2. 表格页（含合并单元格）
3. 扫描件 OCR 页
4. 图文混排页（图片占位符）

验收维度：

- 分页准确性（页数与断页位置）
- 表格结构正确性
- 文本识别完整性
- 文档可在 Word 打开且无损坏提示

## 14. 迁移与回退

建议保留旧链路的配置开关：

- `processing.mode=legacy|xml`

出现 Gemini 片段异常时，可切回 legacy 流程。
