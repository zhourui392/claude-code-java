# Module 01: claude-core - Core Domain Model

## 1. Overview

核心领域模型模块，定义所有共享的类型、接口和值对象。**无外部框架依赖**（仅 JDK + Jackson annotations）。

## 2. Package Structure

```
com.claudecode.core/
├── message/
│   ├── Message.java              # Sealed interface
│   ├── MessageType.java          # Enum
│   ├── UserMessage.java          # Record
│   ├── AssistantMessage.java     # Record
│   ├── SystemMessage.java        # Sealed interface (子类型)
│   ├── AttachmentMessage.java    # Record
│   ├── ProgressMessage.java      # Record
│   ├── ContentBlock.java         # Sealed interface (text/tool_use/tool_result/thinking)
│   ├── ToolUseBlock.java         # Record
│   ├── ToolResultBlock.java      # Record
│   ├── TextBlock.java            # Record
│   ├── ThinkingBlock.java        # Record
│   └── Usage.java                # Record (token usage)
│
├── tool/
│   ├── Tool.java                 # Interface<I, O>
│   ├── ToolResult.java           # Record<O>
│   ├── ToolContext.java          # Execution context
│   ├── ToolRegistry.java         # Interface
│   ├── ToolProgress.java         # Record
│   ├── ToolCallProgress.java     # Functional interface (callback)
│   ├── ValidationResult.java     # Sealed interface
│   └── ToolMetadata.java         # Record (name, description, schema, flags)
│
├── permission/
│   ├── PermissionResult.java     # Sealed interface (Allow/Deny/Ask)
│   ├── PermissionMode.java       # Enum
│   ├── PermissionRule.java       # Record
│   ├── PermissionRuleSource.java # Enum
│   ├── PermissionContext.java    # Record
│   └── ToolPermissionContext.java # Record
│
├── config/
│   ├── ConfigKey.java            # Generic config key
│   ├── GlobalConfig.java         # Record
│   ├── ProjectConfig.java        # Record
│   ├── SettingsSource.java       # Enum
│   └── ModelSetting.java         # Record
│
├── session/
│   ├── SessionId.java            # Value object (UUID wrapper)
│   ├── SessionState.java         # Mutable session state
│   ├── CostState.java            # Record (cost tracking)
│   └── ModelUsage.java           # Record
│
├── context/
│   ├── SystemPromptBlock.java    # Record
│   ├── QuerySource.java          # Enum
│   └── ContextMetadata.java      # Record
│
├── provider/
│   ├── ApiProvider.java          # Enum (FIRST_PARTY, BEDROCK, VERTEX, FOUNDRY)
│   └── ProviderConfig.java       # Record
│
└── exception/
    ├── ClaudeException.java      # Base sealed class
    ├── ApiException.java         # API errors
    ├── ToolExecutionException.java
    ├── PermissionDeniedException.java
    ├── SessionException.java
    ├── ConfigException.java
    └── CompactionException.java
```

## 3. Key Type Definitions

### 3.1 Message Hierarchy

```java
/**
 * 所有消息类型的顶层 sealed interface。
 * 对应 TS 版 src/types/message.ts 的 Message union type。
 */
public sealed interface Message permits
    UserMessage, AssistantMessage, SystemMessage,
    AttachmentMessage, ProgressMessage {

    UUID uuid();
    MessageType type();
    Instant timestamp();
}

public record UserMessage(
    UUID uuid,
    Instant timestamp,
    List<ContentBlock> content,
    // tool_result 块（当消息包含工具结果时）
    String toolUseResult,
    UUID sourceToolAssistantUUID
) implements Message {
    public MessageType type() { return MessageType.USER; }
}

public record AssistantMessage(
    UUID uuid,
    Instant timestamp,
    String requestId,
    List<ContentBlock> content,
    String stopReason,     // "end_turn" | "tool_use" | "max_tokens"
    Usage usage,
    String model,
    String apiError,       // null if no error
    double costUSD
) implements Message {
    public MessageType type() { return MessageType.ASSISTANT; }
}

/**
 * 系统消息有多种子类型。
 */
public sealed interface SystemMessage extends Message permits
    SystemInfoMessage,
    SystemCompactBoundaryMessage,
    SystemApiErrorMessage,
    SystemLocalCommandMessage {

    String subtype();
}

public record SystemCompactBoundaryMessage(
    UUID uuid,
    Instant timestamp,
    String summary,
    long tokensSaved
) implements SystemMessage {
    public MessageType type() { return MessageType.SYSTEM; }
    public String subtype() { return "compact_boundary"; }
}
```

