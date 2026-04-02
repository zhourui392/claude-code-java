# Module 08: claude-query - Query Loop & Engine

## 1. Overview

核心查询循环和查询引擎。这是整个系统的心脏，协调 API 调用、工具执行、会话压缩和状态管理。

**对应原始文件：**
- `src/query.ts` (~1732 lines) — 主查询循环
- `src/QueryEngine.ts` (~1320 lines) — 高层编排器
- `src/services/compact/compact.ts` (~60K lines) — 会话压缩
- `src/services/compact/autoCompact.ts` — 自动压缩
- `src/services/tools/toolOrchestration.ts` — 工具编排

## 2. Package Structure

```
com.claudecode.query/
├── QueryEngine.java               # 高层查询引擎（会话级）
├── QueryLoop.java                 # 核心查询循环（单轮）
├── QueryParams.java               # 查询参数
├── QueryResult.java               # 查询结果
│
├── loop/
│   ├── LoopState.java             # 循环状态
│   ├── LoopTransition.java        # Sealed: Continue / Terminal
│   ├── ToolExecutor.java          # 工具执行编排
│   ├── StreamProcessor.java       # 流式响应处理（query 层）
│   └── StopHookHandler.java       # Stop hook 处理
│
├── compact/
│   ├── ConversationCompactor.java # 会话压缩器
│   ├── AutoCompactPolicy.java     # 自动压缩策略
│   ├── MicroCompactor.java        # 微压缩（单消息截断）
│   ├── CompactionResult.java      # 压缩结果
│   └── TokenBudget.java           # Token 预算管理
│
├── context/
│   ├── MessageNormalizer.java     # 消息标准化（API 前处理）
│   ├── ThinkingManager.java       # Thinking block 管理
│   └── TokenCounter.java          # Token 计数估算
│
└── event/
    ├── QueryEvent.java            # Sealed: 查询事件
    ├── QueryEventListener.java    # 事件监听接口
    └── QueryEventBus.java         # 事件总线
```

## 3. Key Designs

### 3.1 QueryEngine (High-Level Orchestrator)

```java
/**
 * 查询引擎：管理完整对话的生命周期。
 * 对应 TS 版 src/QueryEngine.ts。
 *
 * 职责：
 * - 消息历史管理
 * - 输入处理（附件、格式化）
 * - 调用 QueryLoop 执行单轮查询
 * - 累积 usage 和成本
 * - 文件快照追踪
 */
public class QueryEngine {
    private final List<Message> messageHistory = new ArrayList<>();
    private final ClaudeApiClient apiClient;
    private final ToolRegistrar toolRegistrar;
    private final PermissionEngine permissionEngine;
    private final ContextBuilder contextBuilder;
    private final SessionState sessionState;
    private final ConfigManager configManager;
    private Usage totalUsage = Usage.EMPTY;

    /**
     * 提交用户消息并获取响应。
     * 对应 TS 版 submitMessage()。
     *
     * @return Iterator 模拟 AsyncGenerator (yield 事件流)
     */
    public Iterator<QueryEvent> submitMessage(String userInput) {
        // 1. 处理用户输入
        var userMessage = createUserMessage(userInput);
        messageHistory.add(userMessage);

        // 2. 构建查询参数
        var systemPrompt = contextBuilder.buildSystemPrompt(getToolContext());
        var attachments = contextBuilder.buildAttachments(getToolContext());
        messageHistory.addAll(0, attachments);  // prepend attachments

        var params = QueryParams.builder()
            .messages(List.copyOf(messageHistory))
            .systemPrompt(systemPrompt)
            .tools(toolRegistrar.getAvailableTools(getPermissionContext()))
            .model(getModel())
            .canUseTool(this::canUseTool)
            .build();

        // 3. 执行查询循环
        var queryLoop = new QueryLoop(apiClient, permissionEngine, configManager);
        var resultIterator = queryLoop.execute(params);

        // 4. 包装：累积消息到历史，追踪成本
        return new QueryEngineIterator(resultIterator);
    }

    /**
     * 权限检查回调。
     */
    private PermissionDecision canUseTool(Tool<?, ?> tool, JsonNode input) {
        return permissionEngine.checkPermission(tool, input, getPermissionContext());
    }

    /**
     * 获取当前使用的模型。
     */
    private String getModel() {
        var configModel = configManager.get(ConfigKey.DEFAULT_MODEL);
        return configModel != null ? configModel.id() : "claude-sonnet-4-6";
    }

    /**
     * 撤销最后一轮对话。
     */
    public void undo() {
        // 从后往前删除直到上一条 UserMessage
        while (!messageHistory.isEmpty()) {
            var last = messageHistory.removeLast();
            if (last instanceof UserMessage) break;
        }
    }

    /**
     * 清除对话历史。
     */
    public void clear() {
        messageHistory.clear();
        totalUsage = Usage.EMPTY;
    }

    /**
     * 手动压缩对话。
     */
    public CompactionResult compact(String instructions) {
        var compactor = new ConversationCompactor(apiClient);
        var result = compactor.compact(messageHistory, getModel(), instructions);
        if (result.success()) {
            applyCompaction(result);
        }
        return result;
    }

    private void applyCompaction(CompactionResult result) {
        // 插入 compact boundary message
        messageHistory.add(result.boundaryMessage());
    }

    // Inner iterator that accumulates messages
    private class QueryEngineIterator implements Iterator<QueryEvent> {
        private final Iterator<QueryEvent> inner;

        @Override
        public QueryEvent next() {
            var event = inner.next();
            if (event instanceof QueryEvent.AssistantMessageEvent e) {
                messageHistory.add(e.message());
                totalUsage = totalUsage.add(e.message().usage());
                sessionState.costTracker().addCost(
                    e.message().model(), e.message().usage(), 0);
            } else if (event instanceof QueryEvent.ToolResultEvent e) {
                messageHistory.add(e.resultMessage());
            }
            return event;
        }
    }
}
```

