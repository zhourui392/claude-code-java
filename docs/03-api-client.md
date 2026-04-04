# Module 03: claude-api - API Client Layer

## 1. Overview

多 Provider API 客户端，支持流式响应处理、重试与降级。对应 TS 版 `src/services/api/` 目录。

**对应原始文件：**
- `src/services/api/claude.ts` (~126K lines) — 核心 API 客户端（queryModel、paramsFromContext）
- `src/services/api/client.ts` — 客户端工厂（getAnthropicClient），内联各 Provider 的认证逻辑
- `src/services/api/withRetry.ts` — 重试逻辑（含认证错误恢复、fast mode 降级、529 处理）
- `src/services/api/errors.ts` — 错误处理
- `src/utils/auth.ts` — 认证管理（API key 多源解析）
- `src/utils/model/providers.ts` — Provider 类型检测

## 2. Package Structure

```
com.claudecode.api/
├── ClaudeApiClient.java          # 主 API 客户端
├── ApiClientFactory.java         # 多 Provider 客户端工厂（对应 getAnthropicClient）
│
├── request/
│   ├── MessageRequest.java       # API 请求构建
│   ├── MessageRequestBuilder.java # Builder pattern（对应 paramsFromContext）
│   ├── SystemPromptBuilder.java  # System prompt 构建
│   ├── ToolSchema.java           # Tool → API schema 转换
│   └── BetaHeaders.java         # Beta feature headers
│
├── streaming/
│   ├── StreamConsumer.java       # 流式事件消费接口
│   ├── StreamEventProcessor.java # SSE 事件处理器
│   ├── StreamEvent.java          # 流式事件类型 (sealed)
│   ├── StreamWatchdog.java       # 流式超时监控
│   └── ContentBlockAccumulator.java # 内容块累积器
│
├── retry/
│   ├── RetryPolicy.java          # 重试策略（对应 withRetry）
│   ├── BackoffStrategy.java      # 退避策略
│   └── ErrorClassifier.java      # 错误分类器（含认证错误识别）
│
├── provider/
│   ├── ApiProviderStrategy.java  # Provider 策略接口
│   ├── AnthropicDirectProvider.java  # Anthropic 直连（API key）
│   ├── BedrockProvider.java      # AWS Bedrock（AWS STS 或 Bearer Token）
│   ├── VertexProvider.java       # Google Vertex（GCP 凭证）
│   └── FoundryProvider.java      # Azure Foundry（Azure AD 或 API key）
│
└── error/
    ├── ApiError.java             # API 错误基类
    ├── ApiErrorCategory.java     # 错误分类枚举（含 AUTH_RETRY）
    ├── CannotRetryError.java     # 重试耗尽错误
    └── FallbackTriggeredError.java # 降级触发错误
```

注意：TS 版没有独立的 `auth/` 包。认证逻辑分布在：
- `client.ts` 的 `getAnthropicClient()` 中（各 Provider 内联认证）
- `auth.ts` 中（API key 多源解析）
- `withRetry.ts` 中（认证错误恢复）

## 3. Key Designs

### 3.1 认证体系

仅支持 API key 认证。TS 版的认证逻辑嵌入在客户端创建流程中，不是独立抽象。

#### 3.1.1 API Key 解析

```java
/**
 * API key 来源优先级（对应 TS getAnthropicApiKeyWithSource）：
 * 1. ANTHROPIC_API_KEY 环境变量
 * 2. File descriptor（CLAUDE_CODE_API_KEY_FILE_DESCRIPTOR）
 * 3. apiKeyHelper（settings.json 中配置的外部命令）
 * 4. config 文件中存储的 key
 */
public class AuthResolver {

    public record ApiKeyResolution(String key, ApiKeySource source) {}

    public enum ApiKeySource {
        ANTHROPIC_API_KEY,     // 环境变量
        API_KEY_HELPER,        // apiKeyHelper 外部命令
        LOGIN_MANAGED_KEY,     // /login 写入的 key
        NONE
    }
}
```

### 3.2 客户端工厂

