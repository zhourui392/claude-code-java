# Module 06: claude-context - Context Building

## 1. Overview

系统提示词构建、CLAUDE.md 发现、Git 上下文注入、记忆文件管理。

**对应原始文件：**
- `src/context.ts` (~2K lines) — 系统/用户上下文构建
- `src/utils/claudemd.ts` (~8K lines) — CLAUDE.md 发现
- `src/utils/api.ts` — 上下文辅助函数
- `src/utils/git.ts` (~800 lines) — Git 集成
- `src/utils/attachments.ts` (~1600 lines) — 附件生成

## 2. Package Structure

```
com.claudecode.context/
├── ContextBuilder.java            # 上下文构建主入口
├── SystemPromptAssembler.java     # 系统提示词组装
│
├── claudemd/
│   ├── ClaudeMdDiscovery.java     # CLAUDE.md 文件发现
│   ├── ClaudeMdProcessor.java     # CLAUDE.md 内容处理
│   ├── ConditionalRule.java       # 条件规则 (@if-file-exists 等)
│   ├── MemoryFileInfo.java        # Record: 记忆文件信息
│   └── MemoryType.java            # Enum: User/Project/Local/Managed
│
├── git/
│   ├── GitContext.java            # Git 上下文信息
│   ├── GitStatusProvider.java     # Git 状态获取
│   ├── GitRootFinder.java         # Git 仓库根目录查找
│   └── WorktreeDetector.java      # Worktree 检测
│
├── attachment/
│   ├── AttachmentGenerator.java   # 附件生成器
│   ├── MemoryAttachment.java      # 记忆文件附件
│   ├── FileAttachment.java        # 文件附件
│   └── GitStatusAttachment.java   # Git 状态附件
│
└── prompt/
    ├── ToolPromptBuilder.java     # 工具提示构建
    ├── EnvironmentPrompt.java     # 环境信息提示
    └── DateTimePrompt.java        # 日期时间提示
```

## 3. Key Designs

### 3.1 Context Builder

```java
/**
 * 上下文构建主入口。
 * 对应 TS 版 src/context.ts。
 */
public class ContextBuilder {
    private final ClaudeMdDiscovery claudeMdDiscovery;
    private final GitStatusProvider gitProvider;
    private final AttachmentGenerator attachmentGenerator;
    private final ToolPromptBuilder toolPromptBuilder;

    /**
     * 构建完整的系统提示。
     * 对应 TS 版 getSystemContext() + getUserContext()。
     */
    public SystemPrompt buildSystemPrompt(ToolContext toolContext) {
        var blocks = new ArrayList<SystemPromptBlock>();

        // 1. 核心系统提示 (角色定义、行为规则)
        blocks.add(new SystemPromptBlock("core", getCorePrompt(), 0));

        // 2. 环境信息
        blocks.add(new SystemPromptBlock("environment", buildEnvironmentPrompt(), 1));

        // 3. 工具描述
        blocks.add(new SystemPromptBlock("tools",
            toolPromptBuilder.buildToolPrompts(toolContext), 2));

        // 4. CLAUDE.md 内容
        var claudeMdContent = claudeMdDiscovery.discoverAndProcess();
        if (!claudeMdContent.isEmpty()) {
            blocks.add(new SystemPromptBlock("claude_md", claudeMdContent, 3));
        }

        // 5. Git 状态
        var gitContext = gitProvider.getContext();
        if (gitContext != null) {
            blocks.add(new SystemPromptBlock("git", gitContext.toPromptString(), 4));
        }

        // 6. 当前日期时间
        blocks.add(new SystemPromptBlock("datetime",
            "Today's date is " + LocalDate.now() + ".", 5));

        return new SystemPrompt(blocks);
    }

    /**
     * 构建附件消息（CLAUDE.md、记忆文件等）。
     */
    public List<AttachmentMessage> buildAttachments(ToolContext context) {
        return attachmentGenerator.generate(context);
    }

    private String buildEnvironmentPrompt() {
        return """
            - Platform: %s
            - Shell: %s
            - Working directory: %s
            - Is git repository: %s
            """.formatted(
                System.getProperty("os.name"),
                System.getenv("SHELL"),
                System.getProperty("user.dir"),
                gitProvider.isGitRepo()
            );
    }
}
```