### 3.2 QueryLoop (Core Loop)

```java
/**
 * 核心查询循环。
 * 对应 TS 版 src/query.ts 的 queryLoop()。
 *
 * 执行流程：
 * 1. Compaction check
 * 2. API streaming call
 * 3. Tool execution
 * 4. Loop decision (continue/stop)
 */
public class QueryLoop {
    private static final int MAX_OUTPUT_TOKENS_RECOVERY_LIMIT = 3;

    private final ClaudeApiClient apiClient;
    private final PermissionEngine permissionEngine;
    private final ConfigManager configManager;

    /**
     * 执行查询循环。
     *
     * @return Iterator<QueryEvent> 模拟 AsyncGenerator
     */
    public Iterator<QueryEvent> execute(QueryParams params) {
        return new QueryLoopIterator(params);
    }

    private class QueryLoopIterator implements Iterator<QueryEvent> {
        private final QueryParams params;
        private LoopState state;
        private final Queue<QueryEvent> eventQueue = new LinkedList<>();
        private boolean done = false;

        QueryLoopIterator(QueryParams params) {
            this.params = params;
            this.state = new LoopState(
                new ArrayList<>(params.messages()),
                params.maxOutputTokensOverride(),
                0,  // maxOutputTokensRecoveryCount
                0   // turnCount
            );
        }

        @Override
        public boolean hasNext() {
            if (!eventQueue.isEmpty()) return true;
            if (done) return false;
            executeNextIteration();
            return !eventQueue.isEmpty();
        }

        @Override
        public QueryEvent next() {
            if (!hasNext()) throw new NoSuchElementException();
            return eventQueue.poll();
        }

        private void executeNextIteration() {
            // === Phase 1: Compaction ===
            performCompactionIfNeeded();

            // === Phase 2: API Call ===
            var request = buildRequest();
            var streamIterator = apiClient.streamMessages(request);

            var assistantMessages = new ArrayList<AssistantMessage>();
            var toolUseBlocks = new ArrayList<ToolUseBlock>();

            while (streamIterator.hasNext()) {
                var streamEvent = streamIterator.next();
                eventQueue.add(QueryEvent.stream(streamEvent));

                if (streamEvent instanceof StreamEvent.AssistantMessageEvent e) {
                    assistantMessages.add(e.message());
                    // 提取 tool_use blocks
                    for (var block : e.message().content()) {
                        if (block instanceof ToolUseBlock tub) {
                            toolUseBlocks.add(tub);
                        }
                    }
                }
            }

            // === Phase 3: Tool Execution ===
            if (!toolUseBlocks.isEmpty()) {
                var toolResults = executeTools(toolUseBlocks, assistantMessages);
                for (var result : toolResults) {
                    state.messages().add(result);
                    eventQueue.add(QueryEvent.toolResult(result));
                }
                state.incrementTurnCount();
                // 检查是否超过 maxTurns
                if (params.maxTurns() > 0 && state.turnCount() >= params.maxTurns()) {
                    done = true;
                    return;
                }
                // Continue loop → next iteration
                return;
            }

            // === Phase 4: Loop Decision ===
            var lastMessage = assistantMessages.isEmpty() ? null :
                assistantMessages.getLast();

            if (lastMessage == null) {
                done = true;
                return;
            }

            var stopReason = lastMessage.stopReason();
            switch (stopReason) {
                case "end_turn" -> {
                    // 执行 stop hooks
                    handleStopHooks(lastMessage);
                    done = true;
                }
                case "max_tokens" -> {
                    // 尝试恢复
                    if (state.maxOutputTokensRecoveryCount() < MAX_OUTPUT_TOKENS_RECOVERY_LIMIT) {
                        state.incrementRecoveryCount();
                        // Continue loop
                    } else {
                        done = true;
                    }
                }
                default -> done = true;
            }
        }

        private List<UserMessage> executeTools(
                List<ToolUseBlock> toolUseBlocks,
                List<AssistantMessage> assistantMessages) {

            var executor = new ToolExecutor(
                params.tools(), permissionEngine, params.canUseTool());

            return executor.executeAll(toolUseBlocks, assistantMessages, eventQueue);
        }

        private void performCompactionIfNeeded() {
            var policy = new AutoCompactPolicy(configManager);
            if (policy.shouldAutoCompact(state.messages())) {
                var compactor = new ConversationCompactor(apiClient);
                var result = compactor.compact(
                    state.messages(), params.model(), null);
                if (result.success()) {
                    state.messages().add(result.boundaryMessage());
                    eventQueue.add(QueryEvent.compaction(result));
                }
            }

            // Micro-compaction (截断过大的工具结果)
            MicroCompactor.applyBudget(state.messages());
        }

        private MessageRequest buildRequest() {
            return new MessageRequestBuilder()
                .messages(state.messages())
                .systemPrompt(params.systemPrompt())
                .tools(params.tools())
                .model(params.model())
                .maxTokens(state.maxOutputTokensOverride() != null ?
                    state.maxOutputTokensOverride() : 16384)
                .build();
        }
    }
}
```