```java
/**
 * 多 Provider 客户端工厂。
 * 对应 TS 版 getAnthropicClient()（src/services/api/client.ts）。
 *
 * TS 实现是一个函数，根据环境变量分支创建不同 SDK 客户端：
 * - CLAUDE_CODE_USE_BEDROCK → AnthropicBedrock
 * - CLAUDE_CODE_USE_VERTEX  → AnthropicVertex
 * - CLAUDE_CODE_USE_FOUNDRY → AnthropicFoundry
 * - 否则                    → Anthropic（直连）
 *
 * 每个分支内联处理各自的认证逻辑，不共享认证抽象。
 */
public class ApiClientFactory {

    /**
     * 创建 API 客户端。
     * 每次重试时可能重新创建（401/403 认证错误后刷新凭证）。
     */
    public ApiProviderStrategy createProvider(ProviderConfig config) {
        return switch (config.provider()) {
            case FIRST_PARTY -> createDirectProvider(config);
            case BEDROCK -> createBedrockProvider(config);
            case VERTEX -> createVertexProvider(config);
            case FOUNDRY -> createFoundryProvider(config);
        };
    }

    /**
     * Anthropic 直连。
     * 认证方式：API key（ANTHROPIC_API_KEY 环境变量或其他来源）。
     */
    private ApiProviderStrategy createDirectProvider(ProviderConfig config) {
        return new AnthropicDirectProvider(
            config.apiKey(),
            config.apiUrl(),
            config.customHeaders()
        );
    }
}
```

### 3.3 各 Provider 认证详解

#### Anthropic 直连（FIRST_PARTY）

```java
/**
 * Anthropic 直连 Provider。
 * 对应 TS 版 client.ts getAnthropicClient()。
 *
 * 认证：API key（通过 x-api-key header）
 */
public class AnthropicDirectProvider implements ApiProviderStrategy {
    private final String apiKey;
    private final String baseUrl;
    private final Map<String, String> defaultHeaders;

    @Override
    public Object createClient(int attempt) {
        var config = new HashMap<String, Object>();
        config.put("apiKey", apiKey);
        config.put("baseUrl", baseUrl);
        config.put("headers", buildHeaders());
        config.put("maxRetries", 0);    // 手动重试（RetryPolicy 管理）
        config.put("timeoutSeconds", 600);
        return config;
    }

    /**
     * 构建请求 headers。
     * 对应 TS 版 defaultHeaders 构建（client.ts 第 105-116 行）。
     */
    private Map<String, String> buildHeaders() {
        var headers = new HashMap<>(defaultHeaders);
        headers.put("x-app", "cli");
        headers.put("x-client-request-id", UUID.randomUUID().toString());
        // TS 还包含：
        // - X-Claude-Code-Session-Id
        // - x-claude-remote-container-id (远程会话)
        // - x-claude-remote-session-id (远程会话)
        // - x-client-app (SDK 消费者标识)
        // - x-anthropic-additional-protection (可选)
        return headers;
    }
}
```

#### AWS Bedrock

```java
/**
 * AWS Bedrock Provider。
 * 对应 TS 版 client.ts 第 153-189 行。
 *
 * 认证方式（3 种，按优先级）：
 * 1. Bearer Token：AWS_BEARER_TOKEN_BEDROCK 环境变量
 *    → skipAuth=true + Authorization: Bearer header
 * 2. AWS STS 凭证：通过 refreshAndGetAwsCredentials() 获取
 *    → awsAccessKey + awsSecretKey + awsSessionToken
 * 3. 跳过认证：CLAUDE_CODE_SKIP_BEDROCK_AUTH=true（测试/代理场景）
 *    → skipAuth=true
 *
 * Region 选择：
 * - 默认使用 AWS_REGION 或 AWS_DEFAULT_REGION（默认 us-east-1）
 * - 小模型可用 ANTHROPIC_SMALL_FAST_MODEL_AWS_REGION 覆盖
 *
 * 凭证刷新：
 * - TS 版在 withRetry 中检测 Bedrock 认证错误（CredentialsProviderError 或 403）
 * - 触发 clearAwsCredentialsCache() 后创建新客户端
 */
public class BedrockProvider implements ApiProviderStrategy {
    private final String region;
    private final String bearerToken;      // AWS_BEARER_TOKEN_BEDROCK
    private final AwsCredentials credentials; // STS 凭证

    @Override
    public Object createClient(int attempt) {
        var config = new HashMap<String, Object>();
        config.put("region", region);
        if (bearerToken != null) {
            config.put("skipAuth", true);
            config.put("authorizationHeader", "Bearer " + bearerToken);
        } else if (credentials != null) {
            config.put("awsAccessKey", credentials.accessKeyId());
            config.put("awsSecretKey", credentials.secretAccessKey());
            config.put("awsSessionToken", credentials.sessionToken());
        }
        return config;
    }
}
```

#### Google Vertex AI

