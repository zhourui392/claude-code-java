package com.claudecode.permissions.engine;

import com.claudecode.core.permission.PermissionRule;
import com.claudecode.core.permission.PermissionRuleSource;
import com.claudecode.permissions.rules.PermissionRuleStore;
import com.claudecode.permissions.rules.RuleBehavior;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class RuleResolverTest {

    private PermissionRuleStore store;
    private RuleResolver resolver;

    @BeforeEach
    void setUp() {
        store = new PermissionRuleStore();
        resolver = new RuleResolver(store);
    }

    @Test
    void policyOverridesUserSettings() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "BashTool", null));
        store.addRule(new PermissionRule(
                PermissionRuleSource.POLICY_SETTINGS, "deny", "BashTool", null));

        RuleMatch match = resolver.findMatchingRule("BashTool", null);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.DENY);
    }

    @Test
    void cliOverridesProjectSettings() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.PROJECT_SETTINGS, "deny", "ReadTool", null));
        store.addRule(new PermissionRule(
                PermissionRuleSource.CLI_ARG, "allow", "ReadTool", null));

        RuleMatch match = resolver.findMatchingRule("ReadTool", null);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.ALLOW);
    }

    @Test
    void denyRulesCheckedBeforeAllowWithinSameSource() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "BashTool", null));
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "deny", "BashTool", null));

        RuleMatch match = resolver.findMatchingRule("BashTool", null);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.DENY);
    }

    @Test
    void noMatchReturnsAsk() {
        RuleMatch match = resolver.findMatchingRule("UnknownTool", null);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.ASK);
        assertThat(match.message()).contains("UnknownTool");
    }

    @Test
    void wildcardToolNameMatchesAnyTool() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "*", null));

        RuleMatch match = resolver.findMatchingRule("AnyTool", null);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.ALLOW);
    }

    @Test
    void sessionOverridesLocalSettings() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.LOCAL_SETTINGS, "deny", "EditTool", null));
        store.addRule(new PermissionRule(
                PermissionRuleSource.SESSION, "allow", "EditTool", null));

        RuleMatch match = resolver.findMatchingRule("EditTool", null);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.ALLOW);
    }

    @Test
    void ruleWithContentPatternMatchesInput() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "BashTool", "ls*"));

        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var input = mapper.createObjectNode().textNode("ls -la");

        RuleMatch match = resolver.findMatchingRule("BashTool", input);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.ALLOW);
    }

    @Test
    void ruleWithContentPatternDoesNotMatchDifferentInput() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "BashTool", "ls*"));

        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var input = mapper.createObjectNode().textNode("rm -rf /");

        RuleMatch match = resolver.findMatchingRule("BashTool", input);

        assertThat(match.behavior()).isEqualTo(RuleBehavior.ASK);
    }
}
