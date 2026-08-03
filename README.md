# CareerCompanion · 研途伴侣

一个面向求职者、招聘企业与平台运营人员的开源智能招聘平台。CareerCompanion 将职位发现、简历管理、投递跟踪、面试协同、即时沟通、招聘社区与 AI 求职助手整合在同一套应用中，并通过统一身份、权限和数据边界保护不同角色的业务数据。

项目采用前后端分离的 Monorepo 结构，可在本地完整运行，适合学习现代招聘系统的领域建模、Spring Boot 多模块工程、Vue 3 应用、RAG 知识检索、Agent 工具调用与 MCP 协议集成。

## 核心能力

### 求职者

- 维护个人资料、多份简历、默认简历与简历预览。
- 搜索和收藏职位、关注企业、提交简历并查看完整投递时间线。
- 管理面试安排、通知、求职计划、笔记、提醒与复盘。
- 与招聘企业私聊，参与社区内容创作、评论、点赞和收藏。
- 使用 NaNa AI 助手进行职位匹配、简历诊断和知识问答。

### 招聘企业

- 维护企业资料并提交平台审核。
- 创建、修改、提交、下线和续期职位。
- 管理候选人投递状态、安排面试并发送业务通知。
- 通过实时聊天与候选人沟通，并在仪表盘查看招聘统计。

### 平台管理

- 审核企业与职位，管理用户、账号状态和系统公告。
- 查看脱敏操作日志，配置 AI 模型与知识库访问范围。
- 上传和索引知识文档，观察检索通道、引用与处理任务。

### AI、RAG 与 Agent

- NaNa 支持流式对话、会话记忆、意图理解、结构化规划、工具调用、失败重规划和过程追踪。
- 内置职位搜索、简历画像、简历诊断和知识检索等受控工具。
- 支持 PDF、Word、Markdown 和纯文本解析、分块、向量化与版本化索引。
- 使用精确匹配、MySQL FULLTEXT、Milvus 向量检索、加权融合和模型重排构建混合检索链路。
- 提供带来源引用的知识回答，并按求职者、企业和管理员实施知识库访问控制。
- 实现 Streamable HTTP / JSON-RPC MCP 服务，可将招聘能力暴露为受鉴权的工具和资源。

## 技术栈

| 层级 | 技术 |
| --- | --- |
| Web 前端 | Vue 3、TypeScript、Vite、Vue Router、Element Plus、Axios、Vitest |
| 业务后端 | Java 17、Spring Boot 3、MyBatis-Plus、Spring Security、WebSocket/STOMP |
| 数据与缓存 | MySQL 8、Flyway、Redis、Caffeine |
| AI 基础设施 | 阿里百炼、火山方舟、OpenAI 兼容接口、SSE |
| RAG | Apache Tika、MySQL FULLTEXT、Milvus、Embedding、Rerank |
| Agent 与集成 | Tool Registry、JSON Schema、MCP Streamable HTTP |

## 系统结构

```text
Browser / Vue 3
      │ HTTP · SSE · WebSocket
      ▼
Spring Boot Application
      ├─ recruitment   招聘领域、身份、权限与运营能力
      ├─ rag           NaNa Agent、知识处理与混合检索
      ├─ mcp-server    MCP 工具、资源与协议入口
      ├─ infra-ai      多模型客户端、重试与并发控制
      └─ framework     JWT、异常处理、审计与通用基础设施
             │
             ├─ MySQL / Flyway
             ├─ Redis / Caffeine
             └─ Milvus / AI Providers
```

仓库目录：

```text
CareerCompanion-Unified/
├─ backend/       Spring Boot 多模块后端
├─ frontend/      Vue 3 + TypeScript 前端
├─ database/      Flyway 迁移、回滚、演示数据与约束校验
└─ scripts/       本地启动、停止、检查与数据库初始化脚本
```

## 快速开始

### 环境要求

- Windows PowerShell 5.1 或 PowerShell 7
- JDK 17
- Node.js 20.19 或更高版本、npm
- MySQL 8.x（完整业务模式需要）
- Redis 6.x 或更高版本（完整业务模式需要）
- Milvus 2.x（知识库向量检索需要）
- 可选：阿里百炼或火山方舟 API Key（AI、Embedding 与 RAG 回答需要）

### 1. 获取代码