### 3.2 Content Blocks

```java
public sealed interface ContentBlock permits
    TextBlock, ToolUseBlock, ToolResultBlock, ThinkingBlock, ImageBlock {

    String type();
}

public record TextBlock(String text) implements ContentBlock {
    public String type() { return "text"; }
}

public record ToolUseBlock(
    String id,
    String name,
    JsonNode input    // Raw JSON input (parsed lazily)
) implements ContentBlock {
    public String type() { return "tool_use"; }
}

public record ToolResultBlock(
    String toolUseId,
    String content,
    boolean isError
) implements ContentBlock {
    public String type() { return "tool_result"; }
}

public record ThinkingBlock(
    String thinking,
    String signature
) implements ContentBlock {
    public String type() { return "thinking"; }
}
```

### 3.3 Tool Interface

```java
/**
 * 工具接口，所有工具必须实现。
 * 对应 TS 版 src/Tool.ts 的 Tool type。
 *
 * @param <I> 输入类型（对应 Zod schema 的 Java POJO）
 * @param <O> 输出类型
 */
public interface Tool<I, O> {

    /** 工具名称，用于 API tool_use.name 匹配 */
    String name();

    /** 工具别名（可选） */
    default List<String> aliases() { return List.of(); }

    /** 工具描述，用于 API 提示 */
    String description(ToolContext context);

    /** JSON Schema 格式的输入定义 */
    JsonSchema inputSchema();

    /** 系统提示中的工具说明文本 */
    String prompt(ToolContext context);

    // --- 执行 ---

    /** 执行工具，返回结果 */
    ToolResult<O> execute(I input, ToolContext context, ToolCallProgress<O> onProgress);

    /** 解析原始 JSON 为输入类型 */
    I parseInput(JsonNode rawInput);

    /** 验证输入合法性 */
    default ValidationResult validateInput(I input, ToolContext context) {
        return ValidationResult.valid();
    }

    // --- 权限 ---

    /** 工具级权限检查 */
    default PermissionResult checkPermission(I input, PermissionContext context) {
        return PermissionResult.allow();
    }

    /** 构造权限匹配函数（用于 hook 匹配） */
    default Predicate<String> permissionMatcher(I input) {
        return pattern -> name().equals(pattern);
    }

    // --- 元数据 ---

    /** 是否启用 */
    default boolean isEnabled() { return true; }

    /** 是否只读 */
    default boolean isReadOnly(I input) { return false; }

    /** 是否可并行执行 */
    default boolean isConcurrencySafe(I input) { return false; }

    /** 是否破坏性操作 */
    default boolean isDestructive(I input) { return false; }

    /** 获取关联文件路径 */
    default Optional<String> getPath(I input) { return Optional.empty(); }

    /** 活动描述（用于进度显示） */
    default Optional<String> getActivityDescription(I input) { return Optional.empty(); }

    /** 最大结果大小（字符数） */
    default int maxResultSizeChars() { return 100_000; }
}
```

### 3.4 Tool Result

```java
public record ToolResult<O>(
    O data,
    List<Message> newMessages,        // 工具可能产生的额外消息
    ContextModifier contextModifier,  // 上下文修改器（如 compact boundary）
    boolean isError
) {
    public static <O> ToolResult<O> success(O data) {
        return new ToolResult<>(data, List.of(), null, false);
    }

    public static <O> ToolResult<O> error(O data) {
        return new ToolResult<>(data, List.of(), null, true);
    }
}
```

### 3.5 Permission Types

```java
public sealed interface PermissionResult permits
    PermissionResult.Allow,
    PermissionResult.Deny,
    PermissionResult.Ask {

    record Allow(JsonNode updatedInput) implements PermissionResult {
        public static Allow of() { return new Allow(null); }
    }

    record Deny(String message, String reason) implements PermissionResult {}

    record Ask(
        String message,
        List<String> suggestions
    ) implements PermissionResult {}

    static PermissionResult allow() { return Allow.of(); }
    static PermissionResult deny(String message) { return new Deny(message, null); }
}

public enum PermissionMode {
    DEFAULT("default"),
    PLAN("plan"),
    BYPASS_PERMISSIONS("bypassPermissions"),
    ACCEPT_EDITS("acceptEdits"),
    DONT_ASK("dontAsk");

    private final String value;
    PermissionMode(String value) { this.value = value; }
    public String value() { return value; }
}

public record PermissionRule(
    PermissionRuleSource source,
    String behavior,    // "allow" | "deny" | "ask"
    String toolName,
    String ruleContent  // 可选的匹配模式
) {}

public enum PermissionRuleSource {
    USER_SETTINGS, PROJECT_SETTINGS, LOCAL_SETTINGS,
    FLAG_SETTINGS, POLICY_SETTINGS, CLI_ARG, COMMAND, SESSION
}
```

