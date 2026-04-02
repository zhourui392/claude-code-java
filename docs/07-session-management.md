# Module 07: claude-session - Session Management

## 1. Overview

会话状态管理、会话持久化（JSONL 格式）、成本追踪。

**对应原始文件：**
- `src/bootstrap/state.ts` (~50K lines) — 全局状态
- `src/utils/sessionStorage.ts` (~54K lines) — 会话存储
- `src/cost-tracker.ts` — 成本追踪

## 2. Package Structure

```
com.claudecode.session/
├── SessionManager.java            # 会话管理主入口
│
├── state/
│   ├── SessionState.java          # 会话状态（可变单例）
│   ├── SessionId.java             # 会话 ID
│   ├── AppState.java              # 应用状态（工具/MCP/权限上下文）
│   └── StateHolder.java           # 线程安全状态容器
│
├── storage/
│   ├── SessionStorage.java        # 会话存储接口
│   ├── JsonlSessionStorage.java   # JSONL 文件存储实现
│   ├── TranscriptEntry.java       # Sealed: 消息 | 元数据
│   ├── SessionMetadata.java       # 会话元数据
│   └── SessionFile.java           # 会话文件路径管理
│
├── cost/
│   ├── CostTracker.java           # 成本追踪器
│   ├── ModelCostTable.java        # 模型价格表
│   ├── CostFormatter.java         # 成本格式化
│   └── UsageAccumulator.java      # Token 用量累加器
│
└── history/
    ├── FileHistory.java           # 文件编辑历史
    ├── FileHistoryEntry.java      # 历史记录条目
    └── FileHistoryTracker.java    # 文件变更追踪
```

## 3. Key Designs

### 3.1 Session State

```java
/**
 * 会话状态（可变，线程安全）。
 * 对应 TS 版 src/bootstrap/state.ts。
 */
public class SessionState {
    private static final ThreadLocal<SessionState> CURRENT = new ThreadLocal<>();

    private final SessionId sessionId;
    private volatile Path cwd;
    private final Path originalCwd;
    private volatile Path projectRoot;
    private final Instant startTime;

    // 成本追踪
    private final CostTracker costTracker;

    // 时间追踪
    private volatile long lastInteractionTime;
    private final AtomicLong totalAPIDurationMs = new AtomicLong();
    private final AtomicLong totalToolDurationMs = new AtomicLong();

    // API 状态
    private volatile Object lastAPIRequest;
    private volatile List<Message> lastAPIRequestMessages;

    // 会话标志
    private volatile boolean interactive = true;
    private volatile boolean bypassPermissionsMode = false;

    public static SessionState current() {
        return CURRENT.get();
    }

    public static void setCurrent(SessionState state) {
        CURRENT.set(state);
    }

    /**
     * 创建新会话。
     */
    public static SessionState create(Path cwd) {
        var state = new SessionState(
            SessionId.generate(), cwd, cwd, Instant.now());
        setCurrent(state);
        return state;
    }

    /**
     * 从已有会话恢复。
     */
    public static SessionState resume(SessionId sessionId, Path cwd) {
        var state = new SessionState(sessionId, cwd, cwd, Instant.now());
        setCurrent(state);
        return state;
    }

    // Getters & setters (thread-safe)
    public SessionId sessionId() { return sessionId; }
    public Path cwd() { return cwd; }
    public void setCwd(Path cwd) { this.cwd = cwd; }
    public Path originalCwd() { return originalCwd; }
    public Path projectRoot() { return projectRoot; }
    public void setProjectRoot(Path root) { this.projectRoot = root; }
    public CostTracker costTracker() { return costTracker; }

    public void recordAPIDuration(long ms) {
        totalAPIDurationMs.addAndGet(ms);
    }

    public void recordToolDuration(long ms) {
        totalToolDurationMs.addAndGet(ms);
    }
}
```

### 3.2 Session Storage (JSONL)

