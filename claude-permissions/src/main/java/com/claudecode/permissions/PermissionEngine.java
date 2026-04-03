package com.claudecode.permissions;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.permission.PermissionResult;
import com.claudecode.permissions.bash.BashSecurityChecker;
import com.claudecode.permissions.bash.BashSecurityResult;
import com.claudecode.permissions.engine.RuleMatch;
import com.claudecode.permissions.engine.RuleResolver;
import com.claudecode.permissions.hooks.HookExecutor;
import com.claudecode.permissions.hooks.HookResult;
import com.claudecode.permissions.rules.RuleBehavior;
import com.claudecode.ui.PermissionDecision;
import com.claudecode.ui.PermissionPrompter;
import com.claudecode.ui.model.PermissionRequest;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Main permission orchestrator.
 * <p>
 * Flow:
 * <ol>
 *   <li>Run pre-hooks (may block)</li>
 *   <li>Match against permission rules</li>
 *   <li>For bash tools, run security check</li>
 *   <li>If ASK and bypass mode, allow</li>
 *   <li>If ASK and plan mode, deny</li>
 *   <li>If ASK, prompt user via UI</li>
 * </ol>
 */
public class PermissionEngine {

    private final RuleResolver ruleResolver;
    private final HookExecutor hookExecutor;
    private final BashSecurityChecker bashSecurityChecker;
    private final PermissionPrompter prompter;

    public PermissionEngine(
            RuleResolver ruleResolver,
            HookExecutor hookExecutor,
            BashSecurityChecker bashSecurityChecker,
            PermissionPrompter prompter) {
        this.ruleResolver = ruleResolver;
        this.hookExecutor = hookExecutor;
        this.bashSecurityChecker = bashSecurityChecker;
        this.prompter = prompter;
    }

    /**
     * Checks whether a tool is allowed to execute.
     *
     * @param toolName the tool name
     * @param input    the tool input
     * @param mode     the current permission mode
     * @return permission result
     */
    public PermissionResult checkPermission(String toolName, JsonNode input, PermissionMode mode) {

        // 1. Pre-tool hooks
        if (hookExecutor != null) {
            HookResult hookResult = hookExecutor.executePreToolHooks(toolName, input);
            if (hookResult.blocking()) {
                return PermissionResult.deny(hookResult.blockReason());
            }
        }

        // 2. Bash security check (for BashTool)
        if ("BashTool".equals(toolName) && bashSecurityChecker != null && input != null) {
            String command = input.isTextual() ? input.asText() : input.has("command") ? input.get("command").asText() : null;
            if (command != null) {
                BashSecurityResult secResult = bashSecurityChecker.check(command);
                if (secResult instanceof BashSecurityResult.Blocked blocked) {
                    return PermissionResult.deny(blocked.reason());
                }
            }
        }

        // 3. Rule matching
        RuleMatch ruleMatch = ruleResolver.findMatchingRule(toolName, input);

        return switch (ruleMatch.behavior()) {
            case ALLOW -> {
                if (ruleMatch.updatedInput() != null) {
                    yield new PermissionResult.Allow(ruleMatch.updatedInput());
                }
                yield PermissionResult.allow();
            }
            case DENY -> PermissionResult.deny(ruleMatch.message());
            case ASK -> {
                // Bypass mode allows everything
                if (mode == PermissionMode.BYPASS_PERMISSIONS) {
                    yield PermissionResult.allow();
                }
                // Plan mode denies writes
                if (mode == PermissionMode.PLAN) {
                    yield PermissionResult.deny("Plan mode: only read operations allowed");
                }
                // Prompt user
                if (prompter != null) {
                    PermissionDecision decision = prompter.promptForPermission(
                            new PermissionRequest(toolName, ruleMatch.message(), null, List.of())
                    ).join();

                    yield switch (decision) {
                        case PermissionDecision.Approved a -> PermissionResult.allow();
                        case PermissionDecision.AlwaysAllow a -> PermissionResult.allow();
                        case PermissionDecision.Denied d -> PermissionResult.deny(
                                d.reason() != null ? d.reason() : "User denied");
                    };
                }
                yield new PermissionResult.Ask(ruleMatch.message(), List.of());
            }
        };
    }
}
