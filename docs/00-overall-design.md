# Claude Code Java - Overall Design Document

## 1. Project Overview

### 1.1 Goal
将 Anthropic Claude Code CLI 工具的核心功能从 TypeScript/Bun 完整翻译为 Java 实现，保留所有核心能力，采用 TDD 方式开发。

### 1.2 Scope
**包含的核心功能：**
- API 客户端（多 Provider 支持：Anthropic/Bedrock/Vertex）
- 流式响应处理（SSE）
- 查询循环（query loop）与查询引擎（QueryEngine）
- 完整工具系统（20+ 核心工具）
- 权限与安全系统（含 Bash 命令验证）
- MCP（Model Context Protocol）集成
- 会话管理与持久化
- Hook 系统（Pre/Post 工具钩子）
- 配置系统（多层级配置合并）
- 上下文构建（系统提示词、CLAUDE.md 发现）
- 会话压缩（Compact）
- 成本追踪
- CLI 命令解析
- 斜杠命令系统

**不包含（另行实现）：**
- React/Ink 终端 UI（由 UI 层独立实现）
- Feature flag 系统（简化为配置开关）
- 分析/遥测（Telemetry）
- 插件市场

### 1.3 Technology Stack

| Layer | Technology | Reason |
|-------|-----------|--------|
| **Language** | Java 21+ | Virtual threads, record types, sealed interfaces, pattern matching |
| **Build** | Gradle (Kotlin DSL) | 灵活的多模块构建 |
| **CLI Framework** | Picocli | 成熟的 CLI 解析，支持子命令、自动补全 |
| **HTTP Client** | Java HttpClient (JDK 21) | 内置 SSE 支持，无额外依赖 |
| **API SDK** | anthropic-sdk-java (官方) | 官方维护，类型安全 |
| **MCP SDK** | modelcontextprotocol/java-sdk (官方) | 官方 MCP Java 实现 |
| **JSON** | Jackson 2.17+ | 高性能 JSON 处理 |
| **Schema Validation** | JSON Schema Validator (networknt) | 工具输入验证 |
| **Git** | JGit | 纯 Java Git 实现 |
| **Testing** | JUnit 5 + Mockito + AssertJ | TDD 标准工具链 |
| **DI** | 手动注入（构造函数注入） | 轻量，避免框架依赖 |
| **Logging** | SLF4J + Logback | 标准日志框架 |
| **Terminal** | JLine 3 | 交互式终端输入/输出 |
| **Markdown** | flexmark-java | Markdown 解析与终端渲染 |
| **ANSI** | Jansi | 终端颜色与样式 |
| **YAML** | SnakeYAML 2.x | YAML 配置解析 |
| **File Watch** | Java WatchService | 文件变更监听 |

### 1.4 Java Version Requirements
- Java 21+（必须）
  - Virtual Threads: 工具并行执行、MCP 多连接
  - Record Types: 消息、配置等不可变数据
  - Sealed Interfaces: 消息类型层次、权限决策
  - Pattern Matching: 消息/事件处理
  - String Templates (preview): 提示词构建

---

## 2. Architecture Overview

### 2.1 Module Structure

