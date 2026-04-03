package com.claudecode.permissions.rules;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.permission.PermissionResult;
import com.claudecode.core.permission.PermissionRule;
import com.claudecode.core.permission.PermissionRuleSource;
import com.claudecode.permissions.engine.RuleResolver;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FilePermissionCheckerTest {

    private PermissionRuleStore store;
    private RuleResolver resolver;
    private FilePermissionChecker checker;

    @BeforeEach
    void setUp() {
        store = new PermissionRuleStore();
        resolver = new RuleResolver(store);
        checker = new FilePermissionChecker(resolver);
    }

    @Test
    void readAllowedByRule() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "ReadTool", null));

        PermissionResult result = checker.checkReadPermission("/some/file.txt", "ReadTool");

        assertThat(result).isInstanceOf(PermissionResult.Allow.class);
    }

    @Test
    void readReturnsAskWhenNoRule() {
        PermissionResult result = checker.checkReadPermission("/some/file.txt", "ReadTool");

        assertThat(result).isInstanceOf(PermissionResult.Ask.class);
    }

    @Test
    void readDeniedByRule() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.POLICY_SETTINGS, "deny", "ReadTool", null));

        PermissionResult result = checker.checkReadPermission("/some/file.txt", "ReadTool");

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
    }

    @Test
    void writeDeniedInPlanMode() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "WriteTool", null));

        PermissionResult result = checker.checkWritePermission(
                "/some/file.txt", "WriteTool", PermissionMode.PLAN);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
        assertThat(((PermissionResult.Deny) result).message()).contains("plan mode");
    }

    @Test
    void writeAllowedByRule() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "WriteTool", null));

        PermissionResult result = checker.checkWritePermission(
                "/some/file.txt", "WriteTool", PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Allow.class);
    }

    @Test
    void writeDeniedByRule() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.POLICY_SETTINGS, "deny", "WriteTool", null));

        PermissionResult result = checker.checkWritePermission(
                "/some/file.txt", "WriteTool", PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
    }
}