### 3.3 Tool Executor

```java
/**
 * 工具执行编排。
 * 对应 TS 版 src/services/tools/toolOrchestration.ts 的 runTools()。
 */
public class ToolExecutor {
    private final List<Tool<?, ?>> tools;
    private final PermissionEngine permissionEngine;
    private final CanUseToolFn canUseTool;

    /**
     * 执行所有工具调用。
     * 支持并行执行（如果工具标记为 concurrencySafe）。
     */
    public List<UserMessage> executeAll(
            List<ToolUseBlock> toolUseBlocks,
            List<AssistantMessage> assistantMessages,
            Queue<QueryEvent> eventQueue) {

        // 分离可并行和必须串行的工具
        var concurrent = new ArrayList<ToolUseBlock>();
        var sequential = new ArrayList<ToolUseBlock>();

        for (var block : toolUseBlocks) {
            var tool = findTool(block.name());
            if (tool != null && tool.isConcurrencySafe(tool.parseInput(block.input()))) {
                concurrent.add(block);
            } else {
                sequential.add(block);
            }
        }

        var results = new ArrayList<UserMessage>();

        // 并行执行
        if (!concurrent.isEmpty()) {
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                var futures = concurrent.stream()
                    .map(block -> executor.submit(() -> executeSingle(block, eventQueue)))
                    .toList();

                for (var future : futures) {
                    results.add(future.get());
                }
            } catch (Exception e) {
                // Fallback: 串行执行失败的工具
                for (var block : concurrent) {
                    results.add(createErrorResult(block, e.getMessage()));
                }
            }
        }

        // 串行执行
        for (var block : sequential) {
            results.add(executeSingle(block, eventQueue));
        }

        return results;
    }

    /**
     * 执行单个工具。
     */
    @SuppressWarnings("unchecked")
    private UserMessage executeSingle(ToolUseBlock block, Queue<QueryEvent> eventQueue) {
        var tool = findTool(block.name());
        if (tool == null) {
            return createErrorResult(block, "Unknown tool: " + block.name());
        }

        try {
            // 1. Parse input
            var input = tool.parseInput(block.input());

            // 2. Permission check
            var decision = canUseTool.check(tool, block.input());
            if (decision.isDenied()) {
                return createErrorResult(block, decision.message());
            }

            // 3. Execute tool
            long startTime = System.currentTimeMillis();

            var result = ((Tool) tool).execute(input, getToolContext(),
                progress -> eventQueue.add(QueryEvent.toolProgress(progress)));

            long durationMs = System.currentTimeMillis() - startTime;
            SessionState.current().recordToolDuration(durationMs);

            // 4. Build tool_result message
            return createToolResult(block, result);

        } catch (Exception e) {
            return createErrorResult(block, "Tool execution error: " + e.getMessage());
        }
    }

    private UserMessage createToolResult(ToolUseBlock block, ToolResult<?> result) {
        var content = result.isError()
            ? String.valueOf(result.data())
            : truncateIfNeeded(String.valueOf(result.data()), findTool(block.name()));

        return new UserMessage(
            UUID.randomUUID(), Instant.now(),
            List.of(new ToolResultBlock(block.id(), content, result.isError())),
            content, null
        );
    }

    private Tool<?, ?> findTool(String name) {
        return tools.stream()
            .filter(t -> t.name().equals(name) || t.aliases().contains(name))
            .findFirst()
            .orElse(null);
    }
}
```

