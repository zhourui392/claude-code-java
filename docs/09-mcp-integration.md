# Module 09: claude-mcp - MCP Integration

## 1. Overview

Model Context Protocol 集成层。管理 MCP 服务器连接、工具发现、资源读取和 OAuth 认证。

**对应原始文件：**
- `src/services/mcp/client.ts` (~117K lines) — MCP 客户端
- `src/services/mcp/config.ts` (~15K lines) — MCP 配置
- `src/services/mcp/types.ts` — MCP 类型
- `src/services/mcp/auth.ts` — OAuth 认证
- `src/tools/MCPTool/` — MCP 工具包装器

## 2. Package Structure

```
com.claudecode.mcp/
├── McpManager.java                # MCP 管理器主入口
│
├── client/
│   ├── McpClientFactory.java      # 客户端工厂
│   ├── McpConnection.java         # 单个 MCP 连接
│   ├── McpToolDiscovery.java      # 工具发现
│   ├── McpResourceDiscovery.java  # 资源发现
│   └── McpPromptDiscovery.java    # Prompt 模板发现
│
├── transport/
│   ├── McpTransport.java          # Transport 接口
│   ├── StdioTransport.java        # stdio (子进程)
│   ├── SseTransport.java          # Server-Sent Events
│   ├── HttpTransport.java         # HTTP/2 streaming
│   ├── WebSocketTransport.java    # WebSocket
│   └── TransportFactory.java      # Transport 工厂
│
├── config/
│   ├── McpConfigLoader.java       # 配置加载（多 scope）
│   ├── McpServerConfig.java       # 服务器配置
│   ├── McpConfigScope.java        # Enum: local/user/project/enterprise
│   └── McpConfigValidator.java    # 配置验证
│
├── auth/
│   ├── McpAuthProvider.java       # 认证提供者
│   ├── McpOAuthHandler.java       # OAuth 流程
│   └── McpTokenManager.java       # Token 管理
│
└── tool/
    ├── McpToolAdapter.java        # MCP Tool → Tool<I,O> 适配器
    ├── McpToolInput.java          # MCP 工具输入
    └── McpToolOutput.java         # MCP 工具输出
```

## 3. Key Designs

### 3.1 MCP Manager

```java
/**
 * MCP 管理器：管理所有 MCP 服务器连接的生命周期。
 */
public class McpManager implements AutoCloseable {
    private final McpConfigLoader configLoader;
    private final McpClientFactory clientFactory;
    private final Map<String, McpConnection> connections = new ConcurrentHashMap<>();

    /**
     * 初始化所有配置的 MCP 服务器。
     */
    public void initialize() {
        var configs = configLoader.loadAllConfigs();
        for (var entry : configs.entrySet()) {
            try {
                var connection = clientFactory.connect(entry.getKey(), entry.getValue());
                connections.put(entry.getKey(), connection);
            } catch (Exception e) {
                // Log warning, continue with other servers
            }
        }
    }

    /**
     * 获取所有已连接服务器的工具。
     */
    public List<Tool<?, ?>> getAllTools() {
        return connections.values().stream()
            .filter(McpConnection::isConnected)
            .flatMap(conn -> conn.getTools().stream())
            .map(McpToolAdapter::adapt)
            .toList();
    }

    /**
     * 获取所有资源。
     */
    public Map<String, List<McpResource>> getAllResources() {
        var resources = new HashMap<String, List<McpResource>>();
        for (var entry : connections.entrySet()) {
            if (entry.getValue().isConnected()) {
                resources.put(entry.getKey(), entry.getValue().getResources());
            }
        }
        return resources;
    }

    /**
     * 获取连接状态。
     */
    public Map<String, ConnectionStatus> getConnectionStatuses() {
        return connections.entrySet().stream()
            .collect(Collectors.toMap(
                Map.Entry::getKey,
                e -> e.getValue().getStatus()
            ));
    }

    @Override
    public void close() {
        connections.values().forEach(McpConnection::close);
        connections.clear();
    }
}
```

### 3.2 MCP Connection

