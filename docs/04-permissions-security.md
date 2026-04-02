# Module 04: claude-permissions - Permission & Security Engine

## 1. Overview

权限与安全引擎，负责工具执行前的权限检查、Bash 命令安全验证、规则匹配和 Hook 执行。

**对应原始文件：**
- `src/types/permissions.ts` — 权限类型定义
- `src/utils/permissions/` (~9.4K lines) — 权限验证逻辑
- `src/utils/bash/` — Bash 命令解析与安全校验
- `src/utils/hooks.ts` (~12K lines) — Hook 系统
- `src/hooks/useCanUseTool.ts` — 工具权限检查入口

## 2. Package Structure

```
com.claudecode.permissions/
├── PermissionEngine.java          # 权限引擎主入口
├── CanUseTool.java                # 工具权限检查（对应 useCanUseTool）
│
├── engine/
│   ├── RuleMatcher.java           # 规则匹配引擎
│   ├── WildcardMatcher.java       # 通配符路径匹配
│   ├── RuleResolver.java          # 多源规则解析（优先级排序）
│   └── PermissionDecisionMaker.java # 最终决策生成
│
├── bash/
│   ├── BashParser.java            # Bash 命令 AST 解析器
│   ├── BashTokenizer.java         # 词法分析器
│   ├── BashAst.java               # AST 节点类型
│   ├── BashSecurityChecker.java   # 安全检查器
│   ├── CommandSplitter.java       # 复合命令拆分 (&&, ||, |)
│   ├── DangerousPatterns.java     # 危险模式检测
│   └── RedirectionExtractor.java  # 输出重定向提取
│
├── rules/
│   ├── PermissionRuleLoader.java  # 从配置文件加载规则
│   ├── PermissionRuleStore.java   # 规则存储（内存）
│   ├── RuleBehavior.java          # Enum: ALLOW / DENY / ASK
│   └── FilePermissionChecker.java # 文件读写权限检查
│
├── hooks/
│   ├── HookExecutor.java          # Hook 执行引擎
│   ├── HookMatcher.java           # Hook 条件匹配
│   ├── HookResult.java            # Hook 执行结果
│   ├── PreToolUseHook.java        # PreToolUse hook
│   ├── PostToolUseHook.java       # PostToolUse hook
│   ├── SessionHook.java           # Session start/end hooks
│   └── HookTimeout.java          # Hook 超时管理
│
└── sandbox/
    ├── SandboxManager.java        # 沙箱管理
    └── SandboxConfig.java         # 沙箱配置
```

## 3. Key Designs

### 3.1 Permission Engine

```java
/**
 * 权限引擎主入口。
 * 协调规则匹配、Bash 安全检查和 Hook 执行。
 */
public class PermissionEngine {
    private final RuleResolver ruleResolver;
    private final HookExecutor hookExecutor;
    private final BashSecurityChecker bashSecurityChecker;
    private final PermissionPrompter prompter;  // UI SPI

    /**
     * 检查工具是否可以执行。
     * 对应 TS 版 useCanUseTool → canUseTool callback。
     *
     * 完整流程：
     * 1. Tool.validateInput()
     * 2. Pre-tool hooks (may block)
     * 3. Tool.checkPermission() (工具特定检查)
     * 4. Rule matching (配置规则匹配)
     * 5. Bash security check (仅 BashTool)
     * 6. If ASK → prompt user via UI
     */
    public PermissionDecision checkPermission(
            Tool<?, ?> tool,
            JsonNode input,
            ToolPermissionContext permContext) {

        // 1. Input validation
        var validationResult = tool.validateInput(tool.parseInput(input), null);
        if (!validationResult.isValid()) {
            return PermissionDecision.deny(validationResult.message());
        }

        // 2. Pre-tool hooks
        var hookResult = hookExecutor.executePreToolHooks(tool.name(), input, permContext);
        if (hookResult.isBlocking()) {
            return PermissionDecision.deny(hookResult.blockReason());
        }

        // 3. Tool-specific permission check
        var toolPermission = tool.checkPermission(tool.parseInput(input),
            permContext.toPermissionContext());
        if (toolPermission instanceof PermissionResult.Deny deny) {
            return PermissionDecision.deny(deny.message());
        }

        // 4. Rule matching
        var ruleMatch = ruleResolver.findMatchingRule(
            tool.name(), input, permContext);

        return switch (ruleMatch.behavior()) {
            case ALLOW -> PermissionDecision.allow(ruleMatch.updatedInput());
            case DENY -> PermissionDecision.deny(ruleMatch.message());
            case ASK -> {
                // 5. Permission mode shortcuts
                if (permContext.mode() == PermissionMode.BYPASS_PERMISSIONS) {
                    yield PermissionDecision.allow(null);
                }
                if (permContext.mode() == PermissionMode.PLAN) {
                    yield PermissionDecision.deny("Plan mode: only read operations allowed");
                }
                // 6. Prompt user
                yield prompter.promptForPermission(
                    tool.name(), ruleMatch.message(), permContext)
                    .join();  // blocking wait for UI response
            }
        };
    }
}
```