```
claude-code-java/
├── build.gradle.kts                    # Root build config
├── settings.gradle.kts                 # Module declarations
│
├── claude-core/                        # Core domain model (无外部依赖)
│   ├── message/                        # Message types
│   ├── tool/                           # Tool interface & registry
│   ├── permission/                     # Permission types & rules
│   ├── config/                         # Configuration model
│   ├── session/                        # Session model
│   └── context/                        # Context types
│
├── claude-api/                         # API client layer
│   ├── client/                         # Multi-provider API clients
│   ├── streaming/                      # SSE streaming handler
│   ├── retry/                          # Retry with backoff
│   └── provider/                       # Provider abstraction
│
├── claude-query/                       # Query loop & engine
│   ├── QueryLoop.java                  # Main query loop
│   ├── QueryEngine.java               # Higher-level orchestrator
│   └── compact/                        # Conversation compaction
│
├── claude-tools/                       # Tool implementations
│   ├── bash/                           # BashTool
│   ├── file/                           # FileRead/Write/Edit
│   ├── search/                         # Glob/Grep
│   ├── web/                            # WebFetch/WebSearch
│   ├── agent/                          # AgentTool
│   ├── task/                           # Task CRUD tools
│   ├── worktree/                       # Worktree tools
│   ├── mcp/                            # MCP tool wrapper
│   ├── notebook/                       # NotebookEdit
│   └── misc/                           # Skill, PlanMode, AskUser, etc.
│
├── claude-mcp/                         # MCP integration
│   ├── client/                         # MCP client management
│   ├── transport/                      # Transport implementations
│   └── config/                         # MCP server configuration
│
├── claude-permissions/                 # Permission & security engine
│   ├── engine/                         # Permission evaluation
│   ├── bash/                           # Bash command parser & validator
│   ├── rules/                          # Rule loading & matching
│   └── hooks/                          # Hook execution
│
├── claude-session/                     # Session management
│   ├── storage/                        # Session persistence (JSONL)
│   ├── state/                          # Global state management
│   └── cost/                           # Cost tracking
│
├── claude-context/                     # Context building
│   ├── system/                         # System prompt construction
│   ├── claudemd/                       # CLAUDE.md discovery
│   ├── git/                            # Git context
│   └── memory/                         # Memory files
│
├── claude-config/                      # Configuration management
│   ├── loader/                         # Multi-source config loading
│   ├── settings/                       # Settings types & validation
│   └── merge/                          # Config merge strategy
│
├── claude-cli/                         # CLI entry point
│   ├── ClaudeCodeApp.java             # Main entry
│   ├── commands/                       # Slash commands
│   └── repl/                           # REPL implementation
│
└── claude-ui-api/                      # UI abstraction layer (SPI)
    ├── UIRenderer.java                 # UI rendering interface
    ├── ProgressReporter.java           # Progress reporting
    └── PermissionPrompter.java         # Permission approval UI
```

### 2.2 Module Dependency Graph

```
claude-ui-api (SPI接口)
     │
claude-core (核心模型, 无外部依赖)
     │
     ├── claude-api (API客户端)
     ├── claude-permissions (权限引擎)
     ├── claude-config (配置管理)
     ├── claude-context (上下文构建)
     ├── claude-session (会话管理)
     │
     ├── claude-mcp (MCP集成)
     │     └── depends on: claude-api, claude-config
     │
     ├── claude-tools (工具实现)
     │     └── depends on: claude-api, claude-permissions, claude-mcp, claude-session
     │
     ├── claude-query (查询引擎)
     │     └── depends on: claude-api, claude-tools, claude-permissions, claude-session, claude-context
     │
     └── claude-cli (CLI入口)
           └── depends on: ALL modules
```

### 2.3 Core Design Patterns

#### 2.3.1 Sealed Interface for Message Types
```java
public sealed interface Message permits
    UserMessage, AssistantMessage, SystemMessage,
    AttachmentMessage, ProgressMessage {

    UUID uuid();
    MessageType type();
    Instant timestamp();
}
```

#### 2.3.2 Tool Interface with Generic I/O
```java
public interface Tool<I, O> {
    String name();
    String description();
    JsonSchema inputSchema();

    ToolResult<O> execute(I input, ToolContext context);
    PermissionResult checkPermission(I input, PermissionContext context);
    ValidationResult validateInput(I input, ToolContext context);

    boolean isEnabled();
    boolean isReadOnly(I input);
    boolean isConcurrencySafe(I input);
}
```

#### 2.3.3 Provider Strategy Pattern
```java
public sealed interface ApiProvider permits
    AnthropicProvider, BedrockProvider, VertexProvider {

    ApiClient createClient(ApiConfig config);
    Stream<StreamEvent> streamMessages(MessageRequest request);
}
```

#### 2.3.4 Event-Driven Streaming
```java
// 使用 Java Flow API / Virtual Threads
public interface StreamConsumer {
    void onMessageStart(MessageStartEvent event);
    void onContentBlockDelta(ContentBlockDeltaEvent event);
    void onContentBlockStop(ContentBlockStopEvent event);
    void onMessageDelta(MessageDeltaEvent event);
    void onMessageStop(MessageStopEvent event);
    void onError(ApiError error);
}
```

#### 2.3.5 Config Merge Chain
```java
public class ConfigChain {
    // Priority: Policy > CLI > Session > Local > Project > User > Default
    private final List<ConfigSource> sources;

    public <T> T resolve(ConfigKey<T> key) {
        return sources.stream()
            .map(s -> s.get(key))
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(key.defaultValue());
    }
}
```