### 3.2 CLAUDE.md Discovery

```java
/**
 * CLAUDE.md 文件发现和处理。
 * 对应 TS 版 src/utils/claudemd.ts。
 */
public class ClaudeMdDiscovery {
    private final ConfigPaths paths;
    private String cachedContent;

    /**
     * 发现所有 CLAUDE.md 文件并处理内容。
     *
     * 发现层次 (从高优先级到低):
     * 1. User: ~/.claude/CLAUDE.md
     * 2. Project: .claude/CLAUDE.md
     * 3. Local: .claude/.local.CLAUDE.md
     * 4. Managed: Enterprise-supplied
     * 5. CWD ancestors (如果 CWD != project root)
     */
    public String discoverAndProcess() {
        if (cachedContent != null) return cachedContent;

        var files = discoverFiles();
        var sb = new StringBuilder();

        for (var file : files) {
            var content = processFile(file);
            if (!content.isEmpty()) {
                sb.append("# ").append(file.type().label())
                  .append(" (").append(file.path()).append(")\n\n");
                sb.append(content).append("\n\n");
            }
        }

        cachedContent = sb.toString();
        return cachedContent;
    }

    /**
     * 发现所有 CLAUDE.md 文件。
     */
    public List<MemoryFileInfo> discoverFiles() {
        var files = new ArrayList<MemoryFileInfo>();

        // User-level
        addIfExists(files, MemoryType.USER, paths.userConfigDir().resolve("CLAUDE.md"));

        // Project-level
        addIfExists(files, MemoryType.PROJECT,
            paths.projectRoot().resolve("CLAUDE.md"));
        addIfExists(files, MemoryType.PROJECT,
            paths.projectRoot().resolve(".claude").resolve("CLAUDE.md"));

        // Local-level
        addIfExists(files, MemoryType.LOCAL,
            paths.projectRoot().resolve(".claude").resolve(".local.CLAUDE.md"));

        // CWD ancestors (walk up from CWD to project root)
        var cwd = Path.of(System.getProperty("user.dir"));
        var projectRoot = paths.projectRoot();
        var current = cwd;
        while (current != null && !current.equals(projectRoot)) {
            addIfExists(files, MemoryType.PROJECT, current.resolve("CLAUDE.md"));
            current = current.getParent();
        }

        return files;
    }

    /**
     * 处理 CLAUDE.md 文件，解析条件规则。
     */
    private String processFile(MemoryFileInfo file) {
        try {
            var content = Files.readString(file.path());
            return ClaudeMdProcessor.process(content, paths.projectRoot());
        } catch (IOException e) {
            return "";
        }
    }

    public void clearCache() {
        cachedContent = null;
    }
}

/**
 * CLAUDE.md 内容处理器。
 * 支持条件规则 (@if-file-exists, @if-env, @if-command-available)。
 */
public class ClaudeMdProcessor {

    private static final Pattern CONDITIONAL_PATTERN =
        Pattern.compile("@(if-file-exists|if-env|if-command-available)\\s+(.+?)\\n(.*?)(?=@if-|$)",
            Pattern.DOTALL);

    /**
     * 处理 CLAUDE.md 内容，展开条件规则。
     */
    public static String process(String content, Path projectRoot) {
        var matcher = CONDITIONAL_PATTERN.matcher(content);
        var result = new StringBuilder();
        int lastEnd = 0;

        while (matcher.find()) {
            // 添加条件之前的普通内容
            result.append(content, lastEnd, matcher.start());

            String directive = matcher.group(1);
            String argument = matcher.group(2).trim();
            String body = matcher.group(3);

            if (evaluateCondition(directive, argument, projectRoot)) {
                result.append(body);
            }
            lastEnd = matcher.end();
        }

        // 添加剩余内容
        result.append(content.substring(lastEnd));
        return result.toString().trim();
    }

    private static boolean evaluateCondition(
            String directive, String argument, Path projectRoot) {
        return switch (directive) {
            case "if-file-exists" -> {
                var path = projectRoot.resolve(argument);
                yield Files.exists(path) ||
                      !FileUtils.glob(projectRoot, argument).isEmpty();
            }
            case "if-env" -> System.getenv(argument) != null;
            case "if-command-available" -> isCommandAvailable(argument);
            default -> false;
        };
    }

    private static boolean isCommandAvailable(String command) {
        try {
            var process = new ProcessBuilder("which", command)
                .redirectErrorStream(true).start();
            return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
```