### 3.2 Rule Resolver

```java
/**
 * 多源规则解析器。
 * 按优先级从高到低匹配规则。
 */
public class RuleResolver {
    private final PermissionRuleStore ruleStore;

    /**
     * 查找匹配的权限规则。
     * 优先级：Policy > CLI > Session > Local > Project > User
     */
    public RuleMatch findMatchingRule(
            String toolName,
            JsonNode input,
            ToolPermissionContext context) {

        // 按优先级排序的规则源
        var orderedSources = List.of(
            PermissionRuleSource.POLICY_SETTINGS,
            PermissionRuleSource.CLI_ARG,
            PermissionRuleSource.SESSION,
            PermissionRuleSource.LOCAL_SETTINGS,
            PermissionRuleSource.PROJECT_SETTINGS,
            PermissionRuleSource.USER_SETTINGS
        );

        for (var source : orderedSources) {
            var rules = ruleStore.getRulesForSource(source);

            // alwaysDeny 最先检查
            for (var rule : rules.denyRules()) {
                if (matchesRule(toolName, input, rule, context)) {
                    return new RuleMatch(RuleBehavior.DENY, rule.message(), null);
                }
            }

            // alwaysAllow
            for (var rule : rules.allowRules()) {
                if (matchesRule(toolName, input, rule, context)) {
                    return new RuleMatch(RuleBehavior.ALLOW, null, rule.updatedInput());
                }
            }
        }

        // 没有匹配的规则 → ASK
        return new RuleMatch(RuleBehavior.ASK, buildAskMessage(toolName, input), null);
    }

    private boolean matchesRule(String toolName, JsonNode input,
            PermissionRule rule, ToolPermissionContext context) {
        // 工具名匹配
        if (!rule.toolName().equals(toolName) && !rule.toolName().equals("*")) {
            return false;
        }
        // 内容模式匹配 (可选)
        if (rule.ruleContent() != null) {
            return WildcardMatcher.matches(rule.ruleContent(), input, toolName);
        }
        return true;
    }
}
```

### 3.3 Bash Security Checker

