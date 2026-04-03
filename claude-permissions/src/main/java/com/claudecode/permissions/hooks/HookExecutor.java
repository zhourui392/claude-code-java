package com.claudecode.permissions.hooks;

import com.claudecode.config.HookRule;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Executes shell command hooks with timeout support.
 * <p>
 * Exit code conventions:
 * <ul>
 *   <li>0 = success (hook allows the operation)</li>
 *   <li>1 = error (non-blocking)</li>
 *   <li>2 = blocking (tool should not execute)</li>
 * </ul>
 */
public class HookExecutor {

    private static final int DEFAULT_TIMEOUT_MS = 60_000;
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final HookMatcher matcher;
    private final int defaultTimeoutMs;

    public HookExecutor(HookMatcher matcher) {
        this(matcher, DEFAULT_TIMEOUT_MS);
    }

    public HookExecutor(HookMatcher matcher, int defaultTimeoutMs) {
        this.matcher = matcher;
        this.defaultTimeoutMs = defaultTimeoutMs;
    }

    /**
     * Executes all matching PreToolUse hooks.
     * If any hook blocks, returns immediately with a blocking result.
     *
     * @param toolName the tool being invoked
     * @param input    the tool input
     * @return hook result (passthrough if no hooks block)
     */
    public HookResult executePreToolHooks(String toolName, JsonNode input) {
        List<HookRule> hooks = matcher.findMatchingHooks("PreToolUse", toolName);
        if (hooks.isEmpty()) {
            return HookResult.passthrough();
        }

        for (HookRule hook : hooks) {
            HookResult result = executeHook(hook, toolName, input);
            if (result.blocking()) {
                return result;
            }
            if (result.error() != null) {
                return result;
            }
            if (result.updatedInput() != null) {
                input = result.updatedInput();
            }
        }

        return HookResult.passthrough();
    }

    /**
     * Executes all matching PostToolUse hooks.
     *
     * @param toolName the tool being invoked
     * @param input    the tool input
     * @return hook result
     */
    public HookResult executePostToolHooks(String toolName, JsonNode input) {
        List<HookRule> hooks = matcher.findMatchingHooks("PostToolUse", toolName);
        for (HookRule hook : hooks) {
            executeHook(hook, toolName, input);
        }
        return HookResult.passthrough();
    }

    /**
     * Executes a single hook command.
     */
    HookResult executeHook(HookRule hook, String toolName, JsonNode input) {
        try {
            int timeout = hook.timeout() > 0 ? hook.timeout() : defaultTimeoutMs;

            ProcessBuilder pb = new ProcessBuilder("sh", "-c", hook.command());
            pb.redirectErrorStream(true);

            // Pass hook context via environment variables
            var env = pb.environment();
            env.put("CLAUDE_TOOL_NAME", toolName);
            if (input != null) {
                env.put("CLAUDE_HOOK_EVENT", input.toString());
            }

            Process process = pb.start();
            boolean finished = process.waitFor(timeout, TimeUnit.MILLISECONDS);

            if (!finished) {
                process.destroyForcibly();
                return HookResult.error("Hook timed out after " + timeout + "ms");
            }

            String output = new String(process.getInputStream().readAllBytes()).trim();
            int exitCode = process.exitValue();

            if (exitCode == 2) {
                String reason = output.isEmpty() ? "Blocked by hook" : output;
                return HookResult.blocking(reason);
            }
            if (exitCode != 0) {
                String error = output.isEmpty() ? "Hook exited with code " + exitCode : output;
                return HookResult.error(error);
            }

            // Try to parse updated input from stdout JSON
            if (!output.isEmpty()) {
                return parseHookOutput(output);
            }

            return HookResult.passthrough();

        } catch (IOException e) {
            return HookResult.error("Hook execution failed: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return HookResult.error("Hook execution interrupted");
        }
    }

    private HookResult parseHookOutput(String output) {
        try {
            JsonNode node = OBJECT_MAPPER.readTree(output);
            if (node.has("updatedInput")) {
                return HookResult.withUpdatedInput(node.get("updatedInput"));
            }
        } catch (Exception ignored) {
            // Not JSON or no updatedInput field - that's fine
        }
        return HookResult.passthrough();
    }
}
