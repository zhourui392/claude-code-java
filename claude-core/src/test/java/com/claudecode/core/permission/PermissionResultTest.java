package com.claudecode.core.permission;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.*;

class PermissionResultTest {

    @Test
    void testAllowResult() {
        PermissionResult result = PermissionResult.allow();

        assertThat(result).isInstanceOf(PermissionResult.Allow.class);
        assertThat(((PermissionResult.Allow) result).updatedInput()).isNull();
    }

    @Test
    void testAllowResultOf() {
        PermissionResult.Allow allow = PermissionResult.Allow.of();

        assertThat(allow.updatedInput()).isNull();
    }

    @Test
    void testDenyResult() {
        PermissionResult result = PermissionResult.deny("Operation not permitted");

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
        PermissionResult.Deny deny = (PermissionResult.Deny) result;
        assertThat(deny.message()).isEqualTo("Operation not permitted");
        assertThat(deny.reason()).isNull();
    }

    @Test
    void testDenyResultWithReason() {
        PermissionResult.Deny deny = new PermissionResult.Deny("Not allowed", "policy_violation");

        assertThat(deny.message()).isEqualTo("Not allowed");
        assertThat(deny.reason()).isEqualTo("policy_violation");
    }

    @Test
    void testAskResult() {
        List<String> suggestions = List.of("Try with --force", "Use a different path");
        PermissionResult.Ask ask = new PermissionResult.Ask("Need confirmation", suggestions);

        assertThat(ask.message()).isEqualTo("Need confirmation");
        assertThat(ask.suggestions()).containsExactly("Try with --force", "Use a different path");
    }

    @Test
    void testAskResultEmptySuggestions() {
        PermissionResult.Ask ask = new PermissionResult.Ask("Confirm?", List.of());

        assertThat(ask.suggestions()).isEmpty();
    }

    @Test
    void testPatternMatching() {
        PermissionResult allow = PermissionResult.allow();
        PermissionResult deny = PermissionResult.deny("no");
        PermissionResult ask = new PermissionResult.Ask("confirm?", List.of());

        assertThat(matchResult(allow)).isEqualTo("allowed");
        assertThat(matchResult(deny)).isEqualTo("denied: no");
        assertThat(matchResult(ask)).isEqualTo("ask: confirm?");
    }

    private String matchResult(PermissionResult result) {
        return switch (result) {
            case PermissionResult.Allow a -> "allowed";
            case PermissionResult.Deny d -> "denied: " + d.message();
            case PermissionResult.Ask a -> "ask: " + a.message();
        };
    }

    @Test
    void testPermissionModeValues() {
        assertThat(PermissionMode.DEFAULT.value()).isEqualTo("default");
        assertThat(PermissionMode.PLAN.value()).isEqualTo("plan");
        assertThat(PermissionMode.BYPASS_PERMISSIONS.value()).isEqualTo("bypassPermissions");
        assertThat(PermissionMode.ACCEPT_EDITS.value()).isEqualTo("acceptEdits");
        assertThat(PermissionMode.DONT_ASK.value()).isEqualTo("dontAsk");
    }

    @Test
    void testPermissionRuleCreation() {
        PermissionRule rule = new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "bash", "*.sh");

        assertThat(rule.source()).isEqualTo(PermissionRuleSource.USER_SETTINGS);
        assertThat(rule.behavior()).isEqualTo("allow");
        assertThat(rule.toolName()).isEqualTo("bash");
        assertThat(rule.ruleContent()).isEqualTo("*.sh");
    }

    @Test
    void testPermissionRuleSourceValues() {
        assertThat(PermissionRuleSource.values()).containsExactly(
                PermissionRuleSource.USER_SETTINGS,
                PermissionRuleSource.PROJECT_SETTINGS,
                PermissionRuleSource.LOCAL_SETTINGS,
                PermissionRuleSource.FLAG_SETTINGS,
                PermissionRuleSource.POLICY_SETTINGS,
                PermissionRuleSource.CLI_ARG,
                PermissionRuleSource.COMMAND,
                PermissionRuleSource.SESSION
        );
    }

    @Test
    void testPermissionContextCreation() {
        PermissionContext ctx = new PermissionContext(
                PermissionMode.DEFAULT,
                "/home/user/project",
                List.of(new PermissionRule(PermissionRuleSource.USER_SETTINGS, "allow", "bash", null))
        );

        assertThat(ctx.mode()).isEqualTo(PermissionMode.DEFAULT);
        assertThat(ctx.projectRoot()).isEqualTo("/home/user/project");
        assertThat(ctx.rules()).hasSize(1);
    }

    @Test
    void testToolPermissionContextCreation() {
        ToolPermissionContext ctx = new ToolPermissionContext(
                "bash", "ls -la", "/home/user/project");

        assertThat(ctx.toolName()).isEqualTo("bash");
        assertThat(ctx.input()).isEqualTo("ls -la");
        assertThat(ctx.cwd()).isEqualTo("/home/user/project");
    }
}