```java
/**
 * Google Vertex AI Provider。
 * 对应 TS 版 client.ts 第 221-297 行。
 *
 * 认证：
 * - 通过 google-auth-library 的 GoogleAuth 获取 GCP 凭证
 * - scope: https://www.googleapis.com/auth/cloud-platform
 * - 跳过认证：CLAUDE_CODE_SKIP_VERTEX_AUTH=true（测试/代理场景）
 *
 * Project ID 解析优先级：
 * 1. GCLOUD_PROJECT / GOOGLE_CLOUD_PROJECT 环境变量
 * 2. GOOGLE_APPLICATION_CREDENTIALS 中的 project_id
 * 3. gcloud CLI config
 * 4. ANTHROPIC_VERTEX_PROJECT_ID（备用，防止 12s metadata server 超时）
 *
 * Region 选择（逐模型指定）：
 * - VERTEX_REGION_CLAUDE_3_5_HAIKU / VERTEX_REGION_CLAUDE_HAIKU_4_5 等
 * - CLOUD_ML_REGION（全局默认）
 * - 回退 us-east5
 *
 * 凭证刷新：
 * - TS 版 refreshGcpCredentialsIfNeeded() 在创建客户端前检查凭证过期
 * - withRetry 中检测 Vertex 认证错误（google-auth-library 异常 或 401）
 * - 触发 clearGcpCredentialsCache() 后创建新客户端
 */
public class VertexProvider implements ApiProviderStrategy {
    private final String region;
    private final String projectId;

    @Override
    public Object createClient(int attempt) {
        var config = new HashMap<String, Object>();
        config.put("region", region);
        config.put("projectId", projectId);
        return config;
    }
}
```

#### Azure Foundry

```java
/**
 * Azure Foundry Provider。
 * 对应 TS 版 client.ts 第 191-219 行。
 *
 * 认证方式（2 种）：
 * 1. API key：ANTHROPIC_FOUNDRY_API_KEY 环境变量（SDK 自动读取）
 * 2. Azure AD：通过 DefaultAzureCredential + getBearerTokenProvider
 *    → scope: https://cognitiveservices.azure.com/.default
 * 3. 跳过认证：CLAUDE_CODE_SKIP_FOUNDRY_AUTH=true（测试/代理场景）
 *
 * Endpoint：
 * - ANTHROPIC_FOUNDRY_RESOURCE → https://{resource}.services.ai.azure.com/anthropic/v1/messages
 * - 或 ANTHROPIC_FOUNDRY_BASE_URL 直接指定
 */
public class FoundryProvider implements ApiProviderStrategy {
    private final String apiKey;
    private final AzureAdTokenProvider tokenProvider;

    @Override
    public Object createClient(int attempt) {
        var config = new HashMap<String, Object>();
        if (apiKey != null) {
            config.put("apiKey", apiKey);
        }
        if (tokenProvider != null) {
            config.put("azureADTokenProvider", tokenProvider);
        }
        return config;
    }
}
```

### 3.4 ClaudeApiClient

```java
public class ClaudeApiClient {
    private final ApiProviderStrategy provider;
    private final RetryPolicy retryPolicy;
    private final StreamWatchdog watchdog;

    /**
     * 流式查询 API。
     * 对应 TS 版 queryModelWithStreaming()。
     *
     * @return Iterator 模拟 AsyncGenerator 行为
     */
    public StreamIterator<StreamEvent> streamMessages(MessageRequest request) {
        return new StreamIterator<>(() -> {
            var retryCtx = new RetryContext(retryPolicy);
            return retryCtx.executeWithRetry(attempt -> {
                var client = provider.createClient(attempt);
                var stream = client.messages().stream(request.toParams());
                return processStream(stream, request);
            });
        });
    }

    /**
     * 非流式查询（同步等待完整响应）。
     * 对应 TS 版 queryModelWithoutStreaming()。
     */
    public AssistantMessage sendMessage(MessageRequest request) {
        var iterator = streamMessages(request);
        AssistantMessage last = null;
        while (iterator.hasNext()) {
            var event = iterator.next();
            if (event instanceof StreamEvent.AssistantMessageEvent e) {
                last = e.message();
            }
        }
        return last;
    }
}
```

### 3.5 MessageRequest Builder

```java
public class MessageRequestBuilder {

    private List<Message> messages;
    private String systemPrompt;
    private List<ToolSchema> tools;
    private String model;
    private int maxTokens = 16384;
    private ThinkingConfig thinking;
    private String speed;           // "fast" | null
    private Set<String> betas = new LinkedHashSet<>();
    private Map<String, Object> extraBody = new HashMap<>();

    /**
     * 从 ToolUseContext 构建完整请求参数。
     * 对应 TS 版 paramsFromContext()。
     */
    public MessageRequest build() {
        // 1. Normalize messages
        var normalizedMessages = normalizeMessagesForAPI(messages);

        // 2. Build system prompt blocks
        var systemBlocks = buildSystemPromptBlocks(systemPrompt);

        // 3. Convert tools to API schema
        var toolSchemas = tools.stream()
            .map(ToolSchema::toApiTool)
            .toList();

        // 4. Add beta headers based on context
        addContextualBetas();

        // 5. Build params
        return new MessageRequest(
            model, normalizedMessages, systemBlocks,
            toolSchemas, maxTokens, thinking, speed,
            List.copyOf(betas), Map.copyOf(extraBody)
        );
    }

    private void addContextualBetas() {
        if (tools.stream().anyMatch(ToolSchema::isDeferred))
            betas.add("tool-search-2025-04-15");
        if (thinking != null)
            betas.add("interleaved-thinking-2025-05-14");
        // ... 其他 beta headers
    }
}
```

