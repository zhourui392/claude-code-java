package com.claudecode.permissions.rules;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.permission.PermissionResult;
import com.claudecode.permissions.engine.RuleMatch;
import com.claudecode.permissions.engine.RuleResolver;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.TextNode;

import java.nio.file.Path;

/**
 * Checks file read/write permissions with plan mode enforcement.
 */
public class FilePermissionChecker {

    private final RuleResolver ruleResolver;

    public FilePermissionChecker(RuleResolver ruleResolver) {
        this.ruleResolver = ruleResolver;
    }

    /**
     * Checks whether reading a file is permitted.
     *
     * @param filePath the path to the file
     * @param toolName the tool requesting access
     * @return permission result
     */
    public PermissionResult checkReadPermission(String filePath, String toolName) {
        Path normalizedPath = Path.of(filePath).toAbsolutePath().normalize();
        JsonNode pathInput = new TextNode(normalizedPath.toString());

        RuleMatch match = ruleResolver.findMatchingRule(toolName, pathInput);
        return toPermissionResult(match);
    }

    /**
     * Checks whether writing a file is permitted.
     * Always denied in plan mode.
     *
     * @param filePath the path to the file
     * @param toolName the tool requesting access
     * @param mode     the current permission mode
     * @return permission result
     */
    public PermissionResult checkWritePermission(String filePath, String toolName, PermissionMode mode) {
        if (mode == PermissionMode.PLAN) {
            return PermissionResult.deny("Write not allowed in plan mode");
        }

        Path normalizedPath = Path.of(filePath).toAbsolutePath().normalize();
        JsonNode pathInput = new TextNode(normalizedPath.toString());

        RuleMatch match = ruleResolver.findMatchingRule(toolName, pathInput);
        return toPermissionResult(match);
    }

    private PermissionResult toPermissionResult(RuleMatch match) {
        return switch (match.behavior()) {
            case ALLOW -> PermissionResult.allow();
            case DENY -> PermissionResult.deny(match.message());
            case ASK -> new PermissionResult.Ask(match.message(), null);
        };
    }
}
