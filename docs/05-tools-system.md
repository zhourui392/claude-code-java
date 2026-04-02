# Module 05: claude-tools - Tool Implementations

## 1. Overview

所有内置工具的 Java 实现。每个工具实现 `Tool<I, O>` 接口。

**对应原始文件：**
- `src/tools/` (57 个工具目录)
- `src/tools.ts` — 工具注册与过滤
- `src/Tool.ts` — 工具接口与构建器

## 2. Package Structure

```
com.claudecode.tools/
├── ToolRegistrar.java             # 工具注册表（对应 tools.ts）
├── ToolPool.java                  # 工具池（built-in + MCP 合并）
├── AbstractTool.java              # 工具基类（默认实现）
│
├── bash/
│   ├── BashTool.java              # Bash 命令执行
│   ├── BashToolInput.java         # Record: command, timeout, background
│   ├── BashToolOutput.java        # Record: exitCode, stdout, stderr, durationMs
│   └── BashExecutor.java          # ProcessBuilder 封装
│
├── file/
│   ├── FileReadTool.java          # 文件读取
│   ├── FileReadInput.java         # Record: filePath, offset, limit, pages
│   ├── FileReadOutput.java        # Record: content, totalLines, isTruncated
│   ├── FileWriteTool.java         # 文件写入（创建/覆盖）
│   ├── FileWriteInput.java        # Record: filePath, content
│   ├── FileWriteOutput.java       # Record: type, filePath, structuredPatch, gitDiff
│   ├── FileEditTool.java          # 文件编辑（字符串替换）
│   ├── FileEditInput.java         # Record: filePath, oldString, newString, replaceAll
│   ├── FileEditOutput.java        # Record: same as FileWriteOutput
│   ├── FileUtils.java             # 文件操作工具类
│   └── DiffGenerator.java         # Git diff 生成
│
├── search/
│   ├── GlobTool.java              # 文件模式搜索
│   ├── GlobInput.java             # Record: pattern, path
│   ├── GlobOutput.java            # Record: filenames, numFiles, truncated, durationMs
│   ├── GrepTool.java              # 内容正则搜索
│   ├── GrepInput.java             # Record: pattern, path, glob, outputMode, context...
│   ├── GrepOutput.java            # Record: matches, durationMs
│   └── RipGrepRunner.java         # ripgrep 进程封装 (fallback to Java regex)
│
├── web/
│   ├── WebFetchTool.java          # URL 内容获取
│   ├── WebFetchInput.java         # Record: url, prompt
│   ├── WebFetchOutput.java        # Record: bytes, code, result, durationMs, url
│   ├── WebSearchTool.java         # Web 搜索
│   ├── WebSearchInput.java        # Record: query, allowedDomains, blockedDomains
│   ├── WebSearchOutput.java       # Record: query, results, durationSeconds
│   └── HtmlToMarkdown.java        # HTML→Markdown 转换
│
├── agent/
│   ├── AgentTool.java             # 子代理工具
│   ├── AgentToolInput.java        # Record: description, prompt, subagentType, model...
│   ├── AgentToolOutput.java       # Record: result
│   ├── AgentRunner.java           # 代理执行器
│   ├── AgentDefinition.java       # 代理定义
│   └── AgentDefinitionLoader.java # 代理定义加载
│
├── task/
│   ├── TaskCreateTool.java        # 创建任务
│   ├── TaskGetTool.java           # 获取任务
│   ├── TaskUpdateTool.java        # 更新任务
│   ├── TaskListTool.java          # 列出任务
│   ├── TaskOutputTool.java        # 任务输出
│   ├── TaskStopTool.java          # 停止任务
│   ├── TaskStore.java             # 任务存储
│   └── Task.java                  # 任务实体
│
├── worktree/
│   ├── EnterWorktreeTool.java     # 进入 git worktree
│   ├── ExitWorktreeTool.java      # 退出 git worktree
│   └── WorktreeManager.java       # Worktree 管理
│
├── mcp/
│   ├── McpToolWrapper.java        # MCP 工具包装器
│   ├── ListMcpResourcesTool.java  # 列出 MCP 资源
│   └── ReadMcpResourceTool.java   # 读取 MCP 资源
│
├── notebook/
│   ├── NotebookEditTool.java      # Jupyter notebook 编辑
│   ├── NotebookEditInput.java     # Record: notebookPath, cellId, newSource, editMode
│   └── NotebookParser.java        # .ipynb JSON 解析
│
└── misc/
    ├── AskUserQuestionTool.java   # 向用户提问
    ├── SkillTool.java             # 执行 skill/command
    ├── EnterPlanModeTool.java     # 进入 plan mode
    ├── ExitPlanModeTool.java      # 退出 plan mode
    ├── SendMessageTool.java       # 发送消息给代理
    ├── SleepTool.java             # 等待
    └── ToolSearchTool.java        # 搜索可用工具
```