```java
/**
 * 单个 MCP 服务器连接。
 * 封装 MCP SDK Client。
 */
public class McpConnection implements AutoCloseable {
    private final String serverName;
    private final McpTransport transport;
    private final McpClient client;  // from MCP Java SDK
    private volatile ConnectionStatus status;
    private List<McpToolDef> tools = List.of();
    private List<McpResource> resources = List.of();
    private List<McpPrompt> prompts = List.of();

    /**
     * 建立连接并发现 capabilities。
     */
    public void connect() throws McpException {
        try {
            status = ConnectionStatus.CONNECTING;

            // 1. Initialize transport
            transport.start();

            // 2. Initialize MCP client
            client.initialize();

            // 3. Discover capabilities
            var capabilities = client.getServerCapabilities();

            if (capabilities.hasTools()) {
                tools = client.listTools().tools();
            }
            if (capabilities.hasResources()) {
                resources = client.listResources().resources();
            }
            if (capabilities.hasPrompts()) {
                prompts = client.listPrompts().prompts();
            }

            status = ConnectionStatus.CONNECTED;
        } catch (Exception e) {
            status = ConnectionStatus.ERROR;
            throw new McpException("Failed to connect to " + serverName, e);
        }
    }

    /**
     * 调用 MCP 工具。
     */
    public JsonNode callTool(String toolName, JsonNode arguments) throws McpException {
        try {
            var result = client.callTool(toolName, arguments);
            return result.content();
        } catch (Exception e) {
            throw new McpException("Tool call failed: " + toolName, e);
        }
    }

    /**
     * 读取 MCP 资源。
     */
    public String readResource(String uri) throws McpException {
        try {
            var result = client.readResource(uri);
            return result.contents().stream()
                .map(c -> c.text() != null ? c.text() : c.blob())
                .collect(Collectors.joining("\n"));
        } catch (Exception e) {
            throw new McpException("Resource read failed: " + uri, e);
        }
    }

    public boolean isConnected() { return status == ConnectionStatus.CONNECTED; }
    public List<McpToolDef> getTools() { return tools; }
    public List<McpResource> getResources() { return resources; }
    public ConnectionStatus getStatus() { return status; }

    @Override
    public void close() {
        try {
            transport.close();
            status = ConnectionStatus.DISCONNECTED;
        } catch (Exception e) {
            // log
        }
    }
}

public enum ConnectionStatus {
    DISCONNECTED, CONNECTING, CONNECTED, ERROR
}
```

### 3.3 Transport Implementations

```java
public interface McpTransport extends AutoCloseable {
    void start() throws IOException;
    InputStream getInputStream();
    OutputStream getOutputStream();
}

/**
 * stdio transport: 启动子进程，通过 stdin/stdout 通信。
 */
public class StdioTransport implements McpTransport {
    private final String command;
    private final List<String> args;
    private final Map<String, String> env;
    private Process process;

    @Override
    public void start() throws IOException {
        var cmd = new ArrayList<String>();
        cmd.add(command);
        cmd.addAll(args);

        var pb = new ProcessBuilder(cmd)
            .redirectErrorStream(false);
        pb.environment().putAll(env);

        process = pb.start();
    }

    @Override
    public InputStream getInputStream() { return process.getInputStream(); }

    @Override
    public OutputStream getOutputStream() { return process.getOutputStream(); }

    @Override
    public void close() {
        if (process != null) process.destroyForcibly();
    }
}

/**
 * SSE transport: 通过 HTTP SSE 与远程 MCP 服务器通信。
 */
public class SseTransport implements McpTransport {
    private final String url;
    private final Map<String, String> headers;
    private HttpClient httpClient;

    @Override
    public void start() throws IOException {
        httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(30))
            .build();
        // SSE connection setup...
    }

    // ... SSE-specific implementation
}

/**
 * Transport 工厂。
 */
public class TransportFactory {
    public static McpTransport create(McpServerConfig config) {
        return switch (config.type()) {
            case "stdio" -> new StdioTransport(
                config.command(), config.args(), config.env());
            case "sse" -> new SseTransport(
                config.url(), config.headers());
            case "http" -> new HttpTransport(
                config.url(), config.headers());
            case "ws" -> new WebSocketTransport(
                config.url(), config.headers());
            default -> throw new IllegalArgumentException(
                "Unknown transport type: " + config.type());
        };
    }
}
```

### 3.4 MCP Tool Adapter

```java
/**
 * 将 MCP 工具定义适配为统一的 Tool<I,O> 接口。
 */
public class McpToolAdapter extends AbstractTool<McpToolInput, McpToolOutput> {
    private final String toolName;
    private final McpToolDef mcpDef;
    private final McpConnection connection;

    public static Tool<McpToolInput, McpToolOutput> adapt(
            McpToolDef def, McpConnection connection) {
        return new McpToolAdapter(def.name(), def, connection);
    }

    @Override
    public String name() { return toolName; }

    @Override
    public String description(ToolContext context) {
        return mcpDef.description();
    }

    @Override
    public JsonSchema inputSchema() {
        return mcpDef.inputSchema();
    }

    @Override
    public McpToolInput parseInput(JsonNode raw) {
        return new McpToolInput(raw);
    }

    @Override
    public ToolResult<McpToolOutput> execute(
            McpToolInput input, ToolContext context,
            ToolCallProgress<McpToolOutput> onProgress) {
        try {
            var result = connection.callTool(toolName, input.arguments());
            return ToolResult.success(new McpToolOutput(result));
        } catch (McpException e) {
            return ToolResult.error(new McpToolOutput(e.getMessage()));
        }
    }

    @Override
    public boolean isConcurrencySafe(McpToolInput input) { return true; }

    @Override
    public boolean isReadOnly(McpToolInput input) { return false; }
}
```

