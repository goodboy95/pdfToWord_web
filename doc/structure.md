# 项目结构说明

> 仅记录开发者实际编写的代码文件与目录（不包含 node_modules、target 等构建产物）。

- `backend/` Spring Boot 后端服务
  - `backend/pom.xml` Maven 依赖与构建配置
  - `backend/mvnw` Maven Wrapper 启动脚本
  - `backend/.mvn/wrapper/maven-wrapper.jar` Maven Wrapper 可执行包
  - `backend/.mvn/wrapper/maven-wrapper.properties` Maven Wrapper 配置
  - `backend/src/main/java/com/seekerhut/pdf2word/` Java 业务代码
    - `backend/src/main/java/com/seekerhut/pdf2word/Pdf2WordApplication.java` 应用入口
    - `backend/src/main/java/com/seekerhut/pdf2word/config/` 配置与过滤器
      - `backend/src/main/java/com/seekerhut/pdf2word/config/AuthFilter.java` 简单鉴权过滤器
      - `backend/src/main/java/com/seekerhut/pdf2word/config/GeminiConfigLoader.java` Gemini 配置文件加载器
      - `backend/src/main/java/com/seekerhut/pdf2word/config/Pdf2WordProperties.java` 配置属性映射
    - `backend/src/main/java/com/seekerhut/pdf2word/controller/` API 控制器
      - `backend/src/main/java/com/seekerhut/pdf2word/controller/AuthController.java` 登录接口
      - `backend/src/main/java/com/seekerhut/pdf2word/controller/JobController.java` 任务管理接口
      - `backend/src/main/java/com/seekerhut/pdf2word/controller/SystemController.java` 健康检查接口
    - `backend/src/main/java/com/seekerhut/pdf2word/dto/` DTO 数据结构
      - `backend/src/main/java/com/seekerhut/pdf2word/dto/ApiResponse.java` 统一响应体
      - `backend/src/main/java/com/seekerhut/pdf2word/dto/LoginRequest.java` 登录请求
      - `backend/src/main/java/com/seekerhut/pdf2word/dto/LoginResponse.java` 登录响应
      - `backend/src/main/java/com/seekerhut/pdf2word/dto/PagedResult.java` 列表分页结构
      - `backend/src/main/java/com/seekerhut/pdf2word/dto/PreviewPage.java` 预览页信息
    - `backend/src/main/java/com/seekerhut/pdf2word/exception/` 异常与统一处理
      - `backend/src/main/java/com/seekerhut/pdf2word/exception/ApiException.java` 业务异常
      - `backend/src/main/java/com/seekerhut/pdf2word/exception/GlobalExceptionHandler.java` 全局异常处理
    - `backend/src/main/java/com/seekerhut/pdf2word/model/` 任务与 OCR 模型
      - `backend/src/main/java/com/seekerhut/pdf2word/model/Job.java` 任务实体
      - `backend/src/main/java/com/seekerhut/pdf2word/model/JobStatus.java` 任务状态枚举
      - `backend/src/main/java/com/seekerhut/pdf2word/model/OcrElement.java` OCR 元素结构
      - `backend/src/main/java/com/seekerhut/pdf2word/model/OcrPage.java` OCR 页结构
    - `backend/src/main/java/com/seekerhut/pdf2word/service/` 核心业务服务
      - `backend/src/main/java/com/seekerhut/pdf2word/service/AuthService.java` 登录逻辑
      - `backend/src/main/java/com/seekerhut/pdf2word/service/DocxPage.java` 单页 XML 与页面尺寸封装
      - `backend/src/main/java/com/seekerhut/pdf2word/service/DocxService.java` docx4j 组装 XML 片段生成 docx
      - `backend/src/main/java/com/seekerhut/pdf2word/service/GeminiClient.java` Gemini API 客户端
      - `backend/src/main/java/com/seekerhut/pdf2word/service/GeminiOcrService.java` OCR 与表格结构识别
      - `backend/src/main/java/com/seekerhut/pdf2word/service/GeminiXmlService.java` Gemini 单页 XML 片段生成
      - `backend/src/main/java/com/seekerhut/pdf2word/service/JobLogService.java` 任务日志读写
      - `backend/src/main/java/com/seekerhut/pdf2word/service/JobQueueService.java` 单线程队列
      - `backend/src/main/java/com/seekerhut/pdf2word/service/JobService.java` 任务管理
      - `backend/src/main/java/com/seekerhut/pdf2word/service/JobStore.java` 任务元数据持久化
      - `backend/src/main/java/com/seekerhut/pdf2word/service/PdfService.java` PDF 渲染/文本提取
      - `backend/src/main/java/com/seekerhut/pdf2word/service/ProcessingService.java` 任务处理主流程（XML 生成失败时 OCR/文本降级）
      - `backend/src/main/java/com/seekerhut/pdf2word/service/SseService.java` SSE 推送服务
      - `backend/src/main/java/com/seekerhut/pdf2word/service/StorageService.java` 磁盘存储管理
      - `backend/src/main/java/com/seekerhut/pdf2word/service/XmlFragment.java` Word XML 片段结构
      - `backend/src/main/java/com/seekerhut/pdf2word/service/XmlFragmentService.java` XML 片段清洗、抽取与 OCR/XML 构造
    - `backend/src/main/java/com/seekerhut/pdf2word/util/PageRangeParser.java` 页码范围解析
  - `backend/src/main/resources/application.yml` 后端配置文件
  - `backend/src/test/java/com/seekerhut/pdf2word/` 单元测试
    - `backend/src/test/java/com/seekerhut/pdf2word/GeminiConfigLoaderTest.java` 配置加载测试
    - `backend/src/test/java/com/seekerhut/pdf2word/PageRangeParserTest.java` 页码解析测试
    - `backend/src/test/java/com/seekerhut/pdf2word/service/` 服务层测试
      - `backend/src/test/java/com/seekerhut/pdf2word/service/GeminiOcrServiceTest.java` OCR 回退逻辑测试
      - `backend/src/test/java/com/seekerhut/pdf2word/service/DocxServiceTest.java` docx 组装分页与尺寸测试
      - `backend/src/test/java/com/seekerhut/pdf2word/service/JobLogServiceTest.java` 任务日志读写测试
      - `backend/src/test/java/com/seekerhut/pdf2word/service/XmlFragmentServiceTest.java` XML 片段解析测试

