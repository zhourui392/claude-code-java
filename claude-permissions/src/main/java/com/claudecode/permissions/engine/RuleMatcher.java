package com.claudecode.permissions.engine;

import com.claudecode.core.permission.PermissionRule;
import com.claudecode.permissions.wildcard.WildcardMatcher;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Matches a tool name and input against a single permission rule.
 */
public final class RuleMatcher {

    private RuleMatcher() {
    }

    /**
     * Tests whether the given tool name and input match the rule.
     *
     * @param toolName the name of the tool being invoked
     * @param input    the tool input (may be null)
     * @param rule     the permission rule to match against
     * @return true if the rule matches
     */
    public static boolean matches(String toolName, JsonNode input, PermissionRule rule) {
        // Tool name matching: exact or wildcard
        if (!matchesToolName(toolName, rule.toolName())) {
            return false;
        }

        // If rule has content pattern, match it against the input
        if (rule.ruleContent() != null && !rule.ruleContent().isEmpty()) {
            return matchesContent(rule.ruleContent(), input);
        }

        return true;
    }

    private static boolean matchesToolName(String toolName, String ruleToolName) {
        if ("*".equals(ruleToolName)) {
            return true;
        }
        if (ruleToolName.contains("*") || ruleToolName.contains("?")) {
            return WildcardMatcher.matches(ruleToolName, toolName);
        }
        return ruleToolName.equals(toolName);
    }

    private static boolean matchesContent(String ruleContent, JsonNode input) {
        if (input == null) {
            return false;
        }
        // Match rule content as a wildcard pattern against the input text representation
        String inputText = input.isTextual() ? input.asText() : input.toString();
        return WildcardMatcher.matches(ruleContent, inputText);
    }
}
