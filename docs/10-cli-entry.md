# Module 10: claude-cli - CLI Entry Point

## 1. Overview

CLI 入口、REPL 交互循环、斜杠命令系统。

**对应原始文件：**
- `src/entrypoints/cli.tsx` — 入口
- `src/main.tsx` (~8.5K lines) — Commander.js CLI 定义
- `src/commands.ts` — 命令注册
- `src/commands/` (95+ 目录) — 斜杠命令实现

## 2. Package Structure

```
com.claudecode.cli/
├── ClaudeCodeApp.java             # Main 入口 + Picocli 定义
├── ClaudeCodeRunner.java          # 启动/初始化编排
│
├── repl/
│   ├── Repl.java                  # REPL 交互循环
│   ├── InputHandler.java          # 输入处理（斜杠命令检测）
│   ├── OutputRenderer.java        # 输出渲染（Markdown/ANSI）
│   ├── ProgressDisplay.java       # 进度显示
│   └── PromptBuilder.java         # 提示符构建
│
├── commands/
│   ├── CommandRegistry.java       # 斜杠命令注册表
│   ├── SlashCommand.java          # 斜杠命令接口
│   ├── CompactCommand.java        # /compact
│   ├── CostCommand.java           # /cost
│   ├── HelpCommand.java           # /help
│   ├── DoctorCommand.java         # /doctor
│   ├── ConfigCommand.java         # /config
│   ├── ExitCommand.java           # /exit
│   ├── ClearCommand.java          # /clear
│   ├── UndoCommand.java           # /undo
│   ├── ModelCommand.java          # /model
│   ├── PermissionsCommand.java    # /permissions
│   ├── InitCommand.java           # /init
│   ├── SessionCommand.java        # /session
│   ├── MemoryCommand.java         # /memory
│   ├── StatusCommand.java         # /status
│   ├── DiffCommand.java           # /diff
│   └── McpCommand.java            # /mcp
│
├── pipe/
│   ├── PipeMode.java              # 管道模式（非交互）
│   └── PipeOutputFormatter.java   # 管道输出格式化
│
└── init/
    ├── TrustDialog.java           # 信任确认对话
    ├── BootstrapInitializer.java  # 引导初始化
    └── VersionChecker.java        # 版本检查
```

## 3. Key Designs

### 3.1 Main Entry (Picocli)

```java
@Command(
    name = "claude",
    description = "Claude Code - AI coding assistant",
    mixinStandardHelpOptions = true,
    version = "1.0.0"
)
public class ClaudeCodeApp implements Callable<Integer> {

    @Option(names = {"-m", "--model"}, description = "Model to use")
    private String model;

    @Option(names = {"-p", "--print"}, description = "Non-interactive pipe mode")
    private boolean pipeMode;

    @Option(names = {"-c", "--input"}, description = "Initial prompt")
    private String initialPrompt;

    @Option(names = {"--resume"}, description = "Resume session",
            arity = "0..1", fallbackValue = "last")
    private String resumeSession;

    @Option(names = {"--cwd"}, description = "Working directory")
    private Path cwd;

    @Option(names = {"--model-override"}, description = "Override model")
    private String modelOverride;

    @Option(names = {"--permissions"}, description = "Permission mode")
    private String permissionMode;

    @Option(names = {"--settings"}, description = "Settings file path")
    private Path settingsPath;

    @Option(names = {"--debug"}, description = "Enable debug logging")
    private boolean debug;

    @Option(names = {"--no-trust"}, description = "Skip trust dialog")
    private boolean noTrust;

    @Parameters(description = "Initial prompt (positional)")
    private List<String> positionalArgs;

    @Override
    public Integer call() {
        var runner = new ClaudeCodeRunner(this);
        return runner.run();
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new ClaudeCodeApp()).execute(args);
        System.exit(exitCode);
    }
}
```

### 3.2 Runner (Initialization)

