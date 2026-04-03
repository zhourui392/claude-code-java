package com.claudecode.permissions.rules;

import com.claudecode.core.permission.PermissionRule;
import com.claudecode.core.permission.PermissionRuleSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory storage for permission rules organized by source.
 */
public class PermissionRuleStore {

    private final Map<PermissionRuleSource, SourceRules> rulesBySource = new ConcurrentHashMap<>();

    /**
     * Rules organized into allow and deny lists for a given source.
     */
    public record SourceRules(List<PermissionRule> allowRules, List<PermissionRule> denyRules) {
        public static SourceRules empty() {
            return new SourceRules(List.of(), List.of());
        }
    }

    /**
     * Gets the rules for a specific source.
     */
    public SourceRules getRulesForSource(PermissionRuleSource source) {
        return rulesBySource.getOrDefault(source, SourceRules.empty());
    }

    /**
     * Adds a rule to the store. The rule is classified as allow or deny
     * based on its behavior field.
     */
    public void addRule(PermissionRule rule) {
        rulesBySource.compute(rule.source(), (source, existing) -> {
            List<PermissionRule> allows = existing != null
                    ? new ArrayList<>(existing.allowRules()) : new ArrayList<>();
            List<PermissionRule> denies = existing != null
                    ? new ArrayList<>(existing.denyRules()) : new ArrayList<>();

            if ("deny".equalsIgnoreCase(rule.behavior())) {
                denies.add(rule);
            } else {
                allows.add(rule);
            }
            return new SourceRules(
                    Collections.unmodifiableList(allows),
                    Collections.unmodifiableList(denies));
        });
    }

    /**
     * Clears all rules for a specific source.
     */
    public void clearSource(PermissionRuleSource source) {
        rulesBySource.remove(source);
    }

    /**
     * Clears all rules.
     */
    public void clearAll() {
        rulesBySource.clear();
    }
}
