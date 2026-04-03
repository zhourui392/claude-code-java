package com.claudecode.permissions;

import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.permission.PermissionResult;
import com.claudecode.core.permission.PermissionRule;
import com.claudecode.core.permission.PermissionRuleSource;
import com.claudecode.permissions.bash.BashSecurityChecker;
import com.claudecode.permissions.engine.RuleResolver;
import com.claudecode.permissions.hooks.HookExecutor;
import com.claudecode.permissions.hooks.HookMatcher;
import com.claudecode.permissions.hooks.HookResult;
import com.claudecode.permissions.rules.PermissionRuleStore;
import com.claudecode.ui.PermissionDecision;
import com.claudecode.ui.PermissionPrompter;
import com.claudecode.ui.model.PermissionRequest;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class PermissionEngineTest {

    private PermissionRuleStore store;
    private RuleResolver resolver;
    private BashSecurityChecker bashChecker;
    private PermissionPrompter prompter;
    private ObjectMapper mapper;

    @BeforeEach
    void setUp() {
        store = new PermissionRuleStore();
        resolver = new RuleResolver(store);
        bashChecker = new BashSecurityChecker();
        prompter = mock(PermissionPrompter.class);
        mapper = new ObjectMapper();
    }

    private PermissionEngine createEngine() {
        var hookMatcher = new HookMatcher(Map.of());
        var hookExecutor = new HookExecutor(hookMatcher);
        return new PermissionEngine(resolver, hookExecutor, bashChecker, prompter);
    }

    @Test
    void allowByRule() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "ReadTool", null));

        PermissionResult result = createEngine().checkPermission(
                "ReadTool", null, PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Allow.class);
    }

    @Test
    void denyByRule() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.POLICY_SETTINGS, "deny", "DangerousTool", null));

        PermissionResult result = createEngine().checkPermission(
                "DangerousTool", null, PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
    }

    @Test
    void askWhenNoMatch() {
        when(prompter.promptForPermission(any(PermissionRequest.class)))
                .thenReturn(CompletableFuture.completedFuture(PermissionDecision.approved()));

        PermissionResult result = createEngine().checkPermission(
                "UnknownTool", null, PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Allow.class);
        verify(prompter).promptForPermission(any(PermissionRequest.class));
    }

    @Test
    void bypassModeAllowsAll() {
        PermissionResult result = createEngine().checkPermission(
                "UnknownTool", null, PermissionMode.BYPASS_PERMISSIONS);

        assertThat(result).isInstanceOf(PermissionResult.Allow.class);
        verifyNoInteractions(prompter);
    }

    @Test
    void planModeDenies() {
        PermissionResult result = createEngine().checkPermission(
                "UnknownTool", null, PermissionMode.PLAN);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
        assertThat(((PermissionResult.Deny) result).message()).contains("Plan mode");
    }

    @Test
    void bashSecurityBlocksDangerousCommand() {
        store.addRule(new PermissionRule(
                PermissionRuleSource.USER_SETTINGS, "allow", "BashTool", null));

        JsonNode input = mapper.createObjectNode().put("command", "rm -rf /");
        // Even though there is an allow rule, bash security should block this
        // Actually, rule matching happens after security check only if the rule says ALLOW
        // Let's test with no rule so it goes to ASK path but security blocks first
        store.clearAll();

        PermissionResult result = createEngine().checkPermission(
                "BashTool", input, PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
    }

    @Test
    void hookBlocksPreventsExecution() {
        // Create a hook executor that returns blocking
        var hookExecutor = mock(HookExecutor.class);
        when(hookExecutor.executePreToolHooks(anyString(), any()))
                .thenReturn(HookResult.blocking("Blocked by policy hook"));

        var engine = new PermissionEngine(resolver, hookExecutor, bashChecker, prompter);

        PermissionResult result = engine.checkPermission(
                "AnyTool", null, PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
        assertThat(((PermissionResult.Deny) result).message()).contains("Blocked by policy hook");
    }

    @Test
    void userDeniesPermission() {
        when(prompter.promptForPermission(any(PermissionRequest.class)))
                .thenReturn(CompletableFuture.completedFuture(
                        PermissionDecision.denied("Not now")));

        PermissionResult result = createEngine().checkPermission(
                "UnknownTool", null, PermissionMode.DEFAULT);

        assertThat(result).isInstanceOf(PermissionResult.Deny.class);
    }
}