## 3. Key Designs

### 3.1 Abstract Tool Base

```java
/**
 * 工具基类，提供默认实现。
 * 对应 TS 版 buildTool() + TOOL_DEFAULTS。
 */
public abstract class AbstractTool<I, O> implements Tool<I, O> {

    @Override
    public boolean isEnabled() { return true; }

    @Override
    public boolean isReadOnly(I input) { return false; }

    @Override
    public boolean isConcurrencySafe(I input) { return false; }

    @Override
    public boolean isDestructive(I input) { return false; }

    @Override
    public int maxResultSizeChars() { return 100_000; }

    @Override
    public ValidationResult validateInput(I input, ToolContext context) {
        return ValidationResult.valid();
    }

    @Override
    public PermissionResult checkPermission(I input, PermissionContext context) {
        return PermissionResult.allow();
    }

    /**
     * 截断过长的结果。
     */
    protected String truncateResult(String result) {
        if (result.length() <= maxResultSizeChars()) return result;
        return result.substring(0, maxResultSizeChars()) +
               "\n... (truncated, " + result.length() + " total chars)";
    }
}
```

### 3.2 Tool Registrar

```java
/**
 * 工具注册与管理。
 * 对应 TS 版 src/tools.ts 的 getAllBaseTools() / getTools()。
 */
public class ToolRegistrar {
    private final List<Tool<?, ?>> builtinTools;

    public ToolRegistrar() {
        this.builtinTools = registerAllTools();
    }

    private List<Tool<?, ?>> registerAllTools() {
        return List.of(
            new BashTool(),
            new FileReadTool(),
            new FileWriteTool(),
            new FileEditTool(),
            new GlobTool(),
            new GrepTool(),
            new WebFetchTool(),
            new WebSearchTool(),
            new AgentTool(),
            new TaskCreateTool(),
            new TaskGetTool(),
            new TaskUpdateTool(),
            new TaskListTool(),
            new TaskOutputTool(),
            new TaskStopTool(),
            new NotebookEditTool(),
            new EnterWorktreeTool(),
            new ExitWorktreeTool(),
            new AskUserQuestionTool(),
            new SkillTool(),
            new EnterPlanModeTool(),
            new ExitPlanModeTool(),
            new SendMessageTool(),
            new SleepTool(),
            new ToolSearchTool()
        );
    }

    /**
     * 获取当前可用的工具（根据权限上下文过滤）。
     */
    public List<Tool<?, ?>> getAvailableTools(ToolPermissionContext context) {
        return builtinTools.stream()
            .filter(Tool::isEnabled)
            .filter(tool -> !isDeniedByRule(tool, context))
            .toList();
    }

    /**
     * 合并 built-in + MCP 工具，去重。
     * 对应 TS 版 assembleToolPool()。
     */
    public ToolPool assembleToolPool(
            ToolPermissionContext context,
            List<Tool<?, ?>> mcpTools) {

        var available = getAvailableTools(context);
        var merged = new LinkedHashMap<String, Tool<?, ?>>();

        // Built-in 优先
        for (var tool : available) {
            merged.put(tool.name(), tool);
        }
        // MCP 工具补充（不覆盖同名 built-in）
        for (var tool : mcpTools) {
            merged.putIfAbsent(tool.name(), tool);
        }

        return new ToolPool(List.copyOf(merged.values()));
    }

    /**
     * 按名称查找工具（支持别名）。
     */
    public Optional<Tool<?, ?>> findByName(String name) {
        return builtinTools.stream()
            .filter(t -> t.name().equals(name) ||
                         t.aliases().contains(name))
            .findFirst();
    }
}
```

