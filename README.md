# Claude Code Java

Anthropic Claude Code CLI 的 Java 实现。这是一个基于 Claude API 的 AI 编程助手框架，提供交互式终端界面、工具执行、会话管理和 MCP（Model Context Protocol）支持。

## 技术栈

- **Java 21+** — 使用虚拟线程、密封接口、Record 类型、模式匹配等现代特性
- **Maven** — 多模块构建
- **Jackson 2.18** — JSON 序列化
- **Picocli** — CLI 命令解析
- **JLine 3 / Jansi** — 交互式终端与样式
- **JUnit 5 / Mockito / AssertJ** — 测试

## 项目结构

```
claude-code-java/
├── claude-core          # 核心领域模型（消息、工具接口、权限、配置模型）
├── claude-api           # API 客户端层（多 Provider、流式处理、重试策略）
├── claude-config        # 多层配置加载与合并
├── claude-ui-api        # UI 抽象层（SPI 模式，支持终端/无头模式）
├── claude-permissions   # 权限与安全引擎（Bash 命令校验、Hook 执行）
├── claude-session       # 会话管理与 JSONL 持久化
├── claude-context       # 系统提示构建、CLAUDE.md 发现、上下文提取
├── claude-tools         # 20+ 工具实现（文件、搜索、Web、Agent、Task 等）
├── claude-mcp           # MCP 协议集成（多服务器连接管理）
├── claude-query         # 查询引擎与 Agentic 循环（状态机、对话压缩）
├── claude-cli           # CLI 入口（REPL、管道模式、斜杠命令）
└── docs/                # 设计文档
```

## 模块依赖

```
claude-cli (入口)
├── claude-query
│   ├── claude-api
│   ├── claude-tools
│   │   ├── claude-permissions
│   │   │   ├── claude-config
│   │   │   └── claude-ui-api
│   │   └── claude-session
│   └── claude-context
│       └── claude-config
├── claude-mcp
└── claude-core (基础模块，被所有模块依赖)
```

## 快速开始

### 环境要求

- JDK 21+
- Maven 3.9+

### 构建

```bash
mvn clean package
```

### 运行

```bash
# 交互式 REPL 模式
java -jar claude-cli/target/claude-cli-0.1.0-SNAPSHOT.jar

# 带初始提示
java -jar claude-cli/target/claude-cli-0.1.0-SNAPSHOT.jar -m "解释这段代码"

# 管道模式（非交互式）
echo "生成一个 Hello World" | java -jar claude-cli/target/claude-cli-0.1.0-SNAPSHOT.jar -p

# 继续上一次会话
java -jar claude-cli/target/claude-cli-0.1.0-SNAPSHOT.jar --continue
```

### CLI 选项

| 选项 | 说明 |
|------|------|
| `-m, --message` | 初始提示消息 |
| `-p, --pipe` | 非交互式管道模式 |
| `-c, --continue` | 继续上次会话 |
| `--resume <id>` | 恢复指定会话 |
| `--cwd <dir>` | 工作目录 |
| `--model <name>` | 使用的模型 |
| `--max-turns <n>` | 最大 Agentic 轮次 |
| `--debug` | 调试日志 |
| `--version` | 版本信息 |

## 运行测试

```bash
mvn test
```

## 配置

配置按优先级从高到低加载：

1. CLI 运行时参数
2. 项目级配置（`.claude/config.json`）
3. 用户全局配置（`~/.claude/settings.json`）
4. 系统默认值

## 设计文档

详细设计文档位于 [`docs/`](docs/) 目录：

- [总体设计](docs/00-overall-design.md)
- [核心模型](docs/01-core-model.md)
- [配置系统](docs/02-config-system.md)
- [API 客户端](docs/03-api-client.md)
- [权限与安全](docs/04-permissions-security.md)
- [工具系统](docs/05-tools-system.md)
- [上下文构建](docs/06-context-building.md)
- [会话管理](docs/07-session-management.md)
- [查询引擎](docs/08-query-engine.md)
- [MCP 集成](docs/09-mcp-integration.md)
- [CLI 入口](docs/10-cli-entry.md)
- [UI 抽象层](docs/11-ui-abstraction.md)

## 许可证

Copyright Anthropic, PBC.