```java
/**
 * JSONL 格式的会话存储。
 * 对应 TS 版 src/utils/sessionStorage.ts。
 *
 * 文件格式: ~/.claude/sessions/{sessionId}/index.jsonl
 * 每行一个 JSON 对象，可以是 Message 或 Metadata。
 */
public class JsonlSessionStorage implements SessionStorage {
    private final Path sessionDir;
    private final ObjectMapper mapper;
    private final Queue<TranscriptEntry> writeQueue = new ConcurrentLinkedQueue<>();

    public JsonlSessionStorage(Path sessionsDir, SessionId sessionId, ObjectMapper mapper) {
        this.sessionDir = sessionsDir.resolve(sessionId.toString());
        this.mapper = mapper;
    }

    /**
     * 记录消息到会话文件。
     * 对应 TS 版 recordTranscript()。
     */
    @Override
    public void recordMessages(List<Message> messages) {
        for (var msg : messages) {
            writeQueue.add(TranscriptEntry.message(msg));
        }
        flushQueue();
    }

    /**
     * 记录元数据（summary, mode, tag 等）。
     */
    @Override
    public void recordMetadata(String type, JsonNode data) {
        writeQueue.add(TranscriptEntry.metadata(type, data));
        flushQueue();
    }

    /**
     * 加载会话历史（用于 resume）。
     * 对应 TS 版 hydrateRemoteSession()。
     */
    @Override
    public List<Message> loadMessages() {
        var indexFile = sessionDir.resolve("index.jsonl");
        if (!Files.exists(indexFile)) return List.of();

        try (var reader = Files.newBufferedReader(indexFile)) {
            var messages = new ArrayList<Message>();
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) continue;
                var entry = parseEntry(line);
                if (entry instanceof TranscriptEntry.MessageEntry me) {
                    messages.add(me.message());
                }
            }
            return messages;
        } catch (IOException e) {
            throw new SessionException("Failed to load session", e);
        }
    }

    /**
     * 列出所有会话。
     */
    @Override
    public List<SessionMetadata> listSessions() {
        try (var dirs = Files.list(sessionDir.getParent())) {
            return dirs
                .filter(Files::isDirectory)
                .map(this::loadSessionMetadata)
                .filter(Objects::nonNull)
                .sorted(Comparator.comparing(SessionMetadata::lastModified).reversed())
                .toList();
        } catch (IOException e) {
            return List.of();
        }
    }

    /**
     * 刷新写入队列到磁盘。
     */
    @Override
    public void flush() {
        flushQueue();
    }

    private void flushQueue() {
        if (writeQueue.isEmpty()) return;

        Files.createDirectories(sessionDir);
        var indexFile = sessionDir.resolve("index.jsonl");

        try (var writer = Files.newBufferedWriter(indexFile,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            TranscriptEntry entry;
            while ((entry = writeQueue.poll()) != null) {
                writer.write(mapper.writeValueAsString(entry.toJson()));
                writer.newLine();
            }
            writer.flush();
        } catch (IOException e) {
            throw new SessionException("Failed to write session", e);
        }
    }
}

/**
 * 会话文件条目（消息或元数据）。
 */
public sealed interface TranscriptEntry permits
    TranscriptEntry.MessageEntry,
    TranscriptEntry.MetadataEntry {

    JsonNode toJson();

    record MessageEntry(Message message) implements TranscriptEntry {
        public JsonNode toJson() { return MessageSerializer.serialize(message); }
    }

    record MetadataEntry(String type, JsonNode data) implements TranscriptEntry {
        public JsonNode toJson() {
            var node = data.deepCopy();
            ((ObjectNode) node).put("type", type);
            return node;
        }
    }

    static TranscriptEntry message(Message msg) { return new MessageEntry(msg); }
    static TranscriptEntry metadata(String type, JsonNode data) { return new MetadataEntry(type, data); }
}
```

### 3.3 Cost Tracker