### 3.6 Usage & Cost

```java
public record Usage(
    long inputTokens,
    long outputTokens,
    long cacheReadInputTokens,
    long cacheCreationInputTokens
) {
    public static final Usage EMPTY = new Usage(0, 0, 0, 0);

    public Usage add(Usage other) {
        return new Usage(
            inputTokens + other.inputTokens,
            outputTokens + other.outputTokens,
            cacheReadInputTokens + other.cacheReadInputTokens,
            cacheCreationInputTokens + other.cacheCreationInputTokens
        );
    }

    public long totalTokens() {
        return inputTokens + outputTokens;
    }
}

public record ModelUsage(
    long inputTokens,
    long outputTokens,
    long cacheReadInputTokens,
    long cacheCreationInputTokens,
    long webSearchRequests,
    double costUSD,
    long contextWindow,
    long maxOutputTokens
) {}

public record CostState(
    double totalCostUSD,
    long totalAPIDurationMs,
    long totalToolDurationMs,
    Map<String, ModelUsage> modelUsage
) {}
```

## 4. TDD Test Plan

### 4.1 Test Categories

#### Unit Tests (per class)

```
MessageTest
├── testUserMessageCreation
├── testAssistantMessageCreation
├── testSystemMessageSubtypes
├── testContentBlockTypes
├── testUsageAccumulation
└── testMessageSerialization (Jackson roundtrip)

ToolResultTest
├── testSuccessResult
├── testErrorResult
├── testResultWithNewMessages
└── testResultWithContextModifier

PermissionResultTest
├── testAllowResult
├── testDenyResult
├── testAskResult
├── testPatternMatching (sealed interface exhaustiveness)

PermissionRuleTest
├── testRuleCreation
├── testSourcePriority
├── testRuleBehaviors
└── testRuleContentMatching

UsageTest
├── testEmptyUsage
├── testUsageAddition
├── testTotalTokenCount
├── testCostCalculation

SessionIdTest
├── testCreation
├── testEquality
├── testSerialization
└── testFromString

CostStateTest
├── testInitialState
├── testAccumulateCost
├── testModelUsageTracking
└── testTotalCostFormatting
```

#### Serialization Tests (JSON compatibility)

```
MessageSerializationTest
├── testUserMessageToJson
├── testAssistantMessageToJson
├── testSystemMessageToJson
├── testToolUseBlockToJson
├── testToolResultBlockToJson
├── testCompatWithTypeScriptFormat (读取 TS 版产生的 JSON)
├── testDeserializeFromTypeScriptSession (读取 JSONL 会话文件)
└── testRoundTrip (serialize → deserialize 等价性)
```

#### Contract Tests (接口行为)

```
ToolContractTest
├── testNameNotNull
├── testInputSchemaValid
├── testExecuteReturnsResult
├── testValidateInputCalledBeforeExecute
├── testCheckPermissionCalledBeforeExecute
├── testIsReadOnlyConsistency
└── testIsConcurrencySafeConsistency
```

### 4.2 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **Type safety** | 编译时检查 sealed interface 穷举 | javac |
| **JSON 兼容性** | 读取 TS 版产生的 session JSONL 文件 | 自定义 compatibility test |
| **序列化对称性** | Serialize → Deserialize roundtrip | Jackson + AssertJ |
| **接口契约** | Abstract test class for Tool interface | JUnit 5 |
| **不可变性** | Record types + Collections.unmodifiable | 编译时 + SpotBugs |

### 4.3 Acceptance Criteria

- [ ] 所有 Message 类型可正确序列化为 JSON（兼容 TS 版格式）
- [ ] 所有 Message 类型可从 TS 版 JSONL 反序列化
- [ ] Tool interface 满足所有契约测试
- [ ] PermissionResult sealed interface 可在 switch 中穷举
- [ ] Usage 累加逻辑与 TS 版一致
- [ ] CostState 计算与 TS 版一致
- [ ] 无外部框架依赖（仅 Jackson annotations）