```java
public class ClaudeCodeRunner {
    private final ClaudeCodeApp app;

    public int run() {
        try {
            // 1. Setup working directory
            var workDir = app.getCwd() != null ? app.getCwd() : Path.of(".");
            workDir = workDir.toAbsolutePath().normalize();

            // 2. Initialize config
            var configManager = new ConfigManager(
                findProjectRoot(workDir), Path.of(System.getProperty("user.home")),
                buildCliArgs());

            // 3. Initialize session
            SessionState state;
            if (app.getResumeSession() != null) {
                state = resumeSession(app.getResumeSession(), workDir, configManager);
            } else {
                state = SessionState.create(workDir);
            }

            // 4. Trust dialog (interactive only)
            if (!app.isPipeMode() && !app.isNoTrust()) {
                var trust = new TrustDialog(workDir);
                if (!trust.checkAndPrompt()) return 1;
            }

            // 5. Initialize components
            var apiClient = createApiClient(configManager);
            var toolRegistrar = new ToolRegistrar();
            var permissionEngine = createPermissionEngine(configManager);
            var contextBuilder = createContextBuilder(configManager, workDir);
            var mcpManager = new McpManager(new McpConfigLoader(configManager));

            // 6. Initialize MCP
            mcpManager.initialize();
            var mcpTools = mcpManager.getAllTools();

            // 7. Create QueryEngine
            var queryEngine = new QueryEngine(
                apiClient, toolRegistrar, permissionEngine,
                contextBuilder, state, configManager);

            // 8. Register MCP tools
            var toolPool = toolRegistrar.assembleToolPool(
                getPermissionContext(configManager), mcpTools);

            // 9. Run REPL or Pipe mode
            if (app.isPipeMode()) {
                return runPipeMode(queryEngine);
            } else {
                return runRepl(queryEngine, toolPool, configManager);
            }

        } catch (Exception e) {
            System.err.println("Fatal error: " + e.getMessage());
            if (app.isDebug()) e.printStackTrace();
            return 1;
        }
    }
}
```

### 3.3 REPL

```java
/**
 * 交互式 REPL 循环。
 * 使用 JLine3 实现终端交互。
 */
public class Repl {
    private final QueryEngine queryEngine;
    private final CommandRegistry commandRegistry;
    private final OutputRenderer renderer;
    private final Terminal terminal;
    private final LineReader lineReader;
    private volatile boolean running = true;

    public Repl(QueryEngine queryEngine, ToolPool toolPool,
                ConfigManager configManager) {
        this.queryEngine = queryEngine;
        this.commandRegistry = new CommandRegistry(queryEngine, configManager);
        this.renderer = new OutputRenderer();

        // JLine3 setup
        this.terminal = TerminalBuilder.builder()
            .system(true)
            .build();

        this.lineReader = LineReaderBuilder.builder()
            .terminal(terminal)
            .completer(buildCompleter())
            .build();
    }

    /**
     * 主 REPL 循环。
     */
    public int run() {
        renderer.renderWelcome();

        while (running) {
            try {
                String input = lineReader.readLine(buildPrompt());

                if (input == null || input.isBlank()) continue;

                // 检查斜杠命令
                if (input.startsWith("/")) {
                    handleSlashCommand(input);
                    continue;
                }

                // 检查 ! 前缀（直接执行 shell 命令）
                if (input.startsWith("!")) {
                    handleShellCommand(input.substring(1).trim());
                    continue;
                }

                // 提交给 QueryEngine
                handleUserInput(input);

            } catch (UserInterruptException e) {
                // Ctrl+C
                renderer.renderInfo("Use /exit to quit.");
            } catch (EndOfFileException e) {
                // Ctrl+D
                running = false;
            }
        }

        return 0;
    }

    private void handleUserInput(String input) {
        var events = queryEngine.submitMessage(input);

        while (events.hasNext()) {
            var event = events.next();
            switch (event) {
                case QueryEvent.StreamEventWrapper e -> {
                    if (e.event() instanceof StreamEvent.ContentBlockDelta delta) {
                        renderer.renderStreamingText(delta.text());
                    }
                }
                case QueryEvent.AssistantMessageEvent e ->
                    renderer.renderAssistantMessage(e.message());
                case QueryEvent.ToolResultEvent e ->
                    renderer.renderToolResult(e.resultMessage());
                case QueryEvent.ToolProgressEvent e ->
                    renderer.renderProgress(e.progress());
                case QueryEvent.CompactionEvent e ->
                    renderer.renderInfo("Conversation compacted. " +
                        "Saved ~" + e.result().tokensSaved() + " tokens.");
                case QueryEvent.ErrorEvent e ->
                    renderer.renderError(e.error());
                case QueryEvent.RetryEvent e ->
                    renderer.renderInfo("Retrying (attempt " + e.attempt() +
                        ") in " + e.delayMs() + "ms: " + e.reason());
            }
        }
    }

    private void handleSlashCommand(String input) {
        var parts = input.substring(1).split("\\s+", 2);
        var commandName = parts[0];
        var args = parts.length > 1 ? parts[1] : "";

        var command = commandRegistry.find(commandName);
        if (command == null) {
            renderer.renderError("Unknown command: /" + commandName +
                ". Type /help for available commands.");
            return;
        }

        command.execute(args, new CommandContext(queryEngine, renderer));
    }

    private String buildPrompt() {
        var cost = queryEngine.getCostTracker().getState().totalCostUSD();
        var cwd = Path.of(System.getProperty("user.dir")).getFileName();
        return String.format("\n%s [%s] $%.2f > ", cwd, getModel(), cost);
    }

    private Completer buildCompleter() {
        // 斜杠命令自动补全
        var commands = commandRegistry.allCommandNames().stream()
            .map(name -> "/" + name)
            .toArray(String[]::new);
        return new StringsCompleter(commands);
    }
}
```