### 3.3 BashTool Implementation

```java
public class BashTool extends AbstractTool<BashToolInput, BashToolOutput> {

    @Override
    public String name() { return "Bash"; }

    @Override
    public String description(ToolContext context) {
        return "Executes a given bash command and returns its output.";
    }

    @Override
    public boolean isConcurrencySafe(BashToolInput input) {
        return input.background();
    }

    @Override
    public BashToolInput parseInput(JsonNode raw) {
        return new BashToolInput(
            raw.get("command").asText(),
            raw.has("timeout_ms") ? raw.get("timeout_ms").asInt() : 120_000,
            raw.has("background") && raw.get("background").asBoolean()
        );
    }

    @Override
    public ToolResult<BashToolOutput> execute(
            BashToolInput input, ToolContext context,
            ToolCallProgress<BashToolOutput> onProgress) {

        var executor = new BashExecutor(context.cwd());
        var result = executor.execute(
            input.command(),
            input.timeoutMs(),
            input.background()
        );

        return ToolResult.success(result);
    }

    @Override
    public String prompt(ToolContext context) {
        return """
            Executes a given bash command and returns its output.
            ...
            """;
    }
}

/**
 * Bash 命令执行器。
 * 使用 ProcessBuilder 执行 shell 命令。
 */
public class BashExecutor {
    private final Path workingDir;

    public BashToolOutput execute(String command, int timeoutMs, boolean background) {
        long startTime = System.currentTimeMillis();

        var pb = new ProcessBuilder("bash", "-c", command)
            .directory(workingDir.toFile())
            .redirectErrorStream(false);

        try {
            var process = pb.start();

            if (background) {
                // Background mode: return immediately
                return new BashToolOutput(0, "", "",
                    System.currentTimeMillis() - startTime, true);
            }

            boolean finished = process.waitFor(timeoutMs, TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return new BashToolOutput(-1,
                    "", "Command timed out after " + timeoutMs + "ms",
                    timeoutMs, false);
            }

            String stdout = readStream(process.getInputStream());
            String stderr = readStream(process.getErrorStream());

            return new BashToolOutput(
                process.exitValue(), stdout, stderr,
                System.currentTimeMillis() - startTime, false
            );
        } catch (Exception e) {
            return new BashToolOutput(-1, "", e.getMessage(),
                System.currentTimeMillis() - startTime, false);
        }
    }
}
```

### 3.4 FileReadTool Implementation