### 3.6 Streaming Event Processing

```java
/**
 * SSE 流式事件的类型层次。
 * 对应 TS 版 BetaRawMessageStreamEvent。
 */
public sealed interface StreamEvent permits
    StreamEvent.MessageStart,
    StreamEvent.ContentBlockStart,
    StreamEvent.ContentBlockDelta,
    StreamEvent.ContentBlockStop,
    StreamEvent.MessageDelta,
    StreamEvent.MessageStop,
    StreamEvent.AssistantMessageEvent,
    StreamEvent.ErrorEvent {

    record MessageStart(String messageId, Usage usage) implements StreamEvent {}

    record ContentBlockStart(int index, ContentBlock block) implements StreamEvent {}

    record ContentBlockDelta(int index, String type, String text) implements StreamEvent {}

    record ContentBlockStop(int index) implements StreamEvent {}

    record MessageDelta(String stopReason, Usage usage) implements StreamEvent {}

    record MessageStop() implements StreamEvent {}

    /** 从 content blocks 累积出的完整 AssistantMessage */
    record AssistantMessageEvent(AssistantMessage message) implements StreamEvent {}

    record ErrorEvent(ApiError error) implements StreamEvent {}
}

/**
 * 处理 SSE 事件流，累积 content blocks。
 * 对应 TS 版 streaming event loop (claude.ts lines 1941-2305)。
 */
public class StreamEventProcessor {
    private final ContentBlockAccumulator accumulator = new ContentBlockAccumulator();
    private Usage currentUsage = Usage.EMPTY;
    private String stopReason;
    private long ttfbMs = -1;
    private final long startTime = System.nanoTime();

    /**
     * 处理单个 SSE event，返回要向上层 yield 的事件。
     */
    public List<StreamEvent> process(RawStreamEvent raw) {
        var results = new ArrayList<StreamEvent>();

        switch (raw) {
            case RawStreamEvent.MessageStart e -> {
                currentUsage = Usage.from(e.usage());
                if (ttfbMs < 0) ttfbMs = elapsedMs();
                results.add(new StreamEvent.MessageStart(e.id(), currentUsage));
            }
            case RawStreamEvent.ContentBlockStart e -> {
                accumulator.startBlock(e.index(), e.contentBlock());
                results.add(new StreamEvent.ContentBlockStart(e.index(), e.contentBlock()));
            }
            case RawStreamEvent.ContentBlockDelta e -> {
                accumulator.appendDelta(e.index(), e.delta());
                results.add(new StreamEvent.ContentBlockDelta(
                    e.index(), e.delta().type(), e.delta().text()));
            }
            case RawStreamEvent.ContentBlockStop e -> {
                var block = accumulator.finishBlock(e.index());
                results.add(new StreamEvent.ContentBlockStop(e.index()));
                // 如果是完整的 tool_use 或 text block，yield AssistantMessage
                if (block != null) {
                    var msg = buildAssistantMessage(block);
                    results.add(new StreamEvent.AssistantMessageEvent(msg));
                }
            }
            case RawStreamEvent.MessageDelta e -> {
                stopReason = e.stopReason();
                currentUsage = currentUsage.add(Usage.from(e.usage()));
                // 更新最后一条消息的 usage
                results.add(new StreamEvent.MessageDelta(stopReason, currentUsage));
            }
            case RawStreamEvent.MessageStop e -> {
                results.add(new StreamEvent.MessageStop());
            }
        }
        return results;
    }
}

/**
 * 累积 content_block_delta 中的 JSON 字符串片段。
 * Tool input 通过 input_json_delta 增量发送，需要累积后解析。
 */
public class ContentBlockAccumulator {
    private final Map<Integer, StringBuilder> jsonBuffers = new HashMap<>();
    private final Map<Integer, ContentBlock> startBlocks = new HashMap<>();

    public void startBlock(int index, ContentBlock block) {
        startBlocks.put(index, block);
        if (block instanceof ToolUseBlock) {
            jsonBuffers.put(index, new StringBuilder());
        }
    }

    public void appendDelta(int index, Delta delta) {
        if (delta instanceof InputJsonDelta jsonDelta) {
            jsonBuffers.get(index).append(jsonDelta.partialJson());
        }
        // text_delta, thinking_delta 类似处理
    }

    public ContentBlock finishBlock(int index) {
        var start = startBlocks.remove(index);
        if (start instanceof ToolUseBlock toolUse) {
            var json = jsonBuffers.remove(index).toString();
            var input = parseJsonSafe(json);
            return new ToolUseBlock(toolUse.id(), toolUse.name(), input);
        }
        return start;
    }
}
```