```powershell
git clone git@github.com:lyc1uckYoo/career-companion.git
Set-Location career-companion
```

### 2. 最小启动

默认 `foundation` Profile 不连接 MySQL，可用于验证前后端构建、启动和健康检查：

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-local.ps1
```

启动成功后访问：

- Web：<http://127.0.0.1:5173/>
- 后端健康检查：<http://127.0.0.1:8080/api/health>

检查或停止本地进程：

```powershell
.\scripts\check-local.ps1
.\scripts\stop-local.ps1
```

### 3. 启动完整业务模式

先在当前 PowerShell 会话设置本地环境变量。示例文件 [`.env.example`](.env.example) 只用于说明变量；启动脚本不会自动加载 `.env` 文件。

```powershell
$env:SPRING_PROFILES_ACTIVE = 'identity'
$env:CAREERCOMPANION_DB_URL = 'jdbc:mysql://127.0.0.1:3306/career_companion_unified?serverTimezone=Asia/Shanghai&useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true'
$env:CAREERCOMPANION_DB_ADMIN_USERNAME = '<MySQL 管理员账号>'
$env:CAREERCOMPANION_DB_ADMIN_PASSWORD = '<MySQL 管理员密码>'
$env:CAREERCOMPANION_DB_USERNAME = '<应用专用账号>'
$env:CAREERCOMPANION_DB_PASSWORD = '<应用专用密码>'
$env:CAREERCOMPANION_JWT_SECRET = '<至少 32 字节的随机密钥>'
$env:CAREERCOMPANION_VERIFICATION_SECRET = '<至少 32 字节的随机 HMAC 密钥>'
$env:CAREERCOMPANION_REDIS_HOST = '127.0.0.1'
$env:CAREERCOMPANION_REDIS_PORT = '6379'
```

初始化数据库账号、Schema 和 Flyway 迁移，然后启动应用：

```powershell
.\scripts\initialize-local-database.ps1
.\scripts\start-local.ps1
```

需要 AI 与知识检索时，再按 `.env.example` 设置模型、Embedding 和 Milvus 参数。所有真实密钥必须只保存在本机环境或未跟踪的本地配置中。

## 本地开发

### 前端

```powershell
Set-Location frontend
npm ci
npm run dev
npm run test -- --run
npm run lint
npm run build
```

### 后端

```powershell
.\mvnw.cmd -f backend\pom.xml test
.\mvnw.cmd -f backend\pom.xml package
```

按模块运行测试：

```powershell
.\mvnw.cmd -f backend\pom.xml -pl recruitment test
.\mvnw.cmd -f backend\pom.xml -pl rag -am test
```

真实 MySQL、Redis、Milvus 或模型测试需要显式提供隔离环境与对应凭据；普通单元测试不会要求提交任何本地秘密。

## 配置与安全

- 不要提交 `.env`、`.env.local`、API Key、Token、密码、私钥、数据库导出、日志或用户上传文件。
- 根目录 `.gitignore` 已排除本地配置、依赖、构建产物、运行数据、评估结果和 IDE 文件。
- `.env.example` 与 `frontend/.env.example` 只能包含占位符或公开默认值。
- 后端使用服务端 JWT/RBAC、实时账号状态复核、资源所有权校验和知识库角色访问控制。
- AI 模型密钥可由环境变量提供；通过管理端保存时由服务端加密，不会返回明文。
- MCP 默认要求 Bearer Token；不要在公开环境中启用未鉴权访问。
- 演示数据中的公开测试口令仅用于本地开发，禁止复用于真实账号。

如发现安全问题，请不要在公开 Issue 中披露可利用细节；请通过仓库维护者提供的私密联系方式报告。

## 参与贡献

欢迎通过 Issue 提交问题、需求建议或设计讨论，也欢迎提交 Pull Request。贡献前请遵循以下原则：

1. 保持求职者、企业和管理员之间的数据与权限边界。
2. 数据结构变更必须使用新的 Flyway 迁移，不修改已发布迁移。
3. 功能变更应包含与风险相匹配的测试。
4. 不在代码、测试、日志、截图或提交历史中包含真实敏感信息。
5. 保持后端模块依赖方向与前端统一 Vue 3 技术栈。

## 开源许可

CareerCompanion 基于 [MIT License](LICENSE) 开源。你可以在遵守许可证的前提下使用、复制、修改和分发本项目。