```java
public class FileReadTool extends AbstractTool<FileReadInput, FileReadOutput> {

    private static final Set<String> BLOCKED_PATHS = Set.of(
        "/dev/zero", "/dev/random", "/dev/urandom",
        "/dev/stdin", "/dev/stdout", "/dev/stderr"
    );
    private static final int DEFAULT_LINE_LIMIT = 2000;

    @Override
    public String name() { return "Read"; }

    @Override
    public boolean isReadOnly(FileReadInput input) { return true; }

    @Override
    public boolean isConcurrencySafe(FileReadInput input) { return true; }

    @Override
    public FileReadInput parseInput(JsonNode raw) {
        return new FileReadInput(
            raw.get("file_path").asText(),
            raw.has("offset") ? raw.get("offset").asInt() : 0,
            raw.has("limit") ? raw.get("limit").asInt() : DEFAULT_LINE_LIMIT,
            raw.has("pages") ? raw.get("pages").asText() : null
        );
    }

    @Override
    public ValidationResult validateInput(FileReadInput input, ToolContext context) {
        if (BLOCKED_PATHS.contains(input.filePath())) {
            return ValidationResult.invalid("Blocked device path: " + input.filePath());
        }
        if (!Path.of(input.filePath()).isAbsolute()) {
            return ValidationResult.invalid("Path must be absolute");
        }
        return ValidationResult.valid();
    }

    @Override
    public PermissionResult checkPermission(
            FileReadInput input, PermissionContext context) {
        return context.filePermissionChecker()
            .checkReadPermission(input.filePath(), name(), context.toolPermissionContext());
    }

    @Override
    public ToolResult<FileReadOutput> execute(
            FileReadInput input, ToolContext context,
            ToolCallProgress<FileReadOutput> onProgress) {

        var path = Path.of(input.filePath());

        if (!Files.exists(path)) {
            // 尝试查找相似文件
            var suggestion = FileUtils.findSimilarFile(path);
            var msg = "File not found: " + input.filePath();
            if (suggestion != null) msg += "\nDid you mean: " + suggestion;
            return ToolResult.error(new FileReadOutput(msg, 0, false));
        }

        // 检测文件类型
        var mimeType = FileUtils.detectMimeType(path);

        if (FileUtils.isImageType(mimeType)) {
            // 图片: 返回 base64 (供 API 消费)
            var content = FileUtils.readImageAsBase64(path);
            return ToolResult.success(new FileReadOutput(content, 0, false));
        }

        if (FileUtils.isPdfType(mimeType)) {
            // PDF: 提取文本
            var content = FileUtils.extractPdfText(path, input.pages());
            return ToolResult.success(new FileReadOutput(content, 0, false));
        }

        if (path.toString().endsWith(".ipynb")) {
            // Jupyter notebook
            var content = NotebookParser.readNotebook(path);
            return ToolResult.success(new FileReadOutput(content, 0, false));
        }

        // 文本文件: 按行读取
        var lines = FileUtils.readLines(path);
        int totalLines = lines.size();

        int offset = input.offset();
        int limit = input.limit();
        var selectedLines = lines.subList(
            Math.min(offset, totalLines),
            Math.min(offset + limit, totalLines)
        );

        // 添加行号
        var numbered = FileUtils.addLineNumbers(selectedLines, offset + 1);
        boolean truncated = (offset + limit) < totalLines;

        return ToolResult.success(
            new FileReadOutput(numbered, totalLines, truncated));
    }
}
```

### 3.5 FileEditTool Implementation

```java
public class FileEditTool extends AbstractTool<FileEditInput, FileEditOutput> {

    @Override
    public String name() { return "Edit"; }

    @Override
    public FileEditInput parseInput(JsonNode raw) {
        return new FileEditInput(
            raw.get("file_path").asText(),
            raw.get("old_string").asText(),
            raw.get("new_string").asText(),
            raw.has("replace_all") && raw.get("replace_all").asBoolean()
        );
    }

    @Override
    public ValidationResult validateInput(FileEditInput input, ToolContext context) {
        if (input.oldString().equals(input.newString())) {
            return ValidationResult.invalid("old_string and new_string must be different");
        }
        return ValidationResult.valid();
    }

    @Override
    public ToolResult<FileEditOutput> execute(
            FileEditInput input, ToolContext context,
            ToolCallProgress<FileEditOutput> onProgress) {

        var path = Path.of(input.filePath());

        if (!Files.exists(path)) {
            return ToolResult.error(new FileEditOutput("File not found: " + input.filePath()));
        }

        String original = FileUtils.readFileContent(path);

        // 查找 old_string
        if (!original.contains(input.oldString())) {
            return ToolResult.error(new FileEditOutput(
                "old_string not found in file. Make sure it matches exactly."));
        }

        // 检查唯一性（replace_all=false 时）
        if (!input.replaceAll()) {
            int count = countOccurrences(original, input.oldString());
            if (count > 1) {
                return ToolResult.error(new FileEditOutput(
                    "old_string appears " + count + " times. " +
                    "Use replace_all=true or provide more context."));
            }
        }

        // 执行替换
        String modified;
        if (input.replaceAll()) {
            modified = original.replace(input.oldString(), input.newString());
        } else {
            int idx = original.indexOf(input.oldString());
            modified = original.substring(0, idx) +
                       input.newString() +
                       original.substring(idx + input.oldString().length());
        }

        // 写入文件
        FileUtils.writeFileContent(path, modified);

        // 生成 diff
        var patch = DiffGenerator.generatePatch(original, modified, input.filePath());
        var gitDiff = DiffGenerator.generateGitDiff(path);

        return ToolResult.success(new FileEditOutput(
            input.filePath(), patch, gitDiff, original));
    }
}
```

