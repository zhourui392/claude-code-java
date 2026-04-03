package com.claudecode.permissions.hooks;

import com.claudecode.config.HookConditions;
import com.claudecode.config.HookRule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HookExecutorTest {

    @Test
    void allowExitCode0() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("exit 0", (HookConditions) null)));
        var matcher = new HookMatcher(hooks);
        var executor = new HookExecutor(matcher);

        HookResult result = executor.executePreToolHooks("AnyTool", null);

        assertThat(result.blocking()).isFalse();
        assertThat(result.error()).isNull();
    }

    @Test
    void blockExitCode2() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo 'Blocked by policy' && exit 2", (HookConditions) null)));
        var matcher = new HookMatcher(hooks);
        var executor = new HookExecutor(matcher);

        HookResult result = executor.executePreToolHooks("AnyTool", null);

        assertThat(result.blocking()).isTrue();
        assertThat(result.blockReason()).contains("Blocked by policy");
    }

    @Test
    void errorExitCode1() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo 'Hook error' && exit 1", (HookConditions) null)));
        var matcher = new HookMatcher(hooks);
        var executor = new HookExecutor(matcher);

        HookResult result = executor.executePreToolHooks("AnyTool", null);

        assertThat(result.blocking()).isFalse();
        assertThat(result.error()).contains("Hook error");
    }

    @Test
    void timeoutReturnsError() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("sleep 10", 500, null)));  // 500ms timeout, sleep 10s
        var matcher = new HookMatcher(hooks);
        var executor = new HookExecutor(matcher, 500);

        HookResult result = executor.executePreToolHooks("AnyTool", null);

        assertThat(result.blocking()).isFalse();
        assertThat(result.error()).contains("timed out");
    }

    @Test
    void noMatchingHooksReturnsPassthrough() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("exit 0", new HookConditions(List.of("SpecificTool"), null))));
        var matcher = new HookMatcher(hooks);
        var executor = new HookExecutor(matcher);

        HookResult result = executor.executePreToolHooks("OtherTool", null);

        assertThat(result.blocking()).isFalse();
        assertThat(result.error()).isNull();
    }

    @Test
    void emptyHooksReturnsPassthrough() {
        var matcher = new HookMatcher(Map.of());
        var executor = new HookExecutor(matcher);

        HookResult result = executor.executePreToolHooks("AnyTool", null);

        assertThat(result.blocking()).isFalse();
        assertThat(result.error()).isNull();
    }
}
