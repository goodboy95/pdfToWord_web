# 10_Word 生成（docx4j 实现）

## 10.1 文档目的

本文档说明如何将《03_数据结构与IR规范》中的 `DocumentIr` 渲染为 `.docx`，重点覆盖：

* Java Docx 写入结构（docx4j）
* 页面尺寸：**强制 A4** 或 **跟随 PDF 页尺寸**
* 段落：尽量保持原文（换行、标题/正文样式）
* 表格：生成带边框表格，支持 **rowspan/colspan 合并单元格**
* 字体：中文/英文混排时的 EastAsia/Ascii 字体设置
* 分页：每 PDF 页对应 Word 分页
* 常见坑与建议的实现方式（owner 矩阵法）

> 本项目固定使用 docx4j 实现。

---

## 10.2 输入输出与整体策略

### 输入

* `DocumentIr doc`
* `DocxWriteOptions opt`

  * `pageSizeMode`：A4 / FollowPdf
  * `fontEastAsia`：默认“微软雅黑”（或宋体）
  * `fontAscii`：默认“Calibri”
  * `defaultFontSizeHalfPoints`：如 21（10.5pt）或 24（12pt）
  * `margins`：默认页边距（可配置）
  * `keepPageBreakPerPdfPage`：true（固定）

### 输出

* `.docx`（Word 文档）

### 总体策略（符合需求“像原文一样”）

1. **分页优先**：每页处理完插入 PageBreak（或 SectionBreak，见下文）
2. **结构优先**：表格结构与合并单元格优先于细节样式
3. **文字尽量原样**：保持段落与段内换行（`\n`）
4. 页面尺寸按用户选项决定（A4 或跟随 PDF）

---

## 10.3 Docx 文档骨架

### 10.3.1 最小骨架（概念）

* `Document`
  * `Body`
    * `Paragraph` / `Table` / `Paragraph(PageBreak)`
    * `SectionProperties`（页尺寸/页边距/页眉页脚等）

### 10.3.2 SectionProperties 放置位置

Word 的页面大小和边距由 `SectionProperties` 控制，通常放在 body 最后一个元素里。

**两种模式：**

* **全局一致页面大小**（强制 A4）：仅需要一个 SectionProperties（结尾）
* **按页变化大小**（跟随 PDF 页）：需要 **每页一个 section**（用 SectionBreak），否则无法每页不同 PageSize

> 若选择“跟随 PDF 页一致”，建议统一按“每页一个 section”，实现更简单、结果更稳定。

---

## 10.4 页面尺寸与边距

### 10.4.1 单位换算（核心）

Word 页面大小单位为 **twips**（1/20 point；1 inch = 1440 twips）。

PDF 渲染得到的是像素，需要映射到 Word 页面尺寸：

* `inches = pixels / dpi`
* `twips = inches * 1440 = pixels * 1440 / dpi`

因此：

* `pageWidthTwips = round(widthPx * 1440.0 / dpi)`
* `pageHeightTwips = round(heightPx * 1440.0 / dpi)`

> 建议使用**裁切后的页图尺寸**进行换算，使输出页面与裁切后的内容一致。

### 10.4.2 A4 模式

A4：8.27" × 11.69"（约 595×842 pt）

twips：

* 宽：`8.27 * 1440 ≈ 11906`
* 高：`11.69 * 1440 ≈ 16838`

### 10.4.3 FollowPdf 模式

按上面的像素→twips换算，并考虑方向：

* 若宽 > 高，视为横向页面

---

## 10.5 段落写入（Paragraph Rendering）

### 10.5.1 IR → 段落映射

对 `ParagraphBlockIr`：

* `role=title` → 使用标题样式（如 Heading1）
* `role=body` → Normal（或自定义 Body 样式）

### 10.5.2 段内换行实现

Word 的段内换行是 `Break`：

* 将 text 按 `\n` 分割
* 每段片段写一个 Run；片段之间插入换行

### 10.5.3 样式与字体设置（中文/英文混排关键）

必须设置：

* `RunFonts` 的 `Ascii` 与 `EastAsia`
* 字号（HalfPoints）

建议做法：

* 通过样式统一控制字体/字号
* 段落仅引用 styleId

---

## 10.6 表格写入（Table Rendering）

### 10.6.1 表格基本构建

对 `TableBlockIr`：

* 列数：`nCols`
* 行数：`rows.length`

docx4j 结构（概念）：

* `Tbl`
  * `Tr`
    * `Tc`

### 10.6.2 表格边框（满足“只要有线就行”）

* 设置表格与单元格边框为单线即可

### 10.6.3 合并单元格（rowspan/colspan）

建议使用“owner 矩阵法”：

1. 根据 `rows/cells` 生成 `owner[r][c]`（主单元格坐标）
2. 按行列遍历写表格：

   * 若该格是主单元格 → 写入内容
   * 若该格被合并覆盖 → 设置 vMerge/ gridSpan

在 docx4j 中：

* 横向合并：`TcPr.GridSpan`
* 纵向合并：`TcPr.VMerge`（`restart` / `continue`）

> 合并顺序非常关键，建议先构建 owner 矩阵再写入。

---

## 10.7 分页与分节

### 10.7.1 PageBreak

* 每页写完后插入 PageBreak

### 10.7.2 SectionBreak（FollowPdf）

* 若选择 FollowPdf 且每页尺寸可能不同：

  * 每页末尾插入 SectionBreak
  * 设置该 section 的 PageSize 与 PageMargin

---

## 10.8 常见问题与建议

* 表格合并错位：优先检查 owner 矩阵构造与 rowspan/colspan 合法性
* 页面尺寸异常：检查 DPI 换算与裁切后的尺寸输入
* 中文乱码：确认 EastAsia 字体设置