### 3.4 Conversation Compactor

```java
/**
 * 会话压缩器。
 * 对应 TS 版 src/services/compact/compact.ts。
 */
public class ConversationCompactor {
    private final ClaudeApiClient apiClient;

    /**
     * 压缩对话历史。
     *
     * 策略：
     * 1. 剥离图片（减小 prompt 大小）
     * 2. 按 API 轮次分组消息
     * 3. 调用 API 生成摘要
     * 4. 插入 CompactBoundary 消息
     */
    public CompactionResult compact(
            List<Message> messages, String model, String instructions) {

        try {
            // 1. 准备要压缩的消息
            var compactableMessages = messages.stream()
                .filter(m -> !(m instanceof SystemCompactBoundaryMessage))
                .toList();

            if (compactableMessages.size() < 4) {
                return CompactionResult.skipped("Too few messages to compact");
            }

            // 2. 构建压缩提示
            var summaryPrompt = buildSummaryPrompt(compactableMessages, instructions);

            // 3. 调用 API 生成摘要
            var request = new MessageRequestBuilder()
                .messages(List.of(new UserMessage(
                    UUID.randomUUID(), Instant.now(),
                    List.of(new TextBlock(summaryPrompt)), summaryPrompt, null)))
                .model(model)
                .maxTokens(4096)
                .build();

            var response = apiClient.sendMessage(request);
            var summary = extractText(response);

            // 4. 估算节省的 tokens
            long tokensSaved = estimateTokensSaved(compactableMessages, summary);

            // 5. 创建 boundary message
            var boundary = new SystemCompactBoundaryMessage(
                UUID.randomUUID(), Instant.now(), summary, tokensSaved);

            return CompactionResult.success(summary, boundary, tokensSaved);

        } catch (Exception e) {
            return CompactionResult.failed("Compaction failed: " + e.getMessage());
        }
    }

    private String buildSummaryPrompt(List<Message> messages, String instructions) {
        var sb = new StringBuilder();
        sb.append("Summarize the following conversation concisely, ");
        sb.append("preserving key decisions, file changes, and context:\n\n");

        for (var msg : messages) {
            sb.append(formatMessageForSummary(msg)).append("\n");
        }

        if (instructions != null) {
            sb.append("\nAdditional instructions: ").append(instructions);
        }

        return sb.toString();
    }
}

/**
 * 自动压缩策略。
 * 对应 TS 版 src/services/compact/autoCompact.ts。
 */
public class AutoCompactPolicy {
    private static final int AUTOCOMPACT_BUFFER_TOKENS = 13_000;
    private static final int WARNING_THRESHOLD_BUFFER_TOKENS = 20_000;
    private static final int MAX_CONSECUTIVE_FAILURES = 3;

    private int consecutiveFailures = 0;

    /**
     * 判断是否需要自动压缩。
     */
    public boolean shouldAutoCompact(List<Message> messages) {
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES) return false;

        long estimatedTokens = TokenCounter.estimateTokens(messages);
        long contextWindow = getContextWindow();

        return (contextWindow - estimatedTokens) < AUTOCOMPACT_BUFFER_TOKENS;
    }

    /**
     * 计算 token 警告状态。
     */
    public TokenWarningState calculateWarningState(long tokenUsage) {
        long contextWindow = getContextWindow();
        long remaining = contextWindow - tokenUsage;
        double percentLeft = (double) remaining / contextWindow;

        return new TokenWarningState(
            percentLeft,
            remaining < WARNING_THRESHOLD_BUFFER_TOKENS,
            remaining < AUTOCOMPACT_BUFFER_TOKENS
        );
    }

    public record TokenWarningState(
        double percentLeft,
        boolean isAboveWarningThreshold,
        boolean isAboveAutoCompactThreshold
    ) {}
}

/**
 * 微压缩：截断过大的工具结果。
 * 对应 TS 版 applyToolResultBudget()。
 */
public class MicroCompactor {
    private static final int MAX_TOOL_RESULT_TOKENS = 50_000;

    /**
     * 对消息列表中的工具结果应用 token 预算。
     */
    public static void applyBudget(List<Message> messages) {
        for (var msg : messages) {
            if (msg instanceof UserMessage um) {
                for (var block : um.content()) {
                    if (block instanceof ToolResultBlock trb &&
                        trb.content().length() > MAX_TOOL_RESULT_TOKENS * 4) {
                        // 截断过长的工具结果
                        // (粗略估计: 1 token ≈ 4 chars)
                        var truncated = trb.content().substring(0, MAX_TOOL_RESULT_TOKENS * 4)
                            + "\n... [truncated]";
                        // 由于 record 不可变，需要替换整个 block
                    }
                }
            }
        }
    }
}
```