---

## 3. Data Flow

### 3.1 Main Query Loop

```
User Input
    │
    ▼
┌──────────────────┐
│  QueryEngine     │ ← 管理会话状态, 成本追踪
│  .submitMessage() │
└──────┬───────────┘
       │
       ▼
┌──────────────────┐
│  Context Builder │ ← 构建系统提示, 加载 CLAUDE.md, Git 状态
│  .buildContext() │
└──────┬───────────┘
       │
       ▼
┌──────────────────────────────────────────────┐
│              Query Loop (循环)                │
│                                              │
│  1. Compaction Check                         │
│     └─ Auto/Micro/Reactive compact           │
│                                              │
│  2. API Call (Streaming)                     │
│     ├─ Build request params                  │
│     ├─ Provider.streamMessages()             │
│     ├─ Process SSE events                    │
│     └─ Accumulate AssistantMessage           │
│                                              │
│  3. Tool Execution (if tool_use blocks)      │
│     ├─ Permission check (canUseTool)         │
│     ├─ Tool.execute(input, context)          │
│     ├─ Wrap as tool_result                   │
│     └─ Append to messages                    │
│                                              │
│  4. Loop Decision                            │
│     ├─ tool_use → continue (go to 1)         │
│     ├─ max_tokens → recovery retry           │
│     ├─ prompt_too_long → compact & retry     │
│     └─ end_turn → break (done)               │
│                                              │
└──────────────────────────────────────────────┘
       │
       ▼
   Response to User (via UI layer)
```

### 3.2 Permission Check Flow

```
Tool Call Request
    │
    ▼
┌──────────────────┐
│  Input Validation │ ← Schema + semantic validation
└──────┬───────────┘
       │
       ▼
┌──────────────────┐
│  Pre-Tool Hooks  │ ← settings.json hooks (PreToolUse)
│  (if configured) │
└──────┬───────────┘
       │ (may block)
       ▼
┌──────────────────┐
│  Rule Matching   │ ← Policy > CLI > Session > Local > Project > User
│  (alwaysAllow/   │
│   alwaysDeny/    │
│   alwaysAsk)     │
└──────┬───────────┘
       │
       ├─ allow → Execute tool
       ├─ deny  → Return error
       └─ ask   → ┌──────────────┐
                   │  UI Prompter │ ← 用户确认
                   └──────────────┘
                         │
                         ├─ approved → Execute tool
                         └─ denied  → Return error
```

### 3.3 MCP Integration Flow

```
Settings (user/project/enterprise)
    │
    ▼
┌──────────────────┐
│  MCP Config      │ ← Discover all server configs
│  Loader          │
└──────┬───────────┘
       │
       ▼
┌──────────────────┐
│  Transport       │ ← stdio / SSE / HTTP / WebSocket
│  Factory         │
└──────┬───────────┘
       │
       ▼
┌──────────────────┐
│  MCP Client      │ ← Connect, discover tools/resources/prompts
│  Manager         │
└──────┬───────────┘
       │
       ▼
┌──────────────────┐
│  Tool Registry   │ ← Register MCP tools alongside built-in tools
│  (merged)        │
└──────────────────┘
```

---

## 4. Development Plan (TDD)

### 4.1 Phase Overview

| Phase | Module | Duration | Priority |
|-------|--------|----------|----------|
| **Phase 1** | claude-core (核心模型) | Week 1 | P0 |
| **Phase 2** | claude-config (配置系统) | Week 1-2 | P0 |
| **Phase 3** | claude-api (API 客户端) | Week 2-3 | P0 |
| **Phase 4** | claude-permissions (权限系统) | Week 3-4 | P0 |
| **Phase 5** | claude-tools (工具系统) | Week 4-6 | P0 |
| **Phase 6** | claude-context (上下文构建) | Week 5-6 | P0 |
| **Phase 7** | claude-session (会话管理) | Week 6-7 | P0 |
| **Phase 8** | claude-query (查询引擎) | Week 7-8 | P0 |
| **Phase 9** | claude-mcp (MCP 集成) | Week 8-9 | P1 |
| **Phase 10** | claude-cli (CLI 入口) | Week 9-10 | P0 |
| **Phase 11** | Integration Testing | Week 10-11 | P0 |
| **Phase 12** | claude-ui-api (UI SPI) | Week 11-12 | P1 |

