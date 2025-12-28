# 08_AI 集成与提示词（OpenAI 兼容）

## 8.1 文档目的

本文档定义 AI（OpenAI 兼容接口）在本项目中的集成方式、调用协议与提示词（Prompt）规范，目标是：

* 将 Gemini 用作**OCR/文本识别引擎**，而不是版面结构推断引擎
* 让返回结果 **严格为 JSON**，便于校验、重试、降级
* 支持两类核心能力：

  1. 表格文字回填（给定单元格 bbox → 返回每个 cell 的 text）
  2. 正文段落识别（遮罩表格后整页 → paragraphs）

> 重要原则：
> **表格结构由 OpenCV 推断**（rowspan/colspan），Gemini 只识别文字并回填；这样对合并单元格场景稳定性最高。

---

## 8.2 集成概览

### 8.2.1 两类调用（必须实现）

* **T1：TableCell OCR（表格文字回填）**

  * 输入：表格裁剪图 + 单元格列表（id + bbox）
  * 输出：每个 id 的 text
  * 调用频率：每张表格 1 次（推荐），而不是每个单元格 1 次

* **T2：Page Text OCR（正文段落识别）**

  * 输入：遮罩掉表格区域后的整页图片
  * 输出：段落列表（role + text）
  * 调用频率：每页 1 次

### 8.2.2 不在本项目中使用 Gemini 做的事情

* 不让 Gemini 识别表格行列结构、合并单元格关系
* 不让 Gemini 输出 HTML/Markdown/富文本
* 不让 Gemini 进行“纠错补全式创作”（必须强调**照抄**）

---

## 8.3 AI Client 设计（架构与接口）

### 8.3.1 关键能力要求

* 统一封装 HTTP 客户端（Spring `WebClient` 或 `OkHttp`）
* 支持超时、重试、并发限流（Semaphore）
* 使用 OpenAI 兼容 `chat/completions` 接口，需提供 Base URL 与 Model
* 支持图片编码（PNG/JPEG Base64 → `image_url` data URL）
* 严格 JSON 输出：失败则触发重试（使用更强约束 prompt）
* 输出内容做基础过滤（移除控制字符等）

### 8.3.2 推荐接口（语言无关）

```java
public interface GeminiClient {
    TableCellOcrResult recognizeTableCells(
        BufferedImage tableImage,
        List<CellBoxForOcr> cells);

    PageTextOcrResult recognizePageParagraphs(
        BufferedImage pageImageMasked);
}
```

数据结构建议：

```java
public record CellBoxForOcr(String id, int x, int y, int w, int h) {}

public record TableCellOcrResult(Map<String, String> textById, String rawJson) {}

public record ParagraphDto(String role, String text) {}

public record PageTextOcrResult(List<ParagraphDto> paragraphs, String rawJson) {}
```

---

## 8.4 调用策略：并发、超时、重试

### 8.4.1 并发限制（推荐默认）

* 全局 Gemini 并发：**2**（可配置 1/2/4）
* 因为每页通常 1 次正文 + 若干表格，限制并发可以降低超时/限流风险

### 8.4.2 超时建议

* 表格 OCR：60–120 秒（视表格大小与网络）
* 正文 OCR：60–120 秒（视页图大小）

### 8.4.3 重试策略（必须）

仅在“可恢复错误”重试 1 次（可配置）：

* 网络超时、HTTP 429/5xx
* 返回不是合法 JSON
* JSON 合法但 schema 不合法（缺字段/类型错误）
* 表格 OCR 结果缺失大量 id（例如缺失率 > 20%）

---

## 8.5 Prompt 规范（摘要）

### 8.5.1 输出强约束

* 必须输出 JSON
* 不得输出额外解释或 Markdown
* 明确字段名与类型

### 8.5.2 T1：表格文字回填（示意）

输入：表格图片 + cells 列表（id + bbox）

输出 JSON：

```json
{
  "cells": [
    {"id": "p1_t0_r0_c0", "text": "字段1"},
    {"id": "p1_t0_r0_c1", "text": "字段2"}
  ]
}
```

### 8.5.3 T2：正文段落识别（示意）

输出 JSON：

```json
{
  "paragraphs": [
    {"role": "title", "text": "标题"},
    {"role": "body", "text": "正文第一段"}
  ]
}
```

---

## 8.6 基础校验与清洗

* JSON 解析失败 → 重试
* 缺失字段/类型错误 → 重试
* 文本中不可见控制字符过滤
* `U+FFFD` 比例过高 → 触发降级或重试

---

## 8.7 Prompt 版本管理与回滚（建议）

### 8.7.1 版本标识

* 为每次提示词变更维护 `promptVersion`（例如 `T1_v3`, `T2_v5`）
* 在日志与诊断包中记录 `promptVersion`

### 8.7.2 管理策略

* 提示词模板存放于独立文件（如 `prompts/t1_table.json`, `prompts/t2_page.json`）
* 通过配置指定默认版本，避免硬编码

### 8.7.3 回滚策略

* 当识别质量明显下降时，可快速切回上一个稳定版本
* 回滚仅影响后续任务，不影响已完成任务
