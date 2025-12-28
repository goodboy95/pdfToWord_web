# A3_示例输入输出与样例JSON

> 本附录提供“从用户输入 → 任务参数快照 → 中间产物（IR/表格结构/请求与响应 JSON）→ 输出 docx”的端到端示例。  
> 目的：  
> - 便于开发联调（各模块按同一 JSON 协议对接）  
> - 便于测试回归（用固定样例对比 IR 快照）  
> - 便于诊断包复现问题（定位是表格结构还是 Gemini OCR）  
>
> 注意：示例内容为虚构文本，不代表真实业务数据。

---

## A3.1 示例 1：典型任务（含页码范围、去页眉页脚、跟随 PDF）

### A3.1.1 用户输入（Web UI）
- 上传 PDF：`report_scan.pdf`
- 页码范围：`1,3,5-10`
- 去页眉页脚：`RemoveBoth`
- 页眉裁切：`6%`
- 页脚裁切：`6%`
- 页面尺寸：`FollowPdf`
- DPI：`300`
- deskew：开启

### A3.1.2 任务参数快照（meta.json / DocumentMeta.options）
```json
{
  "jobId": "20251227_001",
  "sourcePdfPath": "/data/pdf2word/uploads/job_20251227_001.pdf",
  "generatedAtUtc": "2025-12-27T03:00:00Z",
  "options": {
    "dpi": 300,
    "pageRange": "1,3,5-10",
    "headerFooterMode": "RemoveBoth",
    "headerPercent": 0.06,
    "footerPercent": 0.06,
    "pageSizeMode": "FollowPdf",
    "enableDeskew": true
  },
  "output": {
    "outputDirectory": "/data/pdf2word/outputs",
    "outputDocxPath": "/data/pdf2word/outputs/job_20251227_001.docx"
  }
}
```

### A3.1.3 解析后的页码列表（内部）

```json
{
  "totalPages": 12,
  "selectedPages": [1,3,5,6,7,8,9,10],
  "warnings": []
}
```

---

## A3.2 示例 2：表格检测输出（table_detect.json）

> 每页可能有 0..N 个表格 bbox。此文件用于诊断包与预览叠加。

```json
{
  "pageNumber": 1,
  "pageSizePx": {"w": 2480, "h": 3088},
  "tables": [
    {
      "tableIndex": 0,
      "bboxInPage": {"x": 120, "y": 480, "w": 2240, "h": 900},
      "structureMeta": {"engine": "OpenCV", "lineScore": 0.82}
    }
  ]
}
```

---

## A3.3 示例 3：表格网格与单元格结构输出（p001_t00_grid.json）

> 该文件对应《07》的输出，用于 owner 校验与 Gemini 回填。
> 坐标 `bboxInTable` 基于表格裁剪图（左上为 0,0）。

```json
{
  "pageNumber": 1,
  "tableIndex": 0,
  "tableSizePx": {"w": 2240, "h": 900},
  "bboxInPage": {"x": 120, "y": 480, "w": 2240, "h": 900},
  "nCols": 4,
  "nRows": 3,
  "colLinesX": [0, 560, 1120, 1680, 2239],
  "rowLinesY": [0, 260, 560, 899],
  "cells": [
    {"id":"p1_t0_r0_c0","row":0,"col":0,"rowspan":1,"colspan":1,"bboxInTable":{"x":0,"y":0,"w":560,"h":260}},
    {"id":"p1_t0_r0_c1","row":0,"col":1,"rowspan":1,"colspan":1,"bboxInTable":{"x":560,"y":0,"w":560,"h":260}},
    {"id":"p1_t0_r0_c2","row":0,"col":2,"rowspan":1,"colspan":1,"bboxInTable":{"x":1120,"y":0,"w":560,"h":260}},
    {"id":"p1_t0_r0_c3","row":0,"col":3,"rowspan":1,"colspan":1,"bboxInTable":{"x":1680,"y":0,"w":559,"h":260}},

    {"id":"p1_t0_r1_c0","row":1,"col":0,"rowspan":2,"colspan":1,"bboxInTable":{"x":0,"y":260,"w":560,"h":639}},
    {"id":"p1_t0_r1_c1","row":1,"col":1,"rowspan":1,"colspan":3,"bboxInTable":{"x":560,"y":260,"w":1679,"h":300}},

    {"id":"p1_t0_r2_c1","row":2,"col":1,"rowspan":1,"colspan":1,"bboxInTable":{"x":560,"y":560,"w":560,"h":339}},
    {"id":"p1_t0_r2_c2","row":2,"col":2,"rowspan":1,"colspan":1,"bboxInTable":{"x":1120,"y":560,"w":560,"h":339}},
    {"id":"p1_t0_r2_c3","row":2,"col":3,"rowspan":1,"colspan":1,"bboxInTable":{"x":1680,"y":560,"w":559,"h":339}}
  ],
  "validation": {
    "ownerMatrixOk": true,
    "conflicts": []
  }
}
```

---

## A3.4 示例 4：任务状态查询（Web API）

```json
{
  "jobId": "20251227_001",
  "status": "Running",
  "progress": {"donePages": 3, "totalPages": 12, "stage": "GeminiPageOcr"},
  "createdAt": "2025-12-27T03:00:00Z",
  "updatedAt": "2025-12-27T03:02:12Z"
}
```

---

## A3.5 示例 5：列表分页与错误响应

### A3.5.1 任务列表分页

```json
{
  "page": 1,
  "pageSize": 20,
  "total": 3,
  "items": [
    { "jobId": "20251227_001", "status": "Succeeded", "createdAt": "2025-12-27T03:00:00Z" }
  ]
}
```

### A3.5.2 统一错误响应

```json
{
  "success": false,
  "error": {
    "code": "E_AUTH_INVALID_PASSWORD",
    "message": "密码错误",
    "stage": "Auth",
    "detail": "optional-debug-message"
  }
}
```
