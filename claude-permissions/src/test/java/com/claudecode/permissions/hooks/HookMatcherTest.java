package com.claudecode.permissions.hooks;

import com.claudecode.config.HookConditions;
import com.claudecode.config.HookRule;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HookMatcherTest {

    @Test
    void matchByToolName() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match", new HookConditions(List.of("BashTool"), null))));
        var matcher = new HookMatcher(hooks);

        List<HookRule> matched = matcher.findMatchingHooks("PreToolUse", "BashTool");

        assertThat(matched).hasSize(1);
    }

    @Test
    void noMatchByToolName() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match", new HookConditions(List.of("BashTool"), null))));
        var matcher = new HookMatcher(hooks);

        List<HookRule> matched = matcher.findMatchingHooks("PreToolUse", "ReadTool");

        assertThat(matched).isEmpty();
    }

    @Test
    void wildcardMatchesAll() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match", new HookConditions(List.of("*"), null))));
        var matcher = new HookMatcher(hooks);

        assertThat(matcher.findMatchingHooks("PreToolUse", "AnyTool")).hasSize(1);
        assertThat(matcher.findMatchingHooks("PreToolUse", "OtherTool")).hasSize(1);
    }

    @Test
    void wildcardPatternMatches() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match", new HookConditions(List.of("Bash*"), null))));
        var matcher = new HookMatcher(hooks);

        assertThat(matcher.findMatchingHooks("PreToolUse", "BashTool")).hasSize(1);
        assertThat(matcher.findMatchingHooks("PreToolUse", "ReadTool")).isEmpty();
    }

    @Test
    void noConditionMatchesAll() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match", (HookConditions) null)));
        var matcher = new HookMatcher(hooks);

        assertThat(matcher.findMatchingHooks("PreToolUse", "AnyTool")).hasSize(1);
    }

    @Test
    void emptyToolNamesMatchesAll() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match", new HookConditions(List.of(), null))));
        var matcher = new HookMatcher(hooks);

        assertThat(matcher.findMatchingHooks("PreToolUse", "AnyTool")).hasSize(1);
    }

    @Test
    void differentEventTypeDoesNotMatch() {
        var hooks = Map.of("PostToolUse", List.of(
                new HookRule("echo match", (HookConditions) null)));
        var matcher = new HookMatcher(hooks);

        assertThat(matcher.findMatchingHooks("PreToolUse", "AnyTool")).isEmpty();
    }

    @Test
    void multipleToolNamesMatchesAny() {
        var hooks = Map.of("PreToolUse", List.of(
                new HookRule("echo match",
                        new HookConditions(List.of("BashTool", "ReadTool"), null))));
        var matcher = new HookMatcher(hooks);

        assertThat(matcher.findMatchingHooks("PreToolUse", "BashTool")).hasSize(1);
        assertThat(matcher.findMatchingHooks("PreToolUse", "ReadTool")).hasSize(1);
        assertThat(matcher.findMatchingHooks("PreToolUse", "WriteTool")).isEmpty();
    }
}