### 3.5 Query Events

```java
/**
 * 查询事件。UI 层通过监听这些事件更新显示。
 */
public sealed interface QueryEvent permits
    QueryEvent.StreamEventWrapper,
    QueryEvent.AssistantMessageEvent,
    QueryEvent.ToolResultEvent,
    QueryEvent.ToolProgressEvent,
    QueryEvent.CompactionEvent,
    QueryEvent.ErrorEvent,
    QueryEvent.RetryEvent {

    record StreamEventWrapper(StreamEvent event) implements QueryEvent {}
    record AssistantMessageEvent(AssistantMessage message) implements QueryEvent {}
    record ToolResultEvent(UserMessage resultMessage) implements QueryEvent {}
    record ToolProgressEvent(ToolProgress<?> progress) implements QueryEvent {}
    record CompactionEvent(CompactionResult result) implements QueryEvent {}
    record ErrorEvent(String error) implements QueryEvent {}
    record RetryEvent(int attempt, long delayMs, String reason) implements QueryEvent {}

    static QueryEvent stream(StreamEvent e) { return new StreamEventWrapper(e); }
    static QueryEvent toolResult(UserMessage m) { return new ToolResultEvent(m); }
    static QueryEvent compaction(CompactionResult r) { return new CompactionEvent(r); }
    static QueryEvent toolProgress(ToolProgress<?> p) { return new ToolProgressEvent(p); }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
QueryEngineTest
├── testSubmitSimpleMessage
├── testSubmitMessageWithToolUse
├── testSubmitMessageMultipleTurns
├── testUndo
├── testClear
├── testCompact
├── testMessageHistoryAccumulation
├── testUsageAccumulation
├── testCostTracking
├── testModelSelection
└── testPermissionCheckCallback

QueryLoopTest
├── testSimpleEndTurn
├── testSingleToolUse
├── testMultipleToolUses
├── testMaxTokensRecovery
├── testMaxTokensRecoveryLimit (3 times max)
├── testAutoCompaction
├── testMaxTurnsLimit
├── testStreamEventYielding
├── testStopHooksExecution
├── testErrorInToolExecution
└── testEmptyResponse

ToolExecutorTest
├── testExecuteSingleTool
├── testExecuteParallelTools
├── testExecuteSequentialTools
├── testMixedParallelSequential
├── testToolNotFound
├── testPermissionDenied
├── testToolExecutionError
├── testToolResultTruncation
├── testProgressCallback
└── testToolInputParsing

ConversationCompactorTest
├── testCompactSuccess
├── testCompactTooFewMessages
├── testCompactApiError
├── testSummaryGeneration
├── testTokensSavedEstimation
├── testBoundaryMessageCreation
├── testCompactWithInstructions
└── testStripImages

AutoCompactPolicyTest
├── testShouldCompact_nearLimit
├── testShouldNotCompact_plentyRoom
├── testShouldNotCompact_afterMaxFailures
├── testWarningState_warning
├── testWarningState_error
├── testWarningState_safe
└── testContextWindowSizes

MicroCompactorTest
├── testTruncateLargeResult
├── testSmallResultUnchanged
├── testMultipleResults
└── testBudgetCalculation

TokenCounterTest
├── testEstimateTokens_text
├── testEstimateTokens_toolResult
├── testEstimateTokens_mixed
├── testEstimateTokens_empty
└── testEstimateAccuracy (粗略 vs 实际)

MessageNormalizerTest
├── testStripProgressMessages
├── testStripAttachmentMessages
├── testPreserveUserMessages
├── testPreserveAssistantMessages
├── testPreserveToolResultBlocks
├── testHandleThinkingBlocks
└── testHandleCompactBoundaries

QueryEventTest
├── testStreamEvent
├── testAssistantMessageEvent
├── testToolResultEvent
├── testToolProgressEvent
├── testCompactionEvent
├── testErrorEvent
└── testRetryEvent
```