### 3.6 GrepTool Implementation

```java
public class GrepTool extends AbstractTool<GrepInput, GrepOutput> {

    @Override
    public String name() { return "Grep"; }

    @Override
    public boolean isReadOnly(GrepInput input) { return true; }

    @Override
    public boolean isConcurrencySafe(GrepInput input) { return true; }

    @Override
    public ToolResult<GrepOutput> execute(
            GrepInput input, ToolContext context,
            ToolCallProgress<GrepOutput> onProgress) {

        long startTime = System.currentTimeMillis();

        var runner = new RipGrepRunner(context.cwd());
        var args = buildArgs(input);
        var result = runner.run(args);

        // Apply head_limit and offset
        var lines = result.lines();
        if (input.offset() > 0) {
            lines = lines.subList(Math.min(input.offset(), lines.size()), lines.size());
        }
        int headLimit = input.headLimit() > 0 ? input.headLimit() : 250;
        if (lines.size() > headLimit) {
            lines = lines.subList(0, headLimit);
        }

        long durationMs = System.currentTimeMillis() - startTime;
        return ToolResult.success(new GrepOutput(lines, durationMs));
    }

    private List<String> buildArgs(GrepInput input) {
        var args = new ArrayList<String>();
        args.add(input.pattern());

        if (input.caseInsensitive()) args.add("-i");
        if (input.multiline()) { args.add("-U"); args.add("--multiline-dotall"); }

        switch (input.outputMode()) {
            case "files_with_matches" -> args.add("--files-with-matches");
            case "count" -> args.add("--count");
            case "content" -> {
                if (input.lineNumbers()) args.add("-n");
                if (input.beforeContext() > 0) args.addAll(List.of("-B", String.valueOf(input.beforeContext())));
                if (input.afterContext() > 0) args.addAll(List.of("-A", String.valueOf(input.afterContext())));
                if (input.context() > 0) args.addAll(List.of("-C", String.valueOf(input.context())));
            }
        }

        if (input.glob() != null) args.addAll(List.of("--glob", input.glob()));
        if (input.type() != null) args.addAll(List.of("--type", input.type()));

        // Exclude VCS directories
        args.addAll(List.of("--glob", "!.git", "--glob", "!.svn", "--glob", "!.hg"));

        if (input.path() != null) args.add(input.path());

        return args;
    }
}

/**
 * ripgrep 进程封装。
 * 如果 rg 不可用，fallback 到 Java 内置实现。
 */
public class RipGrepRunner {
    private final Path workingDir;
    private final boolean rgAvailable;

    public RipGrepRunner(Path workingDir) {
        this.workingDir = workingDir;
        this.rgAvailable = isRgInstalled();
    }

    public RipGrepResult run(List<String> args) {
        if (rgAvailable) {
            return runRg(args);
        }
        return runJavaFallback(args);
    }

    private RipGrepResult runRg(List<String> args) {
        var cmd = new ArrayList<String>();
        cmd.add("rg");
        cmd.addAll(args);

        var pb = new ProcessBuilder(cmd)
            .directory(workingDir.toFile());

        // ... execute and parse output
    }

    /**
     * Java fallback: 使用 Files.walk + Pattern。
     */
    private RipGrepResult runJavaFallback(List<String> args) {
        // Parse args to extract pattern, path, glob filter, etc.
        // Walk file tree, apply regex, collect results
    }
}
```