### 3.7 重试策略

```java
/**
 * 重试策略。
 * 对应 TS 版 src/services/api/withRetry.ts 的 withRetry()。
 *
 * TS 常量：
 *   DEFAULT_MAX_RETRIES = 10
 *   MAX_529_RETRIES = 3
 *   BASE_DELAY_MS = 500
 *   FLOOR_OUTPUT_TOKENS = 3000
 *
 * TS 重试逻辑核心：
 * 1. 认证错误恢复：401 → 清除 API key 缓存 → 创建新客户端 → 重试
 * 2. 429/529/503 → 指数退避重试
 * 3. 连续 529 → 达到 MAX_529_RETRIES 后触发模型降级（FallbackTriggeredError）
 * 4. 400 context overflow → 减小 max_tokens 后重试
 * 5. Fast mode 降级：429/529 时根据 retry-after 决定是等待还是切换到标准速度
 * 6. AWS/GCP 凭证错误 → 清除凭证缓存 → 创建新客户端 → 重试
 */
public class RetryPolicy {

    public static final int DEFAULT_MAX_RETRIES = 10;
    public static final int DEFAULT_MAX_CONSECUTIVE_529 = 3;
    public static final long BASE_DELAY_MS = 500;

    private final int maxRetries;
    private final int maxConsecutive529;
    private final BackoffStrategy backoff;
    private final String fallbackModel;

    /**
     * 带重试的执行。
     * 使用 Iterator 模拟 AsyncGenerator（可在重试等待期间 yield 状态消息）。
     *
     * 重试循环关键行为（匹配 TS withRetry）：
     * - 首次请求或认证错误后：重新创建客户端
     * - 401 → clearApiKeyHelperCache() → 新客户端
     * - Bedrock 认证错误（CredentialsProviderError 或 403）→ clearAwsCredentialsCache() → 新客户端
     * - Vertex 认证错误（google-auth-library 异常 或 401）→ clearGcpCredentialsCache() → 新客户端
     * - 重试间 yield SystemAPIErrorMessage 向 UI 报告重试状态
     */
    public <T> RetryIterator<T> executeWithRetry(
            RetryableOperation<T> operation) {

        return new RetryIterator<>() {
            private int attempt = 1;     // 1-based, matching TS
            private int consecutive529 = 0;

            @Override
            public T execute() throws ApiException {
                Object client = null;
                ApiException lastError = null;

                while (attempt <= maxRetries + 1) {
                    // 认证错误后需要创建新客户端（对应 TS: if (client === null || 401/403/...)）
                    boolean needNewClient = (client == null)
                        || (lastError != null && isAuthError(lastError))
                        || (lastError != null && isCloudAuthError(lastError));

                    if (needNewClient) {
                        // 如果是 401/403，先刷新 token
                        if (lastError != null) {
                            handleAuthErrorRefresh(lastError);
                        }
                        client = createFreshClient(attempt);
                    }

                    try {
                        return operation.apply(attempt++);
                    } catch (ApiException e) {
                        lastError = e;
                        var decision = shouldRetry(e, attempt - 1, consecutive529);

                        switch (decision) {
                            case RetryDecision.AuthRetry a -> {
                                // 不需要延迟，直接用新客户端重试
                            }
                            case RetryDecision.Retry r -> {
                                if (ErrorClassifier.is529Error(e)) consecutive529++;
                                yieldRetryMessage(attempt - 1, r.delayMs(), e);
                                Thread.sleep(r.delayMs());
                            }
                            case RetryDecision.ContextOverflow co -> {
                                // 减小 max_tokens 后重试（不增加 attempt 计数）
                                adjustMaxTokens(e);
                            }
                            case RetryDecision.Fallback f -> {
                                throw new FallbackTriggeredError(f.model(), e);
                            }
                            case RetryDecision.NoRetry n -> {
                                throw new CannotRetryError(e);
                            }
                        }
                    }
                }
                throw new CannotRetryError(lastError);
            }
        };
    }
}
```

#### 3.7.1 错误分类

