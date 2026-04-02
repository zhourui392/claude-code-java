# Module 02: claude-config - Configuration System

## 1. Overview

多层级配置系统，对应 TS 版 `src/utils/config.ts`。支持从多个 source 加载配置并按优先级合并。

**对应原始文件：**
- `src/utils/config.ts` (~18K lines) — 配置加载/保存
- `src/types/hooks.ts` — Hook 配置类型
- `src/utils/permissions/permissionsLoader.ts` — 权限规则加载

## 2. Package Structure

```
com.claudecode.config/
├── ConfigManager.java            # 配置管理器（主入口）
├── ConfigChain.java              # 多源配置链（优先级合并）
├── ConfigSource.java             # 单个配置源
├── ConfigKey.java                # 类型安全的配置键
│
├── loader/
│   ├── ConfigLoader.java         # Interface: 配置加载器
│   ├── FileConfigLoader.java     # 从文件加载 (settings.json)
│   ├── EnvConfigLoader.java      # 从环境变量加载
│   ├── CliConfigLoader.java      # 从 CLI 参数加载
│   └── PolicyConfigLoader.java   # 从 MDM/Policy 加载
│
├── model/
│   ├── GlobalConfig.java         # 全局配置 (~/.claude/config.json)
│   ├── ProjectConfig.java        # 项目配置 (.claude/settings.json)
│   ├── SettingsFile.java         # settings.json 完整结构
│   ├── HooksSettings.java        # Hook 配置
│   ├── HookRule.java             # 单条 Hook 规则
│   ├── McpServerConfig.java      # MCP 服务器配置
│   ├── PermissionsSchema.java    # 权限配置
│   └── ModelSetting.java         # 模型配置
│
├── merge/
│   ├── ConfigMerger.java         # 配置合并策略
│   └── MergeStrategy.java        # Enum: OVERRIDE / MERGE_MAP / APPEND_LIST
│
├── path/
│   ├── ConfigPaths.java          # 配置文件路径解析
│   └── XdgPaths.java             # XDG 标准路径
│
└── validation/
    ├── ConfigValidator.java      # 配置校验器
    └── SettingsSchema.java       # JSON Schema for settings.json
```

## 3. Key Designs

### 3.1 Configuration Hierarchy (Priority Low → High)

```java
public enum SettingsSource {
    DEFAULT(0),           // 硬编码默认值
    USER_SETTINGS(1),     // ~/.claude/settings.json
    PROJECT_SETTINGS(2),  // .claude/settings.json
    LOCAL_SETTINGS(3),    // .claude/.local.settings.json
    SESSION(4),           // 运行时会话覆盖
    CLI_ARG(5),           // CLI 命令行参数
    POLICY_SETTINGS(6);   // MDM/Enterprise policy (最高优先级)

    private final int priority;
}
```

### 3.2 ConfigManager

```java
public class ConfigManager {
    private final ConfigChain chain;
    private final ConfigPaths paths;
    private volatile SettingsFile cachedGlobalConfig;
    private volatile SettingsFile cachedProjectConfig;

    /**
     * 初始化配置链，按优先级加载所有配置源。
     */
    public ConfigManager(Path projectRoot, Path userHome, Map<String, String> cliArgs) {
        this.paths = new ConfigPaths(projectRoot, userHome);
        this.chain = buildConfigChain(cliArgs);
    }

    /** 获取合并后的配置值 */
    public <T> T get(ConfigKey<T> key) {
        return chain.resolve(key);
    }

    /** 获取指定 source 的原始配置 */
    public SettingsFile getSettingsForSource(SettingsSource source) { ... }

    /** 更新配置（写入对应文件） */
    public void updateSettings(SettingsSource source, Consumer<SettingsFile> updater) { ... }

    /** 重新加载配置（清除缓存） */
    public void reload() { ... }

    /** 获取合并后的权限规则 */
    public PermissionsSchema getMergedPermissions() { ... }

    /** 获取合并后的 Hook 配置 */
    public HooksSettings getMergedHooks() { ... }

    /** 获取合并后的 MCP 配置 */
    public Map<String, McpServerConfig> getMergedMcpServers() { ... }

    /** 判断路径是否受信任 */
    public boolean isPathTrusted(Path path) { ... }
}
```

### 3.3 SettingsFile Structure