### 4.2 TDD Workflow

每个模块遵循：

```
1. 编写接口/类型定义 (契约优先)
2. 编写测试用例 (Red)
   ├─ Unit Tests: 单元测试每个类/方法
   ├─ Contract Tests: 接口契约测试
   └─ Integration Tests: 模块间集成测试
3. 实现代码 (Green)
4. 重构 (Refactor)
5. 验证 (Verify)
   ├─ 原版 TypeScript 行为对比
   ├─ 边界条件覆盖
   └─ 性能基准
```

### 4.3 Testing Strategy

| Test Type | Scope | Tools | Coverage Target |
|-----------|-------|-------|-----------------|
| **Unit Test** | 单个类/方法 | JUnit 5 + Mockito | 90%+ |
| **Contract Test** | 接口行为 | JUnit 5 + AssertJ | 100% |
| **Integration Test** | 模块间交互 | JUnit 5 + Testcontainers | 80%+ |
| **E2E Test** | 完整查询循环 | JUnit 5 + WireMock | 关键路径 |
| **Compatibility Test** | 与 TS 版本对比 | 自定义框架 | 核心功能 |
| **Performance Test** | 延迟/吞吐量 | JMH | 关键路径 |

---

## 5. Cross-Cutting Concerns

### 5.1 Error Handling Strategy
```java
// 领域异常层次
public sealed class ClaudeException extends RuntimeException permits
    ApiException,           // API 调用错误
    ToolExecutionException, // 工具执行错误
    PermissionDeniedException, // 权限拒绝
    SessionException,       // 会话错误
    ConfigException,        // 配置错误
    CompactionException;    // 压缩错误

// API 错误分类
public enum ApiErrorCategory {
    RETRYABLE,      // 429, 529, 503 → 重试
    FALLBACK,       // 连续 529 → 降级模型
    UNRECOVERABLE,  // 400, 401 → 直接失败
    CONTEXT_OVERFLOW // prompt_too_long → 压缩后重试
}
```

### 5.2 Concurrency Model
```java
// 使用 Virtual Threads 实现工具并行执行
try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
    var futures = toolCalls.stream()
        .filter(tool -> tool.isConcurrencySafe(input))
        .map(call -> executor.submit(() -> executeTool(call)))
        .toList();
    // 等待所有工具完成
}
```

### 5.3 Configuration Priority
```
Policy Settings (MDM)        ← 最高优先级
  └─ CLI Flags
      └─ Session Overrides
          └─ Local Settings (.claude/.local.settings.json)
              └─ Project Settings (.claude/settings.json)
                  └─ User Settings (~/.claude/settings.json)
                      └─ Default Values   ← 最低优先级
```

### 5.4 UI Abstraction (SPI)
```java
// UI 层通过 SPI 解耦，允许不同实现
public interface UIRenderer {
    void renderMessage(Message message);
    void renderProgress(ToolProgress progress);
    void renderError(String error);
}

public interface PermissionPrompter {
    CompletableFuture<PermissionDecision> promptForPermission(
        String toolName, String description, PermissionContext context);
}

public interface InputReader {
    CompletableFuture<String> readUserInput(String prompt);
}
```

---

## 6. Key Design Decisions

| Decision | Choice | Rationale |
|----------|--------|-----------|
| **Async model** | Virtual Threads (非 Reactor/RxJava) | 简单直观，JDK 21 原生支持 |
| **DI framework** | 手动构造函数注入 | 避免 Spring/Guice 重依赖，CLI 工具需快速启动 |
| **JSON library** | Jackson | 生态最广，性能好，支持多态序列化 |
| **Schema validation** | JSON Schema + 手动校验 | 与 API 契约一致，兼容 MCP |
| **Config format** | JSON (兼容原版 settings.json) | 与 TypeScript 版本配置文件兼容 |
| **Session format** | JSONL (兼容原版) | 可与 TypeScript 版本共享会话文件 |
| **Generator → Java** | Iterator + BlockingQueue | Java 无 async generator，用队列模拟 |
| **Sealed interfaces** | 消息/权限/提供者类型 | 编译时穷举检查，类型安全 |
| **Module system** | Gradle 多模块（非 JPMS） | 灵活性高，避免模块路径问题 |
| **Distribution** | Fat JAR + GraalVM native-image (可选) | Fat JAR 简单，native-image 可选优化启动时间 |