```java
/**
 * Bash 命令安全检查。
 * 对应 TS 版 src/utils/bash/ 目录。
 */
public class BashSecurityChecker {
    private final DangerousPatterns dangerousPatterns;
    private final Set<Path> allowedWritePaths;

    /**
     * 检查 bash 命令是否安全。
     * 对应 TS 版 parseForSecurity() + bashToolHasPermission()。
     */
    public BashSecurityResult check(String command, PermissionContext context) {
        // 1. Parse command into AST
        var ast = BashParser.parse(command);

        // 2. Split compound commands
        var subCommands = CommandSplitter.split(ast);

        // 3. Check each sub-command
        for (var subCmd : subCommands) {
            // 3a. Check dangerous patterns
            var dangerCheck = dangerousPatterns.check(subCmd);
            if (dangerCheck.isDangerous()) {
                return BashSecurityResult.blocked(dangerCheck.reason());
            }

            // 3b. Check output redirections → file write permissions
            var redirections = RedirectionExtractor.extract(subCmd);
            for (var redir : redirections) {
                if (!isPathAllowed(redir.targetPath(), context)) {
                    return BashSecurityResult.blocked(
                        "Write to " + redir.targetPath() + " not allowed");
                }
            }

            // 3c. Check for read-only mode violations
            if (context.isReadOnly() && subCmd.hasWriteEffects()) {
                return BashSecurityResult.blocked("Read-only mode");
            }
        }

        return BashSecurityResult.allowed();
    }
}

/**
 * Bash 命令 AST 解析器。
 * 对应 TS 版 src/utils/bash/bashParser.ts。
 * 纯 Java 实现的简化 bash parser。
 */
public class BashParser {
    private static final int MAX_NODES = 50_000;
    private static final long PARSE_TIMEOUT_MS = 50;

    /**
     * 解析 bash 命令为 AST。
     */
    public static BashAst parse(String command) {
        var tokenizer = new BashTokenizer(command);
        var tokens = tokenizer.tokenize();

        // 超时保护（防御恶意输入）
        var deadline = System.currentTimeMillis() + PARSE_TIMEOUT_MS;
        return buildAst(tokens, deadline, new int[]{0});
    }
}

/**
 * AST 节点。
 */
public sealed interface BashAst permits
    BashAst.Command,
    BashAst.Pipeline,
    BashAst.CompoundCommand,
    BashAst.Redirect,
    BashAst.Word {

    String text();
    int startIndex();
    int endIndex();
    List<BashAst> children();

    record Command(String text, int startIndex, int endIndex,
                   List<BashAst> children) implements BashAst {}
    record Pipeline(String text, int startIndex, int endIndex,
                    List<BashAst> children) implements BashAst {}
    record CompoundCommand(String text, int startIndex, int endIndex,
                           String operator, List<BashAst> children) implements BashAst {}
    record Redirect(String text, int startIndex, int endIndex,
                    String targetPath, List<BashAst> children) implements BashAst {}
    record Word(String text, int startIndex, int endIndex,
                List<BashAst> children) implements BashAst {}
}

/**
 * 危险模式检测。
 * 对应 TS 版 src/utils/permissions/dangerousPatterns.ts。
 */
public class DangerousPatterns {
    private static final List<Pattern> DANGEROUS = List.of(
        // rm -rf /
        Pattern.compile("rm\\s+(-[a-zA-Z]*r[a-zA-Z]*f|" +
                        "-[a-zA-Z]*f[a-zA-Z]*r)\\s+/(?!tmp)"),
        // chmod 777
        Pattern.compile("chmod\\s+777"),
        // dd if=/dev
        Pattern.compile("dd\\s+.*if=/dev"),
        // mkfs
        Pattern.compile("mkfs\\."),
        // Fork bomb
        Pattern.compile(":\\(\\)\\{\\s*:\\|:\\s*&\\s*\\}\\s*;\\s*:")
    );

    public DangerCheckResult check(BashAst.Command command) {
        for (var pattern : DANGEROUS) {
            if (pattern.matcher(command.text()).find()) {
                return DangerCheckResult.dangerous(
                    "Potentially dangerous command: " + pattern.pattern());
            }
        }
        return DangerCheckResult.safe();
    }
}
```

### 3.4 Hook Executor

