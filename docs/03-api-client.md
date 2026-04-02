# Module 03: claude-api - API Client Layer

## 1. Overview

多 Provider API 客户端，支持流式响应处理、重试与降级。对应 TS 版 `src/services/api/` 目录。

**对应原始文件：**
- `src/services/api/claude.ts` (~126K lines) — 核心 API 客户端
- `src/services/api/client.ts` — 客户端工厂
- `src/services/api/withRetry.ts` — 重试逻辑
- `src/services/api/errors.ts` — 错误处理
- `src/utils/model/providers.ts` — Provider 配置

## 2. Package Structure

```
com.claudecode.api/
├── ClaudeApiClient.java          # 主 API 客户端
├── ApiClientFactory.java         # 多 Provider 客户端工厂
│
├── request/
│   ├── MessageRequest.java       # API 请求构建
│   ├── MessageRequestBuilder.java # Builder pattern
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
│   ├── RetryPolicy.java          # 重试策略
│   ├── RetryContext.java         # 重试上下文
│   ├── ErrorClassifier.java      # 错误分类器
│   └── BackoffStrategy.java     # 退避策略
│
├── provider/
│   ├── ApiProviderStrategy.java  # Provider 策略接口
│   ├── AnthropicDirectProvider.java  # Anthropic 直连
│   ├── BedrockProvider.java      # AWS Bedrock
│   ├── VertexProvider.java       # Google Vertex
│   └── FoundryProvider.java      # Azure Foundry
│
├── auth/
│   ├── AuthProvider.java         # 认证提供者接口
│   ├── ApiKeyAuth.java           # API Key 认证
│   ├── OAuthAuth.java            # OAuth 认证
│   ├── AwsAuth.java              # AWS STS 认证
│   └── GcpAuth.java              # GCP OAuth 认证
│
└── error/
    ├── ApiError.java             # API 错误基类
    ├── ApiErrorCategory.java     # 错误分类枚举
    ├── RateLimitError.java       # 429 限流
    ├── OverloadError.java        # 529 过载
    ├── ContextOverflowError.java # 上下文溢出
    └── AuthenticationError.java  # 认证错误
```

## 3. Key Designs

### 3.1 ClaudeApiClient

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

### 3.2 MessageRequest Builder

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

### 3.3 Streaming Event Processing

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

### 3.4 Retry Policy

```java
/**
 * 重试策略。
 * 对应 TS 版 src/services/api/withRetry.ts。
 */
public class RetryPolicy {
    private final int maxRetries;                    // default: 10
    private final int maxConsecutive529;              // default: 3
    private final BackoffStrategy backoff;
    private final String fallbackModel;              // 降级模型

    /**
     * 带重试的执行。
     * 使用 Iterator 模拟 AsyncGenerator（可在重试等待期间 yield 状态消息）。
     */
    public <T> RetryIterator<T> executeWithRetry(
            RetryableOperation<T> operation) {

        return new RetryIterator<>() {
            private int attempt = 0;
            private int consecutive529 = 0;

            @Override
            public T execute() throws ApiException {
                while (attempt <= maxRetries) {
                    try {
                        return operation.apply(attempt++);
                    } catch (ApiException e) {
                        var category = ErrorClassifier.classify(e);
                        switch (category) {
                            case RETRYABLE -> {
                                if (e.statusCode() == 529) consecutive529++;
                                if (consecutive529 > maxConsecutive529 && fallbackModel != null) {
                                    throw new FallbackTriggeredError(fallbackModel, e);
                                }
                                long delay = backoff.nextDelay(attempt, e);
                                yieldRetryMessage(attempt, delay, e);
                                Thread.sleep(delay);
                            }
                            case CONTEXT_OVERFLOW -> {
                                // 尝试减小 max_tokens 后重试
                                adjustMaxTokens(e);
                            }
                            case UNRECOVERABLE -> throw e;
                        }
                    }
                }
                throw new MaxRetriesExceeded(maxRetries);
            }
        };
    }
}

/**
 * 错误分类器。
 * 对应 TS 版 categorizeRetryableAPIError()。
 */
public class ErrorClassifier {
    public static ApiErrorCategory classify(ApiException error) {
        return switch (error.statusCode()) {
            case 429, 529, 503 -> ApiErrorCategory.RETRYABLE;
            case 400 -> {
                if (isContextOverflow(error)) yield ApiErrorCategory.CONTEXT_OVERFLOW;
                else yield ApiErrorCategory.UNRECOVERABLE;
            }
            case 401, 403 -> ApiErrorCategory.UNRECOVERABLE;
            default -> ApiErrorCategory.UNRECOVERABLE;
        };
    }

    private static boolean isContextOverflow(ApiException error) {
        return error.getMessage() != null &&
               error.getMessage().contains("prompt is too long");
    }
}
```