```java
/**
 * 错误分类器。
 * 对应 TS 版 shouldRetry() + is529Error() + isBedrockAuthError() + isVertexAuthError()。
 *
 * 关键行为：
 * - 401 是 AUTH_RETRY（清除 API key 缓存后创建新客户端重试）
 * - 408 (timeout) 和 409 (lock timeout) 是可重试的
 * - TS 还检查 x-should-retry header（服务端指示）
 */
public class ErrorClassifier {
    public static ApiErrorCategory classify(ApiException error) {
        return switch (error.statusCode()) {
            case 429, 529, 503 -> ApiErrorCategory.RETRYABLE;
            case 401 -> ApiErrorCategory.AUTH_RETRY;
            case 403 -> ApiErrorCategory.UNRECOVERABLE;
            case 400 -> isContextOverflow(error) ?
                    ApiErrorCategory.CONTEXT_OVERFLOW :
                    ApiErrorCategory.UNRECOVERABLE;
            case 408, 409 -> ApiErrorCategory.RETRYABLE;
            default -> error.statusCode() >= 500 ?
                    ApiErrorCategory.RETRYABLE :
                    ApiErrorCategory.UNRECOVERABLE;
        };
    }

    /** 529 判断也需检查消息体（SDK 有时丢失状态码） */
    public static boolean is529Error(ApiException error) {
        return error.statusCode() == 529 ||
            (error.getMessage() != null &&
             error.getMessage().contains("\"type\":\"overloaded_error\""));
    }
}

/**
 * 错误分类枚举。
 */
public enum ApiErrorCategory {
    RETRYABLE,          // 暂时性错误，可直接重试（429, 529, 503, 408, 409, 5xx）
    AUTH_RETRY,         // 认证错误，清除 API key 缓存后重试（401）
    FALLBACK,           // 需降级到备选模型
    UNRECOVERABLE,      // 不可恢复（大多数 400, 403）
    CONTEXT_OVERFLOW    // 上下文溢出（400 with context overflow message）
}
```

#### 3.7.2 退避策略

```java
/**
 * 退避策略。
 * 匹配 TS 版 getRetryDelay()：
 *   BASE_DELAY_MS = 500
 *   maxDelayMs = 32000 (默认)
 *   jitter = additive only: Math.random() * 0.25 * baseDelay
 *   attempt 是 1-based
 *
 * 公式：
 *   baseDelay = min(500 * 2^(attempt-1), 32000)
 *   jitter = random() * 0.25 * baseDelay
 *   delay = baseDelay + jitter
 *
 * 注意：TS 还支持 retry-after header 覆盖延迟时间
 */
public class BackoffStrategy {
    private static final long DEFAULT_BASE_DELAY_MS = 500;   // TS: BASE_DELAY_MS
    private static final long DEFAULT_MAX_DELAY_MS = 32_000; // TS: maxDelayMs

    public long nextDelay(int attempt) {
        long exponentialDelay = DEFAULT_BASE_DELAY_MS * (1L << (attempt - 1));
        long delay = Math.min(exponentialDelay, DEFAULT_MAX_DELAY_MS);
        long jitter = (long) (Math.random() * 0.25 * delay);
        return delay + jitter;
    }
}
```

### 3.8 Provider Strategy

```java
public interface ApiProviderStrategy {
    /** 创建 API 客户端实例 */
    Object createClient(int attempt);

    /** 获取 Provider 类型 */
    ApiProvider type();

    /** 额外的 beta headers */
    default Set<String> additionalBetas() { return Set.of(); }
}
```

### 3.9 Stream Watchdog

```java
/**
 * 流式响应超时监控。
 * 如果超过 90s 没有收到 chunk，标记为 stall。
 * 对应 TS 版 stream watchdog 逻辑。
 */
public class StreamWatchdog implements AutoCloseable {
    private static final long IDLE_TIMEOUT_MS = 90_000;
    private static final long WARNING_TIMEOUT_MS = 45_000;

    private final ScheduledExecutorService scheduler;
    private volatile long lastChunkTime;
    private volatile boolean stalled;

    public StreamWatchdog(Consumer<String> onWarning, Runnable onTimeout) {
        this.scheduler = Executors.newSingleThreadScheduledExecutor(
            Thread.ofVirtual().name("stream-watchdog").factory());
        this.lastChunkTime = System.currentTimeMillis();

        scheduler.scheduleAtFixedRate(() -> {
            long idle = System.currentTimeMillis() - lastChunkTime;
            if (idle > IDLE_TIMEOUT_MS) {
                stalled = true;
                onTimeout.run();
            } else if (idle > WARNING_TIMEOUT_MS) {
                onWarning.accept("Stream idle for " + (idle / 1000) + "s");
            }
        }, 5, 5, TimeUnit.SECONDS);
    }

    public void recordChunk() {
        lastChunkTime = System.currentTimeMillis();
    }

    public boolean isStalled() { return stalled; }

    @Override
    public void close() { scheduler.shutdownNow(); }
}
```