### 4.2 Integration Tests

```
QueryLoopIntegrationTest (WireMock)
├── testFullConversation_noTools
│   (模拟 API → 简单回复 → end_turn)
├── testFullConversation_withFileRead
│   (模拟 API → tool_use FileRead → tool_result → end_turn)
├── testFullConversation_withBashAndEdit
│   (模拟 API → Bash → Edit → end_turn)
├── testFullConversation_multipleToolCalls
│   (模拟 API → 3 个并行工具 → tool_results → end_turn)
├── testFullConversation_withCompaction
│   (大量消息 → 触发 auto-compact → 继续对话)
├── testFullConversation_maxTokensRecovery
│   (API 返回 max_tokens → 重试 → 成功)
├── testFullConversation_apiRetry
│   (API 429 → 重试 → 成功)
└── testFullConversation_toolError
    (工具执行异常 → 返回 is_error → API 处理)

QueryEngineIntegrationTest (WireMock)
├── testMultiTurnConversation
│   (多轮对话 → 消息历史正确累积)
├── testSessionResumeWithHistory
│   (加载历史 → 继续对话)
├── testUndoAndContinue
│   (undo → 新输入 → 正确的消息历史)
└── testCompactAndContinue
    (compact → 继续对话 → boundary 正确)
```

### 4.3 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **查询循环行为** | 模拟 API 响应，验证状态转换 | WireMock + JUnit |
| **工具执行顺序** | 验证并行/串行执行的顺序 | Mockito verify order |
| **压缩触发** | 注入不同 token 数量，验证阈值 | @ParameterizedTest |
| **事件流顺序** | 记录事件序列，验证顺序正确 | List<QueryEvent> capture |
| **多轮对话** | 端到端测试多轮对话 | WireMock sequence |
| **错误恢复** | 注入各种错误，验证恢复行为 | WireMock fault injection |
| **Token 估算** | 对比粗略估算与 API 计数 | @ParameterizedTest |

### 4.4 Acceptance Criteria

- [ ] 查询循环正确处理 end_turn, tool_use, max_tokens 三种停止原因
- [ ] 工具并行执行正常工作（Virtual Threads）
- [ ] 自动压缩在 token 接近上限时触发
- [ ] 微压缩正确截断过大的工具结果
- [ ] max_tokens 恢复最多重试 3 次
- [ ] 查询事件流正确地向 UI 层传递
- [ ] 消息历史在多轮对话中正确累积
- [ ] undo/clear/compact 正确操作消息历史
- [ ] 成本和 usage 在每轮后正确累加