### 3.7 AgentTool Implementation

```java
public class AgentTool extends AbstractTool<AgentToolInput, AgentToolOutput> {

    @Override
    public String name() { return "Agent"; }

    @Override
    public ToolResult<AgentToolOutput> execute(
            AgentToolInput input, ToolContext context,
            ToolCallProgress<AgentToolOutput> onProgress) {

        // 1. 加载代理定义
        var agentDef = resolveAgentDefinition(input.subagentType(), context);

        // 2. 构建代理上下文
        var agentContext = createAgentContext(input, context, agentDef);

        // 3. 执行代理
        if (input.runInBackground()) {
            return executeBackground(input, agentContext, onProgress);
        } else {
            return executeForeground(input, agentContext, onProgress);
        }
    }

    private ToolResult<AgentToolOutput> executeForeground(
            AgentToolInput input, AgentContext agentContext,
            ToolCallProgress<AgentToolOutput> onProgress) {

        var runner = new AgentRunner(agentContext);
        var result = runner.run(input.prompt());

        return ToolResult.success(new AgentToolOutput(result));
    }

    private ToolResult<AgentToolOutput> executeBackground(
            AgentToolInput input, AgentContext agentContext,
            ToolCallProgress<AgentToolOutput> onProgress) {

        // 使用 Virtual Thread 异步执行
        var future = Thread.ofVirtual().start(() -> {
            var runner = new AgentRunner(agentContext);
            return runner.run(input.prompt());
        });

        return ToolResult.success(new AgentToolOutput(
            "Agent started in background. Use SendMessage to check status."));
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests (per tool)

```
BashToolTest
├── testSimpleCommand ("echo hello")
├── testCommandWithTimeout
├── testBackgroundCommand
├── testCommandTimeout (超时终止)
├── testCommandWithStderr
├── testNonZeroExitCode
├── testParseInput
├── testPromptGeneration
└── testConcurrencySafe (background=true → true)

FileReadToolTest
├── testReadTextFile
├── testReadWithOffset
├── testReadWithLimit
├── testReadWithLineNumbers
├── testFileNotFound
├── testFileNotFoundSuggestion (similar file name)
├── testBlockedDevicePath (/dev/zero)
├── testNonAbsolutePath (validation error)
├── testReadBinaryFile
├── testReadImageFile
├── testReadPdfFile
├── testReadNotebook
├── testTruncatedResult
└── testPermissionCheck

FileWriteToolTest
├── testCreateNewFile
├── testOverwriteExistingFile
├── testWriteOutputIncludesDiff
├── testWriteOutputIncludesGitDiff
├── testParseInput
└── testPermissionCheck

FileEditToolTest
├── testSingleReplacement
├── testReplaceAll
├── testOldStringNotFound
├── testOldStringMultipleOccurrences (replaceAll=false → error)
├── testOldStringEqualsNewString (validation error)
├── testFileNotFound
├── testPreservesFileEncoding
├── testDiffGeneration
└── testPermissionCheck

GlobToolTest
├── testSimplePattern ("*.java")
├── testRecursivePattern ("**/*.java")
├── testWithPath
├── testMaxResults (100 truncation)
├── testNoMatches
├── testInvalidPath
├── testIsReadOnly
└── testIsConcurrencySafe

GrepToolTest
├── testSimplePattern
├── testRegexPattern
├── testCaseInsensitive
├── testFilesWithMatches (output mode)
├── testCount (output mode)
├── testWithContext (-C)
├── testWithGlob (file filter)
├── testWithType (file type filter)
├── testHeadLimit
├── testOffset
├── testMultiline
├── testNoMatches
├── testIsReadOnly
└── testIsConcurrencySafe