## 4. 环境变量参考

对应 TS 版 client.ts 顶部注释（第 33-71 行）。

### Direct API
| 环境变量 | 说明 |
|---------|------|
| `ANTHROPIC_API_KEY` | API key（直连认证） |
| `ANTHROPIC_AUTH_TOKEN` | 外部 Bearer token |
| `ANTHROPIC_BASE_URL` | 自定义 API base URL |
| `ANTHROPIC_CUSTOM_HEADERS` | 自定义 headers（换行分隔，`Name: Value` 格式） |

### AWS Bedrock
| 环境变量 | 说明 |
|---------|------|
| `CLAUDE_CODE_USE_BEDROCK` | 启用 Bedrock provider |
| `AWS_REGION` / `AWS_DEFAULT_REGION` | AWS region（默认 us-east-1） |
| `ANTHROPIC_SMALL_FAST_MODEL_AWS_REGION` | 小模型专用 region 覆盖 |
| `AWS_BEARER_TOKEN_BEDROCK` | Bedrock API key（Bearer Token 认证） |
| `CLAUDE_CODE_SKIP_BEDROCK_AUTH` | 跳过认证（测试场景） |

### Google Vertex AI
| 环境变量 | 说明 |
|---------|------|
| `CLAUDE_CODE_USE_VERTEX` | 启用 Vertex provider |
| `ANTHROPIC_VERTEX_PROJECT_ID` | GCP project ID |
| `CLOUD_ML_REGION` | GCP region（全局默认） |
| `VERTEX_REGION_CLAUDE_*` | 逐模型指定 region |
| `GOOGLE_APPLICATION_CREDENTIALS` | GCP 凭证文件路径 |
| `CLAUDE_CODE_SKIP_VERTEX_AUTH` | 跳过认证（测试场景） |

### Azure Foundry
| 环境变量 | 说明 |
|---------|------|
| `CLAUDE_CODE_USE_FOUNDRY` | 启用 Foundry provider |
| `ANTHROPIC_FOUNDRY_RESOURCE` | Azure 资源名 |
| `ANTHROPIC_FOUNDRY_BASE_URL` | 自定义 base URL |
| `ANTHROPIC_FOUNDRY_API_KEY` | Foundry API key |
| `CLAUDE_CODE_SKIP_FOUNDRY_AUTH` | 跳过认证（测试场景） |

### 通用
| 环境变量 | 说明 |
|---------|------|
| `API_TIMEOUT_MS` | 请求超时（毫秒，默认 600000） |
| `CLAUDE_CODE_MAX_RETRIES` | 最大重试次数（默认 10） |

## 5. TDD Test Plan

### 5.1 Unit Tests

```
MessageRequestBuilderTest
├── testBuildBasicRequest
├── testSystemPromptBlocks
├── testToolSchemaConversion
├── testBetaHeadersAddedForToolSearch
├── testBetaHeadersAddedForThinking
├── testMaxTokensDefault
├── testMaxTokensOverride
├── testFastModeSpeed
├── testExtraBodyParams
└── testNormalizeMessages (strip UI-only messages)

StreamEventProcessorTest
├── testMessageStartEvent
├── testContentBlockStartText
├── testContentBlockStartToolUse
├── testContentBlockDeltaText
├── testContentBlockDeltaInputJson
├── testContentBlockStopEmitsMessage
├── testToolUseJsonAccumulation (分片 JSON 累积)
├── testMessageDeltaUsageUpdate
├── testMessageStop
├── testMultipleContentBlocks (text + tool_use 混合)
├── testThinkingBlock
└── testUsageAccumulationAcrossEvents

ContentBlockAccumulatorTest
├── testSimpleTextBlock
├── testToolUseJsonAccumulation
├── testMultipleBlocksParallel
├── testEmptyInput
├── testMalformedJsonHandling
└── testThinkingBlockAccumulation

RetryPolicyTest
├── testNoRetryOnSuccess
├── testRetryOn429
├── testRetryOn529
├── testRetryOn503
├── testRetryOn408Timeout
├── testRetryOn409LockTimeout
├── testAuthRetryOn401
├── testAuthRetryOn403TokenRevoked
├── testNoRetryOn403Other
├── testNoRetryOn400
├── testMaxRetriesExhausted
├── testConsecutive529FallbackTrigger
├── testContextOverflowAdjustsMaxTokens
├── testRetryYieldsStatusMessages
└── test529DetectionByMessageContent

BackoffStrategyTest
├── testDefaultBaseDelay500ms
├── testDefaultMaxDelay32s
├── testExponentialGrowth
├── testAdditiveOnlyJitter
├── test1BasedAttemptNumber
└── testMaxDelayNotExceeded

ErrorClassifierTest
├── testClassify429AsRetryable
├── testClassify529AsRetryable
├── testClassify503AsRetryable
├── testClassify408AsRetryable
├── testClassify409AsRetryable
├── testClassify5xxAsRetryable
├── testClassify401AsAuthRetry
├── testClassify403AsUnrecoverable
├── testClassify400ContextOverflow
├── testClassify400AsUnrecoverable
├── testIs529ErrorByStatusCode
├── testIs529ErrorByMessageContent
└── testIs529ErrorByMessageContent

StreamWatchdogTest
├── testNormalChunkFlow (no timeout)
├── testWarningAfter45s
├── testTimeoutAfter90s
├── testResetOnChunk
└── testCloseStopsScheduler

AnthropicDirectProviderTest
├── testCreateClientWithApiKey
├── testDefaultHeaders
├── testRequestIdHeader
└── testCustomBaseUrl

BedrockProviderTest
├── testCreateClientWithStsCredentials
├── testCreateClientWithBearerToken
├── testCreateClientSkipAuth
└── testRegionConfig

VertexProviderTest
├── testCreateClientWithGcpAuth
├── testCreateClientSkipAuth
├── testProjectIdResolution
└── testRegionPerModel

FoundryProviderTest
├── testCreateClientWithApiKey
├── testCreateClientWithAzureAd
├── testCreateClientSkipAuth
└── testResourceToEndpoint
```

