# Module 11: claude-ui-api - UI Abstraction Layer (SPI)

## 1. Overview

UI 抽象层，通过 SPI（Service Provider Interface）将核心逻辑与 UI 实现解耦。允许不同的 UI 实现（JLine REPL、Web UI、Swing/JavaFX、IDE 插件等）接入同一个核心引擎。

## 2. Package Structure

```
com.claudecode.ui/
├── UIProvider.java                # SPI 主接口
├── UIRenderer.java                # 消息/内容渲染接口
├── PermissionPrompter.java        # 权限审批 UI 接口
├── InputReader.java               # 用户输入接口
├── ProgressReporter.java          # 进度报告接口
├── UIContext.java                  # UI 上下文
│
├── event/
│   ├── UIEvent.java               # UI 事件 (sealed)
│   ├── UIEventListener.java       # 事件监听
│   └── UIEventBus.java            # 事件总线
│
├── model/
│   ├── RenderableMessage.java     # 可渲染消息
│   ├── RenderableToolResult.java  # 可渲染工具结果
│   ├── RenderableProgress.java    # 可渲染进度
│   └── PermissionRequest.java     # 权限请求
│
└── spi/
    ├── JLineUIProvider.java       # JLine3 终端实现
    └── HeadlessUIProvider.java    # 无头模式实现（pipe mode）
```

## 3. Key Interfaces

```java
/**
 * UI 提供者主接口。通过 ServiceLoader 发现实现。
 */
public interface UIProvider {
    UIRenderer renderer();
    PermissionPrompter permissionPrompter();
    InputReader inputReader();
    ProgressReporter progressReporter();
    void initialize(UIContext context);
    void shutdown();
}

/**
 * 消息渲染接口。
 */
public interface UIRenderer {
    /** 渲染流式文本片段（token by token） */
    void renderStreamingText(String text);

    /** 渲染完整的 assistant 消息 */
    void renderAssistantMessage(AssistantMessage message);

    /** 渲染工具调用结果 */
    void renderToolResult(String toolName, String result, boolean isError);

    /** 渲染工具调用前的描述 */
    void renderToolInvocation(String toolName, String description);

    /** 渲染信息消息 */
    void renderInfo(String message);

    /** 渲染错误消息 */
    void renderError(String message);

    /** 渲染警告消息 */
    void renderWarning(String message);

    /** 渲染 Markdown 内容 */
    void renderMarkdown(String markdown);

    /** 清屏 */
    void clear();
}

/**
 * 权限审批接口。
 */
public interface PermissionPrompter {
    /**
     * 提示用户批准工具执行。
     *
     * @return CompletableFuture，允许异步等待用户输入
     */
    CompletableFuture<PermissionDecision> promptForPermission(PermissionRequest request);
}

public record PermissionRequest(
    String toolName,
    String description,
    String details,          // 工具输入的可读描述
    List<String> suggestions // 建议操作
) {}

public sealed interface PermissionDecision permits
    PermissionDecision.Approved,
    PermissionDecision.Denied,
    PermissionDecision.AlwaysAllow {

    record Approved() implements PermissionDecision {}
    record Denied(String reason) implements PermissionDecision {}
    record AlwaysAllow() implements PermissionDecision {}  // 添加到 alwaysAllow 规则

    static PermissionDecision approved() { return new Approved(); }
    static PermissionDecision denied(String reason) { return new Denied(reason); }
    static PermissionDecision alwaysAllow() { return new AlwaysAllow(); }
}

/**
 * 用户输入接口。
 */
public interface InputReader {
    /** 读取一行用户输入 */
    String readLine(String prompt);

    /** 读取多行输入 */
    String readMultiLine(String prompt);

    /** 是否可交互 */
    boolean isInteractive();
}

/**
 * 进度报告接口。
 */
public interface ProgressReporter {
    /** 开始一个进度指示器 */
    ProgressHandle startProgress(String label);

    /** 更新进度 */
    void updateProgress(ProgressHandle handle, String message);

    /** 结束进度 */
    void endProgress(ProgressHandle handle);
}
```

## 4. TDD Test Plan

### 4.1 Contract Tests

```
UIRendererContractTest (abstract, 每个实现都必须通过)
├── testRenderStreamingText_notNull
├── testRenderAssistantMessage_displays
├── testRenderToolResult_success
├── testRenderToolResult_error
├── testRenderInfo
├── testRenderError
├── testRenderWarning
├── testRenderMarkdown
└── testClear

PermissionPrompterContractTest
├── testPromptReturnsDecision
├── testPromptTimeout (30s)
├── testApprovedDecision
├── testDeniedDecision
└── testAlwaysAllowDecision

InputReaderContractTest
├── testReadLineReturnsInput
├── testReadMultiLine
├── testIsInteractive
└── testReadLineEOF
```

### 4.2 Acceptance Criteria

- [ ] UIProvider SPI 可通过 ServiceLoader 发现实现
- [ ] JLineUIProvider 实现所有接口
- [ ] HeadlessUIProvider 实现管道模式
- [ ] 权限审批支持 approve/deny/alwaysAllow 三种决策
- [ ] 进度报告支持开始/更新/结束生命周期
- [ ] 所有实现通过 Contract Test