### 3.4 Slash Command Interface

```java
/**
 * 斜杠命令接口。
 */
public interface SlashCommand {
    String name();
    String description();
    default String argumentHint() { return ""; }
    default boolean isEnabled() { return true; }

    void execute(String args, CommandContext context);
}

public record CommandContext(
    QueryEngine queryEngine,
    OutputRenderer renderer
) {}

/**
 * 命令注册表。
 */
public class CommandRegistry {
    private final Map<String, SlashCommand> commands = new LinkedHashMap<>();

    public CommandRegistry(QueryEngine engine, ConfigManager config) {
        register(new HelpCommand(this));
        register(new CompactCommand(engine));
        register(new CostCommand(engine));
        register(new ClearCommand(engine));
        register(new UndoCommand(engine));
        register(new ExitCommand());
        register(new ModelCommand(engine, config));
        register(new DoctorCommand(config));
        register(new ConfigCommand(config));
        register(new InitCommand());
        register(new SessionCommand(engine));
        register(new MemoryCommand(config));
        register(new StatusCommand(engine));
        register(new DiffCommand());
        register(new McpCommand());
        register(new PermissionsCommand(config));
    }

    public void register(SlashCommand command) {
        commands.put(command.name(), command);
    }

    public SlashCommand find(String name) {
        return commands.get(name);
    }

    public List<String> allCommandNames() {
        return commands.values().stream()
            .filter(SlashCommand::isEnabled)
            .map(SlashCommand::name)
            .toList();
    }
}
```

### 3.5 Key Slash Commands

```java
public class CompactCommand implements SlashCommand {
    private final QueryEngine engine;

    @Override public String name() { return "compact"; }
    @Override public String description() { return "Compress conversation history"; }
    @Override public String argumentHint() { return "<optional instructions>"; }

    @Override
    public void execute(String args, CommandContext ctx) {
        ctx.renderer().renderInfo("Compacting conversation...");
        var result = engine.compact(args.isEmpty() ? null : args);
        if (result.success()) {
            ctx.renderer().renderInfo("Compacted. Saved ~" +
                result.tokensSaved() + " tokens.");
        } else {
            ctx.renderer().renderError("Compaction failed: " + result.error());
        }
    }
}

public class CostCommand implements SlashCommand {
    @Override public String name() { return "cost"; }
    @Override public String description() { return "Show token usage and costs"; }

    @Override
    public void execute(String args, CommandContext ctx) {
        ctx.renderer().renderInfo(ctx.queryEngine().getCostTracker().formatCost());
    }
}

public class HelpCommand implements SlashCommand {
    private final CommandRegistry registry;

    @Override public String name() { return "help"; }
    @Override public String description() { return "Show available commands"; }

    @Override
    public void execute(String args, CommandContext ctx) {
        var sb = new StringBuilder("Available commands:\n\n");
        for (var name : registry.allCommandNames()) {
            var cmd = registry.find(name);
            sb.append("  /").append(name);
            if (!cmd.argumentHint().isEmpty()) {
                sb.append(" ").append(cmd.argumentHint());
            }
            sb.append("\n    ").append(cmd.description()).append("\n\n");
        }
        ctx.renderer().renderInfo(sb.toString());
    }
}

public class DoctorCommand implements SlashCommand {
    @Override public String name() { return "doctor"; }
    @Override public String description() { return "Diagnose installation/settings"; }

    @Override
    public void execute(String args, CommandContext ctx) {
        var checks = new ArrayList<String>();

        // Check API key
        checks.add(checkApiKey());
        // Check git
        checks.add(checkGit());
        // Check ripgrep
        checks.add(checkRipgrep());
        // Check settings files
        checks.add(checkSettingsFiles());
        // Check MCP servers
        checks.add(checkMcpServers());

        ctx.renderer().renderInfo(String.join("\n", checks));
    }
}

public class ExitCommand implements SlashCommand {
    @Override public String name() { return "exit"; }
    @Override public String description() { return "Exit Claude Code"; }

    @Override
    public void execute(String args, CommandContext ctx) {
        throw new ExitException(0);  // 优雅退出
    }
}
```

### 3.6 Pipe Mode