### 5.2 Integration Tests

```
ClaudeApiClientIntegrationTest (使用 WireMock 模拟 API)
├── testStreamMessageSuccess
│   (模拟完整的 SSE 事件序列，验证解析)
├── testStreamMessageWithToolUse
│   (模拟包含 tool_use 的响应)
├── testStreamMessageWithThinking
│   (模拟包含 thinking block 的响应)
├── testStreamMessageRetryOn429
│   (第一次返回 429，第二次成功)
├── testStreamMessageFallbackOn529
│   (连续 529 后降级到 fallback model)
├── testStreamMessageContextOverflow
│   (400 prompt_too_long 后调整参数重试)
├── testSendMessageSync
│   (非流式调用验证)
├── testStreamMessageTimeout
│   (模拟 90s 无响应触发 watchdog)
├── testStreamMessageAuthError401
│   (401 后清除 API key 缓存 → 新客户端 → 重试 → 成功)
└── testStreamMessageAuth403Unrecoverable
    (403 → 不重试，直接失败)

SseParsingIntegrationTest
├── testParseRealSseResponse
│   (使用录制的真实 SSE 响应)
├── testParseMultipleContentBlocks
├── testParseToolUseWithFragmentedJson
│   (JSON 分片到多个 delta 事件)
└── testParseMalformedSse
    (部分损坏的 SSE 流优雅处理)
```

### 5.3 Contract Tests

```
ApiProviderContractTest (每个 Provider 都必须满足)
├── testCreateClientNotNull
├── testTypeCorrect
├── testHeadersIncluded
└── testTimeoutConfigured
```

### 5.4 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **SSE 解析正确性** | 录制真实 API 响应作为 test fixture | WireMock recording |
| **重试行为** | 参数化测试覆盖所有错误码 | @ParameterizedTest |
| **认证错误恢复** | 模拟 401→清除缓存→重试流程 | WireMock |
| **流式事件顺序** | 状态机测试验证事件转换 | JUnit + AssertJ |
| **JSON 累积** | 模拟分片 JSON delta | 手动构造测试数据 |
| **Provider 兼容性** | Contract test 对每个 Provider | Abstract test class |
| **并发安全** | 多线程流式消费 | JUnit + CountDownLatch |
| **超时行为** | 注入人为延迟验证 watchdog | ScheduledExecutor mock |

### 5.5 Acceptance Criteria

- [ ] 可成功调用 Anthropic API 并解析流式响应
- [ ] 支持 API key 认证
- [ ] 401 认证错误后自动清除 API key 缓存并重试
- [ ] tool_use 的分片 JSON 正确累积并解析
- [ ] 429/529/503 错误正确重试（含退避，BASE_DELAY=500ms, maxDelay=32s）
- [ ] 连续 529 后正确触发 fallback 降级（阈值=3）
- [ ] 400 prompt_too_long 正确识别为 CONTEXT_OVERFLOW
- [ ] Stream watchdog 在 90s 无响应后正确触发超时
- [ ] 支持 Anthropic/Bedrock/Vertex/Foundry 四种 Provider 的各自认证
- [ ] 重试期间可向上层报告状态消息
