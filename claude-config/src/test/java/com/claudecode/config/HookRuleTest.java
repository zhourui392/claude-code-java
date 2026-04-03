package com.claudecode.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class HookRuleTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void defaultTimeout_is60000() {
        assertThat(HookRule.DEFAULT_TIMEOUT).isEqualTo(60000);
    }

    @Test
    void constructorWithCommandAndConditions_usesDefaultTimeout() {
        HookConditions conditions = new HookConditions(List.of("bash"), "onSave");
        HookRule rule = new HookRule("npm test", conditions);

        assertThat(rule.command()).isEqualTo("npm test");
        assertThat(rule.timeout()).isEqualTo(HookRule.DEFAULT_TIMEOUT);
        assertThat(rule.conditions()).isEqualTo(conditions);
    }

    @Test
    void fullConstructor_usesProvidedTimeout() {
        HookRule rule = new HookRule("npm test", 30000, null);

        assertThat(rule.command()).isEqualTo("npm test");
        assertThat(rule.timeout()).isEqualTo(30000);
        assertThat(rule.conditions()).isNull();
    }

    @Test
    void jsonConstructor_nullTimeout_usesDefault() {
        HookRule rule = new HookRule("cmd", (Integer) null, null);

        assertThat(rule.timeout()).isEqualTo(HookRule.DEFAULT_TIMEOUT);
    }

    @Test
    void deserialize_withTimeout() throws Exception {
        String json = """
                {"command": "lint", "timeout": 5000}
                """;
        HookRule rule = mapper.readValue(json, HookRule.class);
        assertThat(rule.command()).isEqualTo("lint");
        assertThat(rule.timeout()).isEqualTo(5000);
    }

    @Test
    void deserialize_withoutTimeout_usesDefault() throws Exception {
        String json = """
                {"command": "test"}
                """;
        HookRule rule = mapper.readValue(json, HookRule.class);
        assertThat(rule.command()).isEqualTo("test");
        assertThat(rule.timeout()).isEqualTo(HookRule.DEFAULT_TIMEOUT);
    }

    @Test
    void deserialize_withConditions() throws Exception {
        String json = """
                {
                  "command": "check",
                  "conditions": {
                    "toolNames": ["bash", "read"],
                    "event": "onToolUse"
                  }
                }
                """;
        HookRule rule = mapper.readValue(json, HookRule.class);
        assertThat(rule.conditions()).isNotNull();
        assertThat(rule.conditions().toolNames()).containsExactly("bash", "read");
        assertThat(rule.conditions().event()).isEqualTo("onToolUse");
    }

    @Test
    void deserialize_ignoresUnknownFields() throws Exception {
        String json = """
                {"command": "test", "unknownField": true}
                """;
        HookRule rule = mapper.readValue(json, HookRule.class);
        assertThat(rule.command()).isEqualTo("test");
    }
}
