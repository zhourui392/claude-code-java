package com.claudecode.permissions.hooks;

import com.claudecode.config.HookConditions;
import com.claudecode.config.HookRule;
import com.claudecode.permissions.wildcard.WildcardMatcher;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Matches hooks by event type and tool name conditions.
 */
public class HookMatcher {

    private final Map<String, List<HookRule>> hooksByEvent;

    /**
     * @param hooksByEvent map from event type (e.g. "PreToolUse") to list of hook rules
     */
    public HookMatcher(Map<String, List<HookRule>> hooksByEvent) {
        this.hooksByEvent = hooksByEvent != null ? hooksByEvent : Map.of();
    }

    /**
     * Finds all hooks that match the given event type and tool name.
     *
     * @param eventType the event type (e.g. "PreToolUse", "PostToolUse")
     * @param toolName  the name of the tool being invoked
     * @return list of matching hook rules
     */
    public List<HookRule> findMatchingHooks(String eventType, String toolName) {
        List<HookRule> hooks = hooksByEvent.getOrDefault(eventType, List.of());
        List<HookRule> matched = new ArrayList<>();

        for (HookRule hook : hooks) {
            if (matchesConditions(hook.conditions(), toolName)) {
                matched.add(hook);
            }
        }

        return List.copyOf(matched);
    }

    private boolean matchesConditions(HookConditions conditions, String toolName) {
        if (conditions == null) {
            return true; // no conditions = matches everything
        }

        List<String> toolNames = conditions.toolNames();
        if (toolNames == null || toolNames.isEmpty()) {
            return true; // no tool name filter = matches everything
        }

        for (String pattern : toolNames) {
            if ("*".equals(pattern)) {
                return true;
            }
            if (pattern.contains("*") || pattern.contains("?")) {
                if (WildcardMatcher.matches(pattern, toolName)) {
                    return true;
                }
            } else if (pattern.equals(toolName)) {
                return true;
            }
        }

        return false;
    }
}
