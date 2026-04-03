package com.claudecode.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class SettingsFileTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void defaultConstructor_allFieldsNull() {
        SettingsFile sf = new SettingsFile();
        assertThat(sf.getModel()).isNull();
        assertThat(sf.getCustomApiKey()).isNull();
        assertThat(sf.getCustomBaseUrl()).isNull();
        assertThat(sf.getMaxTokens()).isNull();
        assertThat(sf.getTemperature()).isNull();
        assertThat(sf.getSystemPrompt()).isNull();
        assertThat(sf.getPermissions()).isNull();
        assertThat(sf.getHooks()).isNull();
        assertThat(sf.getMcpServers()).isNull();
    }

    @Test
    void deserialize_scalarFields() throws Exception {
        String json = """
                {
                  "model": "claude-3-opus",
                  "customApiKey": "sk-test",
                  "customBaseUrl": "https://api.example.com",
                  "maxTokens": 4096,
                  "temperature": 0.7,
                  "systemPrompt": "You are helpful."
                }
                """;
        SettingsFile sf = mapper.readValue(json, SettingsFile.class);
        assertThat(sf.getModel()).isEqualTo("claude-3-opus");
        assertThat(sf.getCustomApiKey()).isEqualTo("sk-test");
        assertThat(sf.getCustomBaseUrl()).isEqualTo("https://api.example.com");
        assertThat(sf.getMaxTokens()).isEqualTo(4096);
        assertThat(sf.getTemperature()).isEqualTo(0.7);
        assertThat(sf.getSystemPrompt()).isEqualTo("You are helpful.");
    }

    @Test
    void deserialize_ignoresUnknownProperties() throws Exception {
        String json = """
                {
                  "model": "opus",
                  "unknownField": "should be ignored",
                  "anotherUnknown": 42
                }
                """;
        SettingsFile sf = mapper.readValue(json, SettingsFile.class);
        assertThat(sf.getModel()).isEqualTo("opus");
    }

    @Test
    void deserialize_permissions() throws Exception {
        String json = """
                {
                  "permissions": {
                    "bash": {
                      "alwaysAllow": ["ls", "cat"],
                      "alwaysDeny": ["rm"]
                    }
                  }
                }
                """;
        SettingsFile sf = mapper.readValue(json, SettingsFile.class);
        assertThat(sf.getPermissions()).containsKey("bash");
        PermissionSettings ps = sf.getPermissions().get("bash");
        assertThat(ps.alwaysAllow()).containsExactly("ls", "cat");
        assertThat(ps.alwaysDeny()).containsExactly("rm");
    }

    @Test
    void deserialize_hooks() throws Exception {
        String json = """
                {
                  "hooks": {
                    "preCommit": [
                      {
                        "command": "npm test",
                        "timeout": 30000
                      }
                    ]
                  }
                }
                """;
        SettingsFile sf = mapper.readValue(json, SettingsFile.class);
        assertThat(sf.getHooks()).containsKey("preCommit");
        assertThat(sf.getHooks().get("preCommit")).hasSize(1);
        HookRule rule = sf.getHooks().get("preCommit").get(0);
        assertThat(rule.command()).isEqualTo("npm test");
        assertThat(rule.timeout()).isEqualTo(30000);
    }

    @Test
    void deserialize_mcpServers() throws Exception {
        String json = """
                {
                  "mcpServers": {
                    "myServer": {
                      "type": "stdio",
                      "command": "node",
                      "args": ["server.js"],
                      "env": {"PORT": "3000"}
                    }
                  }
                }
                """;
        SettingsFile sf = mapper.readValue(json, SettingsFile.class);
        assertThat(sf.getMcpServers()).containsKey("myServer");
        McpServerConfig cfg = sf.getMcpServers().get("myServer");
        assertThat(cfg.type()).isEqualTo("stdio");
        assertThat(cfg.command()).isEqualTo("node");
        assertThat(cfg.args()).containsExactly("server.js");
        assertThat(cfg.env()).containsEntry("PORT", "3000");
    }

    @Test
    void deserialize_emptyJson() throws Exception {
        SettingsFile sf = mapper.readValue("{}", SettingsFile.class);
        assertThat(sf.getModel()).isNull();
        assertThat(sf.getPermissions()).isNull();
        assertThat(sf.getHooks()).isNull();
        assertThat(sf.getMcpServers()).isNull();
    }

    @Test
    void setters_work() {
        SettingsFile sf = new SettingsFile();
        sf.setModel("test-model");
        sf.setMaxTokens(1000);
        sf.setTemperature(0.5);
        assertThat(sf.getModel()).isEqualTo("test-model");
        assertThat(sf.getMaxTokens()).isEqualTo(1000);
        assertThat(sf.getTemperature()).isEqualTo(0.5);
    }
}