```java
/**
 * 成本追踪器。
 * 对应 TS 版 src/cost-tracker.ts。
 */
public class CostTracker {
    private final AtomicReference<CostState> state = new AtomicReference<>(CostState.EMPTY);

    /**
     * 添加 API 调用成本。
     */
    public void addCost(String model, Usage usage, long apiDurationMs) {
        state.updateAndGet(prev -> {
            double cost = ModelCostTable.calculateCost(model, usage);

            var modelUsage = new HashMap<>(prev.modelUsage());
            modelUsage.merge(model, createModelUsage(usage, cost),
                (a, b) -> mergeModelUsage(a, b));

            return new CostState(
                prev.totalCostUSD() + cost,
                prev.totalAPIDurationMs() + apiDurationMs,
                prev.totalToolDurationMs(),
                Map.copyOf(modelUsage)
            );
        });
    }

    /**
     * 获取当前成本状态。
     */
    public CostState getState() {
        return state.get();
    }

    /**
     * 格式化成本信息。
     */
    public String formatCost() {
        return CostFormatter.format(state.get());
    }

    /**
     * 保存成本到配置（会话结束时）。
     */
    public void saveToConfig(ConfigManager configManager, SessionId sessionId) {
        configManager.updateSettings(SettingsSource.LOCAL_SETTINGS, settings -> {
            settings.setSessionCost(sessionId.toString(), state.get());
        });
    }

    /**
     * 从配置恢复成本（会话恢复时）。
     */
    public void restoreFromConfig(ConfigManager configManager, SessionId sessionId) {
        var saved = configManager.get(ConfigKey.sessionCost(sessionId.toString()));
        if (saved != null) {
            state.set(saved);
        }
    }
}

/**
 * 模型价格表。
 */
public class ModelCostTable {
    private static final Map<String, ModelPricing> PRICING = Map.of(
        "claude-opus-4-6", new ModelPricing(15.0, 75.0, 3.75, 15.0),
        "claude-sonnet-4-6", new ModelPricing(3.0, 15.0, 0.75, 3.0),
        "claude-haiku-4-5", new ModelPricing(0.80, 4.0, 0.20, 0.80)
        // ... 其他模型
    );

    public static double calculateCost(String model, Usage usage) {
        var pricing = PRICING.getOrDefault(model, ModelPricing.DEFAULT);
        return (usage.inputTokens() * pricing.inputPer1M() / 1_000_000.0)
             + (usage.outputTokens() * pricing.outputPer1M() / 1_000_000.0)
             + (usage.cacheReadInputTokens() * pricing.cacheReadPer1M() / 1_000_000.0)
             + (usage.cacheCreationInputTokens() * pricing.cacheWritePer1M() / 1_000_000.0);
    }

    private record ModelPricing(
        double inputPer1M, double outputPer1M,
        double cacheReadPer1M, double cacheWritePer1M
    ) {
        static final ModelPricing DEFAULT = new ModelPricing(3.0, 15.0, 0.75, 3.0);
    }
}

/**
 * 成本格式化。
 */
public class CostFormatter {
    public static String format(CostState state) {
        var sb = new StringBuilder();
        sb.append("Total cost: $%.4f\n".formatted(state.totalCostUSD()));
        sb.append("API duration: %ds\n".formatted(state.totalAPIDurationMs() / 1000));

        if (!state.modelUsage().isEmpty()) {
            sb.append("\nBy model:\n");
            state.modelUsage().forEach((model, usage) -> {
                sb.append("  %s: $%.4f (%d input, %d output tokens)\n".formatted(
                    model, usage.costUSD(),
                    usage.inputTokens(), usage.outputTokens()));
            });
        }

        return sb.toString();
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
SessionStateTest
├── testCreateSession
├── testResumeSession
├── testSessionId
├── testCwdManagement
├── testProjectRoot
├── testRecordAPIDuration
├── testRecordToolDuration
├── testThreadLocal (不同线程独立状态)
└── testInteractiveFlag

JsonlSessionStorageTest
├── testRecordSingleMessage
├── testRecordMultipleMessages
├── testRecordMetadata
├── testLoadMessages
├── testLoadMessagesEmpty
├── testLoadMessagesCorruptLine (skip & continue)
├── testListSessions
├── testFlush
├── testConcurrentWrites
├── testSessionDirCreation
└── testRoundTrip (record → load → 等价)

TranscriptEntryTest
├── testMessageEntry
├── testMetadataEntry
├── testMessageEntryToJson
├── testMetadataEntryToJson
├── testParseMessageEntry
└── testParseMetadataEntry

CostTrackerTest
├── testInitialState
├── testAddSingleCost
├── testAddMultipleCosts
├── testAddCostDifferentModels
├── testFormatCost
├── testConcurrentAddCost
├── testSaveAndRestore
└── testEmptyModelUsage

ModelCostTableTest
├── testOpusPricing
├── testSonnetPricing
├── testHaikuPricing
├── testUnknownModelDefaultPricing
├── testZeroUsage
├── testCacheTokensCost
└── testLargeUsage

CostFormatterTest
├── testFormatSingleModel
├── testFormatMultipleModels
├── testFormatZeroCost
├── testFormatLargeCost
└── testFormatWithDuration

FileHistoryTest
├── testTrackEdit
├── testMultipleEdits
├── testGetHistory
├── testGetHistoryByPath
└── testHistorySizeLimit
```

### 4.2 Integration Tests

```
SessionStorageIntegrationTest (@TempDir)
├── testFullSessionLifecycle
│   (create → record messages → flush → reload → verify)
├── testResumeSession
│   (create → record → flush → new storage → load → continue)
├── testLargeSession
│   (1000+ messages record and load)
├── testConcurrentAccess
│   (多线程同时写入)
└── testSessionListWithMultipleSessions

CostTrackerIntegrationTest
├── testCostTrackingAcrossMultipleAPICalls
├── testCostPersistenceAcrossSessions
└── testCostAccuracyWithRealModelPricing

TypeScriptSessionCompatibilityTest
├── testReadTypeScriptSessionFile
│   (读取 TS 版生成的 JSONL 文件)
├── testWriteSessionReadableByTypeScript
│   (写出的 JSONL 应该能被 TS 版读取)
└── testMetadataFormatCompatible
```

### 4.3 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **JSONL 格式兼容** | 使用 TS 版 session 文件作为 fixture | JUnit |
| **并发安全** | 多线程读写测试 | JUnit + ExecutorService |
| **成本精度** | 与 TS 版计算结果对比 | @ParameterizedTest |
| **大会话性能** | 1000+ 消息的写入/读取时间 | JUnit timeout |
| **磁盘刷新** | 验证 flush 后数据持久化 | @TempDir |
| **恢复完整性** | record → crash → load → verify | kill process simulation |

### 4.4 Acceptance Criteria

- [ ] 会话创建、记录、加载、恢复完整工作
- [ ] JSONL 格式与 TS 版兼容（可互相读取）
- [ ] 成本追踪精度正确（误差 < 0.01%）
- [ ] 多线程并发写入安全
- [ ] 会话元数据（summary, tag, mode）正确存储
- [ ] 1000+ 消息的大会话可正常处理
- [ ] 文件编辑历史正确追踪