WebFetchToolTest
├── testFetchUrl
├── testHtmlToMarkdown
├── testMaxContentLength
├── testInvalidUrl
├── testHttpError
├── testTimeout
└── testIsReadOnly

WebSearchToolTest
├── testSearch
├── testSearchWithDomainFilter
├── testMinQueryLength
└── testIsReadOnly

AgentToolTest
├── testForegroundExecution
├── testBackgroundExecution
├── testAgentDefinitionLoading
├── testSubagentTypeResolution
├── testParseInput
└── testPermissionCheck

TaskCreateToolTest / TaskGetToolTest / TaskUpdateToolTest / TaskListToolTest
├── testCreate
├── testGet
├── testUpdate
├── testList
├── testDelete (status=deleted)
├── testBlockingDependencies
└── testHookExecution

NotebookEditToolTest
├── testReplaceCell
├── testInsertCell
├── testDeleteCell
├── testInvalidCellId
├── testInvalidNotebook
└── testPermissionCheck

EnterWorktreeToolTest / ExitWorktreeToolTest
├── testCreateWorktree
├── testExitWorktreeKeep
├── testExitWorktreeRemove
├── testExitWorktreeWithChanges
├── testNotInGitRepo
└── testAlreadyInWorktree
```

### 4.2 Tool Registrar Tests

```
ToolRegistrarTest
├── testAllToolsRegistered
├── testGetAvailableToolsFiltersDisabled
├── testGetAvailableToolsFiltersDenied
├── testAssembleToolPoolMergesMcp
├── testAssembleToolPoolBuiltinPriority (built-in 优先于 MCP)
├── testFindByName
├── testFindByAlias
└── testFindByNameNotFound
```

### 4.3 Integration Tests

```
BashToolIntegrationTest
├── testRealCommandExecution (echo, ls, etc.)
├── testCommandWithPipe ("echo hello | wc -w")
├── testWorkingDirectory
├── testEnvironmentVariables
├── testLargeOutput (output truncation)
└── testTimeoutEnforcement

FileToolIntegrationTest (@TempDir)
├── testReadWriteRoundTrip
├── testEditExistingFile
├── testCreateAndEditFile
├── testGlobFindsCreatedFiles
├── testGrepFindsContent
└── testFileDiffGeneration

GrepToolIntegrationTest
├── testGrepOnRealCodebase
├── testRipgrepAvailability
├── testJavaFallbackConsistency (rg vs Java 结果一致)
└── testLargeResultTruncation
```

### 4.4 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **工具输入解析** | 使用 TS 版 API 响应中的 tool_use JSON 作为输入 | JUnit fixtures |
| **工具输出格式** | 对比 Java 输出与 TS 版输出的 JSON 结构 | jsonassert |
| **Bash 执行** | 真实命令执行 + 输出对比 | JUnit @TempDir |
| **文件操作** | 临时目录中的完整 CRUD 测试 | @TempDir |
| **Glob/Grep** | 准备测试文件集，验证搜索结果 | @TempDir |
| **工具注册** | 反射检查所有 Tool 实现类都已注册 | Class scanning |
| **性能** | 文件操作和搜索的性能基准 | JMH (可选) |

### 4.5 Acceptance Criteria

- [ ] 所有 20+ 核心工具实现 Tool<I, O> 接口
- [ ] BashTool 可执行命令并正确返回 stdout/stderr/exitCode
- [ ] FileReadTool 支持文本文件、图片、PDF、Jupyter notebook
- [ ] FileEditTool 支持单次替换和全部替换
- [ ] GlobTool 支持 *, **, ? 通配符
- [ ] GrepTool 支持正则、文件类型过滤、上下文行
- [ ] 工具注册表正确合并 built-in 和 MCP 工具
- [ ] 工具输入 JSON 解析与 TS 版兼容
- [ ] 工具结果截断逻辑与 TS 版一致 (maxResultSizeChars)