```java
/**
 * 管道（非交互）模式。
 * 对应 TS 版 -p / --print 模式。
 */
public class PipeMode {
    private final QueryEngine queryEngine;

    /**
     * 读取 stdin，发送到 Claude，输出到 stdout。
     */
    public int run(String initialPrompt) {
        // 从 stdin 或 CLI 参数获取输入
        String input;
        if (initialPrompt != null) {
            input = initialPrompt;
        } else {
            input = readStdin();
        }

        if (input.isBlank()) {
            System.err.println("No input provided");
            return 1;
        }

        // 执行查询
        var events = queryEngine.submitMessage(input);
        var output = new StringBuilder();

        while (events.hasNext()) {
            var event = events.next();
            if (event instanceof QueryEvent.AssistantMessageEvent e) {
                for (var block : e.message().content()) {
                    if (block instanceof TextBlock text) {
                        output.append(text.text());
                    }
                }
            }
        }

        System.out.print(output);
        return 0;
    }

    private String readStdin() {
        try {
            return new String(System.in.readAllBytes());
        } catch (IOException e) {
            return "";
        }
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
ClaudeCodeAppTest
├── testParseModelFlag
├── testParsePipeMode
├── testParseInitialPrompt
├── testParseResumeSession
├── testParseCwd
├── testParseDebug
├── testParseMultipleFlags
└── testParsePositionalArgs

ReplTest
├── testHandleSimpleInput
├── testHandleSlashCommand
├── testHandleShellCommand (! prefix)
├── testHandleEmptyInput
├── testHandleCtrlC
├── testHandleCtrlD
├── testBuildPrompt
├── testSlashCommandCompletion
└── testStreamingOutput

CommandRegistryTest
├── testAllCommandsRegistered
├── testFindByName
├── testFindUnknown
├── testAllCommandNames
├── testDisabledCommandsFiltered
└── testNoDuplicateNames

CompactCommandTest
├── testCompactSuccess
├── testCompactWithInstructions
├── testCompactFailure
└── testCompactTooFewMessages

CostCommandTest
├── testDisplayCost
├── testDisplayMultiModelCost
└── testDisplayZeroCost

HelpCommandTest
├── testShowAllCommands
├── testShowArgumentHints
└── testShowDescriptions

DoctorCommandTest
├── testCheckApiKey
├── testCheckGit
├── testCheckRipgrep
├── testCheckSettingsFiles
└── testAllChecksPass

PipeModeTest
├── testRunWithInitialPrompt
├── testRunWithStdin
├── testRunEmptyInput
├── testOutputFormat
└── testExitCode

InputHandlerTest
├── testDetectSlashCommand
├── testDetectShellCommand
├── testNormalInput
├── testBlankInput
└── testMultilineInput

OutputRendererTest
├── testRenderStreamingText
├── testRenderAssistantMessage
├── testRenderToolResult
├── testRenderProgress
├── testRenderError
├── testRenderInfo
├── testRenderWelcome
└── testMarkdownFormatting
```

### 4.2 Integration Tests

```
CliIntegrationTest
├── testFullInteractiveSession (模拟输入/输出)
├── testPipeModeEndToEnd ("echo prompt | claude -p")
├── testResumeSession
├── testSlashCommandExecution
├── testModelSwitch (/model)
├── testDoctorOutput
└── testExitCleanup

StartupIntegrationTest
├── testFirstRunInitialization
├── testResumeExistingSession
├── testCustomCwd
├── testCustomSettings
├── testMissingApiKey (优雅提示)
└── testMcpServerInitialization
```

### 4.3 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **CLI 参数解析** | Picocli test support | picocli-codegen |
| **REPL 交互** | 模拟 Terminal 输入/输出 | JLine3 DumbTerminal |
| **斜杠命令** | 每个命令独立测试 | JUnit + Mockito |
| **管道模式** | 重定向 stdin/stdout | ProcessBuilder |
| **启动流程** | 端到端初始化测试 | JUnit |
| **输出格式** | 快照测试比对输出 | Approval tests |

### 4.4 Acceptance Criteria

- [ ] CLI 支持 -m, -p, -c, --resume, --cwd, --debug 等核心参数
- [ ] REPL 交互循环正常工作（输入 → 流式输出 → 下一轮）
- [ ] 斜杠命令系统正确分发和执行
- [ ] /help 列出所有可用命令
- [ ] /compact 正确触发会话压缩
- [ ] /cost 正确显示成本
- [ ] /exit 优雅退出
- [ ] 管道模式（-p）可从 stdin 读取并输出到 stdout
- [ ] 会话恢复（--resume）可加载历史并继续
- [ ] 缺少 API Key 时给出友好提示