```java
/**
 * Hook 执行引擎。
 * 对应 TS 版 src/utils/hooks.ts。
 */
public class HookExecutor {
    private final HookMatcher matcher;
    private final int defaultTimeoutMs;

    /**
     * 执行 PreToolUse hooks。
     * 对应 TS 版 executePreToolHooks()。
     *
     * @return 如果任何 hook 返回 blocking，则整体 blocking
     */
    public HookResult executePreToolHooks(
            String toolName, JsonNode input, ToolPermissionContext context) {

        var hooks = matcher.findMatchingHooks("PreToolUse", toolName, input);
        if (hooks.isEmpty()) return HookResult.passthrough();

        for (var hook : hooks) {
            var result = executeHook(hook, buildHookInput(toolName, input));

            if (result.isBlocking()) {
                return result;
            }
            // Hook 可以修改 input
            if (result.updatedInput() != null) {
                input = result.updatedInput();
            }
        }
        return HookResult.passthrough();
    }

    /**
     * 执行 PostToolUse hooks。
     */
    public HookResult executePostToolHooks(
            String toolName, JsonNode input, Object response) {

        var hooks = matcher.findMatchingHooks("PostToolUse", toolName, input);
        for (var hook : hooks) {
            executeHook(hook, buildPostHookInput(toolName, input, response));
        }
        return HookResult.passthrough();
    }

    /**
     * 执行单个 hook（shell 命令）。
     */
    private HookResult executeHook(HookRule hook, JsonNode hookInput) {
        try {
            int timeout = hook.timeoutMs() > 0 ? hook.timeoutMs() : defaultTimeoutMs;

            // 通过环境变量传递 hook input
            var env = new HashMap<String, String>();
            env.put("CLAUDE_HOOK_EVENT", hookInput.toString());

            var process = new ProcessBuilder("sh", "-c", hook.command())
                .environment(env)
                .redirectErrorStream(true)
                .start();

            boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);
            if (!finished) {
                process.destroyForcibly();
                return HookResult.error("Hook timed out after " + timeout + "ms");
            }

            String output = new String(process.getInputStream().readAllBytes());
            int exitCode = process.exitValue();

            // exitCode 2 = blocking (tool should not execute)
            if (exitCode == 2) {
                return HookResult.blocking(output);
            }
            // exitCode != 0 = error but non-blocking
            if (exitCode != 0) {
                return HookResult.error(output);
            }

            // 检查 stdout 中的 JSON 指令
            return parseHookOutput(output);

        } catch (Exception e) {
            return HookResult.error("Hook execution failed: " + e.getMessage());
        }
    }
}

/**
 * Hook 条件匹配。
 * 对应 TS 版 hook matchers (ifCondition, ifEventCondition)。
 */
public class HookMatcher {
    private final HooksSettings settings;

    public List<HookRule> findMatchingHooks(
            String eventType, String toolName, JsonNode input) {

        var hooks = getHooksForEvent(eventType);
        return hooks.stream()
            .filter(hook -> matchesCondition(hook, toolName, input))
            .toList();
    }

    private boolean matchesCondition(HookRule hook, String toolName, JsonNode input) {
        // ifCondition: 简单的工具名匹配
        if (hook.ifCondition() != null) {
            // 解析 "command.name == 'BashTool'" 等简单表达式
            return evaluateCondition(hook.ifCondition(), toolName, input);
        }
        return true;  // 无条件 → 始终匹配
    }

    /**
     * 简化的条件求值器（不使用 JS 引擎）。
     * 支持: command.name == 'X', event.command.includes('X')
     */
    private boolean evaluateCondition(String condition, String toolName, JsonNode input) {
        // Simple pattern matching for common conditions
        var nameMatch = Pattern.compile("command\\.name\\s*==\\s*['\"](.+?)['\"]");
        var m = nameMatch.matcher(condition);
        if (m.find()) {
            return toolName.equals(m.group(1));
        }

        var includesMatch = Pattern.compile(
            "event\\.(?:command|input)\\.includes\\(['\"](.+?)['\"]\\)");
        m = includesMatch.matcher(condition);
        if (m.find()) {
            return input.toString().contains(m.group(1));
        }

        return true; // 不识别的条件默认匹配
    }
}
```

### 3.5 File Permission Checker