### 3.3 Git Context

```java
/**
 * Git 上下文提供者。
 * 对应 TS 版 src/utils/git.ts。
 */
public class GitStatusProvider {
    private final Path workingDir;

    /**
     * 获取 Git 上下文信息。
     */
    public GitContext getContext() {
        if (!isGitRepo()) return null;

        return new GitContext(
            getBranch(),
            getRecentCommits(5),
            getStatus()
        );
    }

    public boolean isGitRepo() {
        return findGitRoot(workingDir) != null;
    }

    /**
     * 查找 .git 根目录。
     * 支持普通仓库和 worktree。
     */
    public static Path findGitRoot(Path startPath) {
        var current = startPath.toAbsolutePath();
        while (current != null) {
            var gitDir = current.resolve(".git");
            if (Files.isDirectory(gitDir)) return current;
            if (Files.isRegularFile(gitDir)) {
                // Worktree: .git is a file pointing to the real git dir
                return current;
            }
            current = current.getParent();
        }
        return null;
    }

    /**
     * 查找 canonical git root (通过 worktree 追溯到主仓库)。
     */
    public static Path findCanonicalGitRoot(Path startPath) {
        var root = findGitRoot(startPath);
        if (root == null) return null;

        var gitPath = root.resolve(".git");
        if (Files.isRegularFile(gitPath)) {
            // Parse gitdir from .git file
            try {
                var content = Files.readString(gitPath).trim();
                if (content.startsWith("gitdir:")) {
                    var gitdir = Path.of(content.substring(7).trim());
                    // commondir → main repo
                    var commondir = gitdir.resolve("commondir");
                    if (Files.exists(commondir)) {
                        var target = Files.readString(commondir).trim();
                        return gitdir.resolve(target).normalize().getParent();
                    }
                }
            } catch (IOException e) {
                // fallback
            }
        }
        return root;
    }

    private String getBranch() {
        return execGit("rev-parse", "--abbrev-ref", "HEAD").trim();
    }

    private List<String> getRecentCommits(int count) {
        var output = execGit("log", "--oneline", "-" + count);
        return output.lines().toList();
    }

    private String getStatus() {
        return execGit("status", "--short");
    }

    private String execGit(String... args) {
        try {
            var cmd = new ArrayList<String>();
            cmd.add("git");
            cmd.addAll(List.of(args));
            var process = new ProcessBuilder(cmd)
                .directory(workingDir.toFile())
                .redirectErrorStream(true)
                .start();
            process.waitFor(10, TimeUnit.SECONDS);
            return new String(process.getInputStream().readAllBytes());
        } catch (Exception e) {
            return "";
        }
    }
}

public record GitContext(
    String branch,
    List<String> recentCommits,
    String status
) {
    public String toPromptString() {
        var sb = new StringBuilder();
        sb.append("Current branch: ").append(branch).append("\n");
        if (!recentCommits.isEmpty()) {
            sb.append("Recent commits:\n");
            recentCommits.forEach(c -> sb.append("  ").append(c).append("\n"));
        }
        if (!status.isEmpty()) {
            sb.append("Working tree status:\n").append(status);
        }
        return sb.toString();
    }
}
```

### 3.4 Attachment Generator