### 3.5 MCP Config Loader

```java
/**
 * MCP 配置加载器。
 * 从多个 scope 聚合 MCP 服务器配置。
 */
public class McpConfigLoader {
    private final ConfigManager configManager;

    /**
     * 加载所有 MCP 服务器配置。
     * Scope 优先级: enterprise > project > user > local
     */
    public Map<String, McpServerConfig> loadAllConfigs() {
        var configs = new LinkedHashMap<String, McpServerConfig>();

        // User scope: ~/.claude/settings.json → mcpServers
        var userConfig = configManager.getSettingsForSource(SettingsSource.USER_SETTINGS);
        if (userConfig.getMcpServers() != null) {
            configs.putAll(userConfig.getMcpServers());
        }

        // Project scope: .claude/settings.json → mcpServers
        var projectConfig = configManager.getSettingsForSource(SettingsSource.PROJECT_SETTINGS);
        if (projectConfig.getMcpServers() != null) {
            configs.putAll(projectConfig.getMcpServers());
        }

        // Enterprise scope (highest priority)
        var policyConfig = configManager.getSettingsForSource(SettingsSource.POLICY_SETTINGS);
        if (policyConfig.getMcpServers() != null) {
            configs.putAll(policyConfig.getMcpServers());
        }

        // Filter out disabled servers
        configs.entrySet().removeIf(e -> isServerDisabled(e.getKey(), e.getValue()));

        return configs;
    }

    private boolean isServerDisabled(String name, McpServerConfig config) {
        // Check denylist from permissions
        return false; // TODO: implement
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
McpManagerTest
├── testInitializeWithMultipleServers
├── testInitializeWithFailingServer (skip and continue)
├── testGetAllTools
├── testGetAllResources
├── testGetConnectionStatuses
├── testClose
└── testReconnectAfterFailure

McpConnectionTest
├── testConnect_stdio
├── testConnect_sse
├── testDiscoverTools
├── testDiscoverResources
├── testDiscoverPrompts
├── testCallTool
├── testReadResource
├── testConnectionError
├── testClose
└── testIsConnected

StdioTransportTest
├── testStart
├── testGetStreams
├── testClose
├── testCommandNotFound
└── testProcessExits

SseTransportTest
├── testStart
├── testSseEventParsing
├── testConnectionTimeout
└── testClose

McpToolAdapterTest
├── testAdaptName
├── testAdaptDescription
├── testAdaptInputSchema
├── testExecuteSuccess
├── testExecuteError
├── testIsConcurrencySafe
└── testIsReadOnly

McpConfigLoaderTest
├── testLoadUserConfig
├── testLoadProjectConfig
├── testLoadMultipleScopes
├── testHigherScopeOverrides
├── testFilterDisabledServers
├── testEmptyConfig
└── testMalformedConfig

TransportFactoryTest
├── testCreateStdio
├── testCreateSse
├── testCreateHttp
├── testCreateWebSocket
└── testUnknownTypeThrows
```

### 4.2 Integration Tests

```
McpIntegrationTest
├── testStdioServerConnection
│   (启动本地 MCP 服务器 → 连接 → 发现工具 → 调用工具)
├── testSseServerConnection
│   (WireMock 模拟 SSE → 连接 → 调用)
├── testMultipleServersConcurrent
│   (同时连接多个服务器)
├── testServerDisconnectReconnect
│   (服务器断开 → 检测 → 重连)
└── testToolCallEndToEnd
    (MCP 工具注册到 ToolPool → 查询循环中调用)
```

### 4.3 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **MCP 协议兼容** | 对接真实 MCP 服务器 (如 filesystem server) | docker + test server |
| **Transport** | 各类 transport 的连接/断开测试 | WireMock + ProcessBuilder |
| **配置合并** | 多 scope 配置的正确合并 | @ParameterizedTest |
| **工具适配** | MCP 工具定义 → Tool<I,O> 正确适配 | JUnit |
| **并发连接** | 多服务器同时初始化 | Virtual Threads + CountDownLatch |
| **故障恢复** | 服务器断开后的优雅降级 | Fault injection |

### 4.4 Acceptance Criteria

- [ ] 支持 stdio, SSE, HTTP, WebSocket 四种 transport
- [ ] 可从 settings.json 加载 MCP 配置
- [ ] MCP 工具正确适配为 Tool<I,O> 接口
- [ ] MCP 工具可在查询循环中被调用
- [ ] MCP 资源可被读取
- [ ] 服务器连接失败不影响其他服务器
- [ ] 配置多 scope 正确合并（enterprise 优先）
- [ ] 连接关闭时资源正确释放
