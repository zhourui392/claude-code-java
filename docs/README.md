# Claude Code Java - Design Documents

## Project Overview

将 Anthropic Claude Code CLI 工具的核心功能从 TypeScript/Bun 完整翻译为 Java 21+ 实现，采用 TDD 方式开发。

## Document Index

| # | Document | Module | Description |
|---|----------|--------|-------------|
| 00 | [Overall Design](00-overall-design.md) | All | 总体架构、技术栈、模块依赖、开发计划 |
| 01 | [Core Model](01-core-model.md) | claude-core | 消息类型、工具接口、权限类型、值对象 |
| 02 | [Config System](02-config-system.md) | claude-config | 多层级配置加载、合并、Settings 结构 |
| 03 | [API Client](03-api-client.md) | claude-api | 多 Provider API、SSE 流式处理、重试策略 |
| 04 | [Permissions & Security](04-permissions-security.md) | claude-permissions | 权限引擎、Bash 解析器、Hook 系统 |
| 05 | [Tools System](05-tools-system.md) | claude-tools | 20+ 工具实现、工具注册、工具池 |
| 06 | [Context Building](06-context-building.md) | claude-context | 系统提示构建、CLAUDE.md 发现、Git 上下文 |
| 07 | [Session Management](07-session-management.md) | claude-session | 会话状态、JSONL 持久化、成本追踪 |
| 08 | [Query Engine](08-query-engine.md) | claude-query | 查询循环、工具编排、会话压缩 |
| 09 | [MCP Integration](09-mcp-integration.md) | claude-mcp | MCP 连接、Transport、工具适配 |
| 10 | [CLI Entry](10-cli-entry.md) | claude-cli | Picocli CLI、REPL、斜杠命令、管道模式 |
| 11 | [UI Abstraction](11-ui-abstraction.md) | claude-ui-api | UI SPI 接口、渲染/权限/输入抽象 |

## Development Phases

```
Phase 1  [Week 1]      claude-core         核心模型 (Message, Tool, Permission types)
Phase 2  [Week 1-2]    claude-config        配置系统 (多源加载, 合并, 验证)
Phase 3  [Week 2-3]    claude-api           API 客户端 (流式, 重试, 多 Provider)
Phase 4  [Week 3-4]    claude-permissions   权限引擎 (Bash 解析, Hook, 规则匹配)
Phase 5  [Week 4-6]    claude-tools         工具实现 (20+ 工具)
Phase 6  [Week 5-6]    claude-context       上下文构建 (CLAUDE.md, Git, 提示词)
Phase 7  [Week 6-7]    claude-session       会话管理 (JSONL, 状态, 成本)
Phase 8  [Week 7-8]    claude-query         查询引擎 (循环, 压缩, 工具编排)
Phase 9  [Week 8-9]    claude-mcp           MCP 集成 (连接, Transport, 适配)
Phase 10 [Week 9-10]   claude-cli           CLI 入口 (REPL, 命令, 管道)
Phase 11 [Week 10-11]  Integration Testing  集成测试 (端到端, 兼容性)
Phase 12 [Week 11-12]  claude-ui-api        UI SPI (JLine, Headless)
```

## TDD Workflow

每个模块遵循 Red → Green → Refactor 循环：

1. **契约优先**: 定义接口和类型
2. **测试优先**: 编写测试用例 (Unit + Contract + Integration)
3. **实现代码**: 使测试通过
4. **重构**: 优化代码质量
5. **验证**: 兼容性和性能测试

## Test Categories

| Category | Purpose | Coverage |
|----------|---------|----------|
| Unit Tests | 单个类/方法 | 90%+ |
| Contract Tests | 接口行为 | 100% |
| Integration Tests | 模块间交互 | 80%+ |
| Compatibility Tests | 与 TS 版格式兼容 | 核心格式 |
| E2E Tests | 完整查询流程 | 关键路径 |

## Key Design Principles

1. **Sealed Interfaces** — 消息、权限、事件类型使用 sealed interface，编译时穷举
2. **Record Types** — 不可变数据使用 record
3. **Virtual Threads** — 工具并行执行、MCP 多连接
4. **SPI Pattern** — UI 层通过 ServiceLoader 解耦
5. **构造函数注入** — 轻量 DI，无框架依赖
6. **TS 格式兼容** — JSON/JSONL 格式与 TypeScript 版本兼容