```java
/**
 * settings.json 的完整结构定义。
 * 对应 TS 版 GlobalConfig + ProjectConfig。
 */
public class SettingsFile {
    // 权限
    private PermissionsSchema permissions;

    // Hook 配置
    private HooksSettings hooks;

    // MCP 服务器
    private Map<String, McpServerConfig> mcpServers;

    // 模型
    private ModelSetting defaultModel;
    private Map<String, ModelSetting> models;

    // 环境变量
    private Map<String, String> environment;

    // 通用设置
    private String editorMode;          // "vim" | "emacs"
    private String diffTool;            // "terminal" | "auto"
    private Boolean disableAnimations;
    private Boolean disableTelemetry;
    private String releaseChannel;      // "stable" | "latest"
    private List<String> trustedDirectories;
    private String clipboardMode;       // "auto" | "always" | "off"

    // Custom API
    private String customApiKey;
    private String customApiProvider;
    private String customApiBaseUrl;

    // ... getters/setters with Jackson annotations
}

public class HooksSettings {
    private List<HookRule> preToolUse;
    private List<HookRule> postToolUse;
    private List<HookRule> sessionStart;
    private List<HookRule> sessionEnd;
    private List<HookRule> userPromptSubmit;
    private List<HookRule> notification;
    private List<HookRule> preCompact;
    private List<HookRule> postCompact;
    private List<HookRule> stop;
    // ... 其他 hook 事件类型
}

public record HookRule(
    String name,            // Hook 名称
    String type,            // "command" | "http" | "function"
    String command,         // Shell command to execute
    String url,             // HTTP endpoint (if type=http)
    int timeoutMs,          // 执行超时 (default: 60000)
    String ifCondition,     // JS 条件表达式 (tool matching)
    String ifEventCondition // JS 事件条件
) {}

public record McpServerConfig(
    String type,            // "stdio" | "sse" | "http" | "ws"
    String command,         // stdio command
    List<String> args,      // stdio args
    Map<String, String> env,// 环境变量
    String url,             // SSE/HTTP/WS URL
    Map<String, String> headers, // HTTP headers
    McpOAuthConfig oauth    // OAuth 配置
) {}

public class PermissionsSchema {
    private List<PermissionRuleValue> alwaysAllow;
    private List<PermissionRuleValue> alwaysDeny;
    private List<PermissionRuleValue> alwaysAsk;
}
```

### 3.4 Config Paths

```java
public class ConfigPaths {
    private final Path projectRoot;
    private final Path userHome;

    /** ~/.claude/ */
    public Path userConfigDir() {
        return userHome.resolve(".claude");
    }

    /** ~/.claude/settings.json */
    public Path userSettings() {
        return userConfigDir().resolve("settings.json");
    }

    /** ~/.claude/config.json */
    public Path globalConfig() {
        return userConfigDir().resolve("config.json");
    }

    /** {projectRoot}/.claude/settings.json */
    public Path projectSettings() {
        return projectRoot.resolve(".claude").resolve("settings.json");
    }

    /** {projectRoot}/.claude/.local.settings.json */
    public Path localSettings() {
        return projectRoot.resolve(".claude").resolve(".local.settings.json");
    }

    /** ~/.claude/sessions/{sessionId}/ */
    public Path sessionDir(SessionId sessionId) {
        return userConfigDir().resolve("sessions").resolve(sessionId.toString());
    }

    /** CLAUDE.md discovery paths (bottom-up) */
    public List<Path> claudeMdPaths() {
        var paths = new ArrayList<Path>();
        // User-level
        paths.add(userConfigDir().resolve("CLAUDE.md"));
        // Project root
        paths.add(projectRoot.resolve("CLAUDE.md"));
        paths.add(projectRoot.resolve(".claude").resolve("CLAUDE.md"));
        // CWD (if different from project root)
        return paths;
    }
}
```

### 3.5 Config Merge Strategy