```java
/**
 * 文件读写权限检查。
 * 对应 TS 版 checkReadPermissionForTool() / checkWritePermissionForTool()。
 */
public class FilePermissionChecker {
    private final RuleResolver ruleResolver;

    /**
     * 检查文件读取权限。
     */
    public PermissionResult checkReadPermission(
            String filePath, String toolName, ToolPermissionContext context) {

        // 1. Normalize path
        var normalizedPath = Path.of(filePath).toAbsolutePath().normalize();

        // 2. Check ignore patterns (gitignore-style)
        if (isIgnored(normalizedPath, context)) {
            return PermissionResult.deny("File is in ignore list");
        }

        // 3. Match against permission rules
        return ruleResolver.findMatchingRule(
            toolName, createPathInput(normalizedPath), context)
            .toPermissionResult();
    }

    /**
     * 检查文件写入权限。
     */
    public PermissionResult checkWritePermission(
            String filePath, String toolName, ToolPermissionContext context) {

        var normalizedPath = Path.of(filePath).toAbsolutePath().normalize();

        // Plan mode → deny all writes
        if (context.mode() == PermissionMode.PLAN) {
            return PermissionResult.deny("Write not allowed in plan mode");
        }

        return ruleResolver.findMatchingRule(
            toolName, createPathInput(normalizedPath), context)
            .toPermissionResult();
    }
}

/**
 * 通配符路径匹配。
 * 对应 TS 版 matchWildcardPattern()。
 */
public class WildcardMatcher {
    /**
     * 匹配通配符模式（支持 *, **, ?）。
     * 例如: "src/**\/*.java" 匹配 "src/main/Foo.java"
     */
    public static boolean matches(String pattern, String path) {
        // Convert glob to regex
        String regex = globToRegex(pattern);
        return Pattern.compile(regex).matcher(path).matches();
    }

    private static String globToRegex(String glob) {
        var sb = new StringBuilder("^");
        for (int i = 0; i < glob.length(); i++) {
            char c = glob.charAt(i);
            switch (c) {
                case '*' -> {
                    if (i + 1 < glob.length() && glob.charAt(i + 1) == '*') {
                        sb.append(".*");
                        i++; // skip next *
                        if (i + 1 < glob.length() && glob.charAt(i + 1) == '/') {
                            i++; // skip /
                        }
                    } else {
                        sb.append("[^/]*");
                    }
                }
                case '?' -> sb.append("[^/]");
                case '.' -> sb.append("\\.");
                default -> sb.append(c);
            }
        }
        sb.append("$");
        return sb.toString();
    }
}
```

## 4. TDD Test Plan

### 4.1 Unit Tests

```
PermissionEngineTest
├── testAllowByRule
├── testDenyByRule
├── testAskWhenNoRuleMatches
├── testBypassModeAllowsAll
├── testPlanModeDeniesWrites
├── testPreToolHookBlocks
├── testPreToolHookAllows
├── testToolSpecificPermissionDeny
├── testInputValidationFailure
└── testRulePriorityOrder

RuleResolverTest
├── testPolicyOverridesUserSettings
├── testCliOverridesProjectSettings
├── testDenyRulesCheckedFirst
├── testAllowRulesAfterDeny
├── testNoMatchReturnsAsk
├── testWildcardToolNameMatch
├── testRuleContentPatternMatch
└── testMultipleSourcesWithConflicts

WildcardMatcherTest
├── testExactMatch
├── testSingleStar ("*.java")
├── testDoubleStar ("src/**/*.java")
├── testQuestionMark ("file?.txt")
├── testNoMatch
├── testRootPath
├── testNestedPath
├── testEdgeCases (empty, special chars)
└── testGlobToRegexConversion

BashParserTest
├── testSimpleCommand ("ls -la")
├── testPipeline ("grep foo | wc -l")
├── testAndOperator ("cmd1 && cmd2")
├── testOrOperator ("cmd1 || cmd2")
├── testRedirection ("echo foo > file.txt")
├── testSubshell ("(cd dir && make)")
├── testQuotedStrings ("echo 'hello world'")
├── testBackticks ("echo `date`")
├── testVariableExpansion ("echo $HOME")
├── testHereDoc ("cat << EOF")
├── testTimeout (超大输入 50ms 超时)
├── testMaxNodes (超过 50K 节点限制)
└── testMalformedCommand

BashSecurityCheckerTest
├── testSafeCommand ("ls -la")
├── testDangerousRmRf ("rm -rf /")
├── testDangerousChmod777
├── testDangerousForkBomb
├── testDangerousDd
├── testDangerousMkfs
├── testRedirectionToProtectedPath
├── testReadOnlyModeBlocksWrites
├── testCompoundCommandEachChecked
├── testPipelineEachChecked
└── testAllowedWritePath

CommandSplitterTest
├── testSingleCommand
├── testAndSplit ("a && b" → [a, b])
├── testOrSplit ("a || b" → [a, b])
├── testPipeSplit ("a | b" → [a, b])
├── testSemicolonSplit ("a ; b" → [a, b])
├── testNested ("(a && b) | c" → [a, b, c])
└── testQuotedOperators (引号内的 && 不拆分)

DangerousPatternsTest
├── testAllPatterns (每个模式都有正/反测试)
├── testRmWithFlags
├── testRmSafePath ("rm /tmp/foo" → safe)
├── testChmodSafeValue ("chmod 644" → safe)
└── testForkBombVariants

HookExecutorTest
├── testPreToolHookAllows
├── testPreToolHookBlocks (exitCode=2)
├── testPreToolHookError (exitCode=1)
├── testPreToolHookTimeout
├── testPostToolHookExecutes
├── testHookReceivesInput (env var CLAUDE_HOOK_EVENT)
├── testMultipleHooksAllExecute
├── testHookModifiesInput
└── testHookCommandNotFound

HookMatcherTest
├── testMatchByToolName
├── testMatchByToolNameWildcard
├── testMatchByEventCondition
├── testNoConditionMatchesAll
├── testUnrecognizedConditionMatchesAll
├── testMultipleConditionsCombined
└── testCaseSensitiveMatching

FilePermissionCheckerTest
├── testReadAllowed
├── testReadDeniedByIgnorePattern
├── testReadDeniedByRule
├── testWriteAllowed
├── testWriteDeniedInPlanMode
├── testWriteDeniedByRule
├── testPathNormalization
└── testSymlinkResolution
```

