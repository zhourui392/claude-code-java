package com.claudecode.permissions.engine;

import com.claudecode.permissions.rules.RuleBehavior;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * Result of matching a tool/input against permission rules.
 *
 * @param behavior     the resolved behavior (ALLOW, DENY, ASK)
 * @param message      description of the match (e.g. deny reason or ask prompt)
 * @param updatedInput optional modified input from the rule
 */
public record RuleMatch(
        RuleBehavior behavior,
        String message,
        JsonNode updatedInput
) {
    public static RuleMatch allow() {
        return new RuleMatch(RuleBehavior.ALLOW, null, null);
    }

    public static RuleMatch allow(JsonNode updatedInput) {
        return new RuleMatch(RuleBehavior.ALLOW, null, updatedInput);
    }

    public static RuleMatch deny(String message) {
        return new RuleMatch(RuleBehavior.DENY, message, null);
    }

    public static RuleMatch ask(String message) {
        return new RuleMatch(RuleBehavior.ASK, message, null);
    }
}