- `frontend/` 前端页面（Vite 构建）
  - `frontend/index.html` 页面入口
  - `frontend/package.json` 前端依赖与构建脚本
  - `frontend/vite.config.js` Vite 配置
  - `frontend/src/main.js` 业务逻辑与 API 调用
  - `frontend/src/style.css` 页面样式

- `nginx/` Nginx 配置
  - `nginx/nginx.conf` 前端静态服务与 API 反向代理

- `doc/` 研发与测试文档
  - `doc/structure.md` 当前文件
  - `doc/api/` 接口说明文档
  - `doc/modules/` 模块说明文档
  - `doc/test/` 测试相关文档
  - `doc/issues.md` 无法在本机直接解决的问题与处理建议

- `dev-doc/` 原始需求与方案文档（更新后的开发文档）
  - `dev-doc/13_基于Gemini生成WordXML改造说明.md` 基于 Gemini 逐页生成 Word XML 并组装 docx 的改造说明

- `data/` 本地存储目录（运行时生成）
  - `data/uploads/` 上传 PDF
  - `data/outputs/` 输出 docx
  - `data/previews/` 预览图片
  - `data/jobs/` 任务元数据 JSON
  - `data/logs/` 任务日志
  - `data/xml/` Gemini 生成的 XML 片段

- `docker-compose.yml` 本地容器编排
- `build.sh` 编译、测试、部署脚本
- `gemini.txt` Gemini API 配置
- `test1.pdf` 测试 PDF