```java
public class ConfigMerger {

    /**
     * 合并多个 SettingsFile，按 priority 排序。
     * 对于 Map 类型字段使用 MERGE_MAP（后者覆盖前者的同名 key）。
     * 对于 List 类型字段使用 OVERRIDE（高优先级完全替代）。
     * 对于标量字段使用 OVERRIDE（高优先级覆盖）。
     */
    public SettingsFile merge(List<ConfigSource> sources) {
        var result = new SettingsFile();
        for (var source : sources) {  // 按 priority 升序
            var settings = source.load();
            if (settings == null) continue;

            // 标量覆盖
            if (settings.getEditorMode() != null)
                result.setEditorMode(settings.getEditorMode());
            // ...

            // Map 合并
            if (settings.getMcpServers() != null)
                result.getMcpServers().putAll(settings.getMcpServers());

            // 权限合并
            if (settings.getPermissions() != null)
                mergePermissions(result.getPermissions(), settings.getPermissions());

            // Hook 合并
            if (settings.getHooks() != null)
                mergeHooks(result.getHooks(), settings.getHooks(), source.source());
        }
        return result;
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
ConfigPathsTest
├── testUserConfigDir
├── testUserSettings
├── testProjectSettings
├── testLocalSettings
├── testSessionDir
├── testClaudeMdPaths
├── testXdgOverride (XDG_CONFIG_HOME)
└── testWindowsPaths (cross-platform)

ConfigManagerTest
├── testLoadGlobalConfig
├── testLoadProjectConfig
├── testLoadLocalConfig
├── testConfigMergeOrder
├── testConfigReload
├── testGetMergedPermissions
├── testGetMergedHooks
├── testGetMergedMcpServers
├── testIsPathTrusted
├── testDefaultValues
└── testUpdateSettings (write back)

ConfigMergerTest
├── testMergeScalarOverride
├── testMergeMapCombine
├── testMergePermissions
├── testMergeHooks_appendBySource
├── testMergeMcpServers_laterOverrides
├── testPolicyOverridesAll
├── testCliOverridesUserSettings
└── testEmptySourcesIgnored

SettingsFileTest
├── testDeserializeFromJson
├── testSerializeToJson
├── testRoundTrip
├── testPartialSettings (缺失字段不报错)
├── testUnknownFieldsIgnored (forward compat)
└── testCompatWithTypeScriptSettings (读取 TS 版 settings.json)

HookRuleTest
├── testDeserialize
├── testSerialize
├── testDefaultTimeout
├── testConditionParsing
└── testCommandHookType

McpServerConfigTest
├── testStdioConfig
├── testSseConfig
├── testHttpConfig
├── testWsConfig
└── testOAuthConfig
```

### 4.2 Integration Tests

```
ConfigIntegrationTest
├── testLoadRealSettingsFile
│   (准备一个 fixtures/settings.json，验证加载正确)
├── testMultiSourceMerge
│   (准备 user + project + local 三层配置文件，验证合并)
├── testConfigWatchReload
│   (修改配置文件，验证自动 reload)
├── testMissingConfigFiles
│   (配置文件不存在时使用默认值)
└── testMalformedJson
    (JSON 格式错误时优雅降级)
```

### 4.3 Compatibility Tests

```
TypeScriptCompatibilityTest
├── testReadTypeScriptGlobalConfig
│   (读取 TS 版 ~/.claude/config.json 样例)
├── testReadTypeScriptSettingsJson
│   (读取 TS 版 .claude/settings.json 样例)
├── testWriteSettingsJsonCompatible
│   (写入的 settings.json 能被 TS 版读取)
└── testHookRuleCompatible
    (Hook 配置格式完全兼容)
```

### 4.4 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **配置文件兼容性** | 使用 TS 版真实配置文件作为 test fixtures | JUnit + AssertJ |
| **合并优先级** | 参数化测试覆盖所有 source 组合 | @ParameterizedTest |
| **路径跨平台** | 在 Linux/macOS 路径下测试 | CI multi-platform |
| **JSON 格式** | 对比 Java 输出与 TS 版输出 | jsonassert |
| **容错性** | 注入异常配置文件，验证降级 | JUnit |

### 4.5 Acceptance Criteria

- [ ] 可正确读取 TS 版 `settings.json` 和 `config.json`
- [ ] 写出的配置文件可被 TS 版正确读取
- [ ] 6 层配置源的优先级合并正确
- [ ] 缺失配置文件时使用默认值，不抛异常
- [ ] JSON 格式错误时优雅降级（日志警告，返回空配置）
- [ ] Hook 规则格式完全兼容
- [ ] MCP 服务器配置格式完全兼容
- [ ] 权限规则格式完全兼容