### 3.5 Provider Strategy

```java
public interface ApiProviderStrategy {
    /** 创建 API 客户端实例 */
    Object createClient(int attempt);

    /** 获取 Provider 类型 */
    ApiProvider type();

    /** 额外的 beta headers */
    default Set<String> additionalBetas() { return Set.of(); }
}

/**
 * Anthropic 直连 Provider。
 */
public class AnthropicDirectProvider implements ApiProviderStrategy {
    private final String apiKey;
    private final String baseUrl;
    private final Map<String, String> defaultHeaders;

    @Override
    public AnthropicClient createClient(int attempt) {
        return AnthropicClient.builder()
            .apiKey(apiKey)
            .baseUrl(baseUrl)
            .defaultHeaders(buildHeaders())
            .maxRetries(0)    // 手动重试
            .timeout(Duration.ofSeconds(600))
            .build();
    }

    private Map<String, String> buildHeaders() {
        var headers = new HashMap<>(defaultHeaders);
        headers.put("x-app", "cli");
        headers.put("X-Claude-Code-Session-Id", SessionState.current().sessionId().toString());
        headers.put("x-client-request-id", UUID.randomUUID().toString());
        return headers;
    }
}

/**
 * AWS Bedrock Provider。
 */
public class BedrockProvider implements ApiProviderStrategy {
    private final String region;
    private final AwsCredentials credentials;

    @Override
    public AnthropicBedrockClient createClient(int attempt) {
        return AnthropicBedrockClient.builder()
            .region(region)
            .credentials(credentials)
            .build();
    }
}

// VertexProvider, FoundryProvider 类似
```

### 3.6 Stream Watchdog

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

## 4. TDD Test Plan

### 4.1 Unit Tests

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
├── testNoRetryOn400
├── testNoRetryOn401
├── testMaxRetriesExhausted
├── testConsecutive529FallbackTrigger
├── testBackoffDelayIncrease
├── testContextOverflowAdjustsMaxTokens
└── testRetryYieldsStatusMessages

ErrorClassifierTest
├── testClassify429AsRetryable
├── testClassify529AsRetryable
├── testClassify503AsRetryable
├── testClassify400AsUnrecoverable
├── testClassify400ContextOverflow
├── testClassify401AsUnrecoverable
└── testClassifyUnknownAsUnrecoverable

StreamWatchdogTest
├── testNormalChunkFlow (no timeout)
├── testWarningAfter45s
├── testTimeoutAfter90s
├── testResetOnChunk
└── testCloseStopsScheduler

AnthropicDirectProviderTest
├── testCreateClient
├── testDefaultHeaders
├── testSessionIdHeader
├── testRequestIdHeader
└── testCustomBaseUrl

BedrockProviderTest
├── testCreateClientWithRegion
├── testAwsCredentials
└── testBetaHeadersInExtraBody
```

### 4.2 Integration Tests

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
└── testStreamMessageAuthError
    (401 后不重试，直接失败)

SseParsingIntegrationTest
├── testParseRealSseResponse
│   (使用录制的真实 SSE 响应)
├── testParseMultipleContentBlocks
├── testParseToolUseWithFragmentedJson
│   (JSON 分片到多个 delta 事件)
└── testParseMalformedSse
    (部分损坏的 SSE 流优雅处理)
```

### 4.3 Contract Tests

```
ApiProviderContractTest (每个 Provider 都必须满足)
├── testCreateClientNotNull
├── testTypeCorrect
├── testHeadersIncluded
└── testTimeoutConfigured
```

### 4.4 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **SSE 解析正确性** | 录制真实 API 响应作为 test fixture | WireMock recording |
| **重试行为** | 参数化测试覆盖所有错误码 | @ParameterizedTest |
| **流式事件顺序** | 状态机测试验证事件转换 | JUnit + AssertJ |
| **JSON 累积** | 模拟分片 JSON delta | 手动构造测试数据 |
| **Provider 兼容性** | Contract test 对每个 Provider | Abstract test class |
| **并发安全** | 多线程流式消费 | JUnit + CountDownLatch |
| **超时行为** | 注入人为延迟验证 watchdog | ScheduledExecutor mock |

### 4.5 Acceptance Criteria

- [ ] 可成功调用 Anthropic API 并解析流式响应
- [ ] tool_use 的分片 JSON 正确累积并解析
- [ ] 429/529/503 错误正确重试（含退避）
- [ ] 连续 529 后正确触发 fallback 降级
- [ ] 400 prompt_too_long 正确识别为 CONTEXT_OVERFLOW
- [ ] Stream watchdog 在 90s 无响应后正确触发超时
- [ ] 支持 Anthropic/Bedrock/Vertex 三种 Provider
- [ ] 重试期间可向上层报告状态消息