### 4.2 Integration Tests

```
PermissionIntegrationTest
├── testFullPermissionFlow_BashTool
│   (Bash 命令 → AST 解析 → 安全检查 → 规则匹配 → 决策)
├── testFullPermissionFlow_FileWriteTool
│   (文件写入 → 路径检查 → 规则匹配 → 决策)
├── testHookIntegration
│   (配置 hook → 执行工具 → hook 被调用)
├── testMultiSourceRuleResolution
│   (多层配置 → 正确的优先级合并)
└── testBashParserWithRealCommands
    (100+ 真实 bash 命令的解析正确性)
```

### 4.3 Compatibility Tests

```
BashParserCompatibilityTest
├── testParseResultMatchesTypeScript
│   (同一命令在 Java 和 TS 版本中产生相同 AST)
├── testSecurityCheckConsistency
│   (同一命令在两个版本中产生相同的安全决策)
└── testDangerousPatternConsistency
    (所有危险模式的检测结果一致)
```

### 4.4 Verification Methods

| Verification | Method | Tool |
|-------------|--------|------|
| **规则优先级** | 参数化测试覆盖所有 source 组合 | @ParameterizedTest |
| **Bash 解析正确性** | 100+ 真实命令的解析结果快照 | Approval tests |
| **安全检查一致性** | 与 TS 版对比相同命令的检测结果 | 自定义 compat test |
| **Hook 执行** | 使用临时脚本模拟 hook | @TempDir + ProcessBuilder |
| **通配符匹配** | 大量路径模式的参数化测试 | @ParameterizedTest |
| **超时保护** | 注入恶意输入验证 parser 超时 | JUnit timeout |
| **并发安全** | 多线程同时检查权限 | CountDownLatch |

### 4.5 Acceptance Criteria

- [ ] 6 层权限规则按正确优先级解析
- [ ] Bash 命令 AST 解析器可处理常见 bash 语法
- [ ] 危险命令（rm -rf /, fork bomb 等）被正确拦截
- [ ] Hook 系统支持 PreToolUse / PostToolUse
- [ ] Hook 超时保护正常工作（默认 60s）
- [ ] 文件读写权限检查支持通配符模式
- [ ] Plan mode 正确拒绝所有写操作
- [ ] Bypass mode 正确允许所有操作
- [ ] Bash parser 50ms 超时和 50K 节点限制生效