```java
/**
 * 附件生成器。
 * 对应 TS 版 src/utils/attachments.ts。
 */
public class AttachmentGenerator {
    private static final int MAX_MEMORY_BYTES = 4096;
    private static final int MAX_MEMORY_LINES = 200;

    private final ClaudeMdDiscovery claudeMdDiscovery;
    private final GitStatusProvider gitProvider;

    /**
     * 生成当前轮次的附件消息。
     */
    public List<AttachmentMessage> generate(ToolContext context) {
        var attachments = new ArrayList<AttachmentMessage>();

        // 1. Memory files (CLAUDE.md)
        var memoryFiles = claudeMdDiscovery.discoverFiles();
        for (var file : memoryFiles) {
            try {
                var content = Files.readString(file.path());
                if (content.length() > MAX_MEMORY_BYTES) {
                    content = content.substring(0, MAX_MEMORY_BYTES) + "\n... (truncated)";
                }
                attachments.add(new AttachmentMessage(
                    UUID.randomUUID(), Instant.now(),
                    new MemoryAttachment(file.type().label(), file.path().toString(), content)
                ));
            } catch (IOException e) {
                // skip
            }
        }

        return attachments;
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
ContextBuilderTest
├── testBuildSystemPrompt_allBlocks
├── testBuildSystemPrompt_noGit
├── testBuildSystemPrompt_noClaudeMd
├── testBuildSystemPrompt_blockOrder
├── testBuildAttachments
├── testEnvironmentPrompt
└── testCachedSystemPrompt

ClaudeMdDiscoveryTest
├── testDiscoverUserLevel
├── testDiscoverProjectLevel
├── testDiscoverLocalLevel
├── testDiscoverMultipleLevels
├── testDiscoverCwdAncestors
├── testDiscoverNoFiles
├── testDiscoverWithCache
├── testClearCache
└── testFileOrder

ClaudeMdProcessorTest
├── testPlainContent (no conditions)
├── testIfFileExists_true
├── testIfFileExists_false
├── testIfFileExists_glob
├── testIfEnv_true
├── testIfEnv_false
├── testIfCommandAvailable_true (echo)
├── testIfCommandAvailable_false (nonexistent)
├── testMultipleConditions
├── testNestedConditions
├── testMixedContentAndConditions
└── testEmptyContent

GitStatusProviderTest
├── testIsGitRepo_true
├── testIsGitRepo_false
├── testFindGitRoot
├── testFindGitRoot_worktree
├── testFindCanonicalGitRoot
├── testGetBranch
├── testGetRecentCommits
├── testGetStatus
├── testGetContext
└── testContextToPromptString

GitRootFinderTest
├── testFindInCurrentDir
├── testFindInParentDir
├── testFindInGrandparentDir
├── testNotFound
├── testWorktreeGitFile
└── testCanonicalRootFromWorktree

AttachmentGeneratorTest
├── testGenerateMemoryAttachments
├── testTruncateLargeFile
├── testNoFilesReturnsEmpty
├── testFileReadError
└── testMaxBytesEnforced

ToolPromptBuilderTest
├── testBuildAllToolPrompts
├── testDeferredToolsMinimal
├── testToolPromptOrdering
└── testEmptyToolList
```

### 4.2 Integration Tests

```
ContextIntegrationTest (@TempDir)
├── testFullContextBuild_gitRepo
│   (初始化 git repo → 创建文件 → 构建上下文 → 验证所有块)
├── testClaudeMdDiscovery_realFiles
│   (创建多层 CLAUDE.md → 验证发现和合并)
├── testConditionalRules_realFileSystem
│   (@if-file-exists 在真实文件系统上的行为)
└── testGitContext_realRepo
    (初始化 git repo → commit → 验证 branch/status/log)
```

### 4.3 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **CLAUDE.md 发现顺序** | 在 @TempDir 中创建多层文件 | JUnit |
| **条件规则解析** | 覆盖所有 @if 指令的正/反案例 | @ParameterizedTest |
| **Git 信息** | 在临时 git repo 中执行真实 git 操作 | JGit / ProcessBuilder |
| **系统提示格式** | 对比输出与 TS 版生成的提示 | String comparison |
| **缓存行为** | 验证 cache hit/miss/clear | JUnit |
| **附件截断** | 测试超长文件的截断行为 | JUnit |

### 4.4 Acceptance Criteria

- [ ] 系统提示包含：核心提示、环境信息、工具描述、CLAUDE.md、Git 上下文、日期
- [ ] CLAUDE.md 按 User → Project → Local → CWD ancestors 顺序发现
- [ ] 条件规则 (@if-file-exists, @if-env, @if-command-available) 正确求值
- [ ] Git 上下文包含分支名、最近提交、工作区状态
- [ ] 非 Git 仓库中优雅降级（跳过 Git 上下文）
- [ ] 附件大小限制 (4KB/文件, 200 行/文件)
- [ ] 上下文缓存正常工作，CWD 变更后清除
