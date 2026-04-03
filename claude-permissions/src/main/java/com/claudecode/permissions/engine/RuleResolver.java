package com.claudecode.permissions.engine;

import com.claudecode.core.permission.PermissionRule;
import com.claudecode.core.permission.PermissionRuleSource;
import com.claudecode.permissions.rules.PermissionRuleStore;
import com.claudecode.permissions.rules.RuleBehavior;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * Resolves permission rules from multiple sources with priority ordering.
 * Priority (high to low): Policy > CLI > Session > Local > Project > User.
 */
public class RuleResolver {

    private static final List<PermissionRuleSource> PRIORITY_ORDER = List.of(
            PermissionRuleSource.POLICY_SETTINGS,
            PermissionRuleSource.CLI_ARG,
            PermissionRuleSource.SESSION,
            PermissionRuleSource.LOCAL_SETTINGS,
            PermissionRuleSource.PROJECT_SETTINGS,
            PermissionRuleSource.USER_SETTINGS
    );

    private final PermissionRuleStore ruleStore;

    public RuleResolver(PermissionRuleStore ruleStore) {
        this.ruleStore = ruleStore;
    }

    /**
     * Finds the first matching rule across all sources in priority order.
     * Within each source, deny rules are checked before allow rules.
     *
     * @param toolName the tool being invoked
     * @param input    the tool input
     * @return the match result; ASK if no rule matches
     */
    public RuleMatch findMatchingRule(String toolName, JsonNode input) {
        for (var source : PRIORITY_ORDER) {
            var sourceRules = ruleStore.getRulesForSource(source);

            // Deny rules checked first within each source
            for (var rule : sourceRules.denyRules()) {
                if (RuleMatcher.matches(toolName, input, rule)) {
                    String message = rule.ruleContent() != null
                            ? "Denied by rule: " + rule.ruleContent()
                            : "Denied by " + source.name() + " rule";
                    return RuleMatch.deny(message);
                }
            }

            // Then allow rules
            for (var rule : sourceRules.allowRules()) {
                if (RuleMatcher.matches(toolName, input, rule)) {
                    return RuleMatch.allow();
                }
            }
        }

        // No matching rule found
        return RuleMatch.ask("No matching permission rule for tool: " + toolName);
    }
}
