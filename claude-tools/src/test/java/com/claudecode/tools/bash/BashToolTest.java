package com.claudecode.tools.bash;

import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

import static org.assertj.core.api.Assertions.assertThat;

class BashToolTest {

    private BashTool bashTool;
    private ToolContext context;

    @BeforeEach
    void setUp() {
        bashTool = new BashTool();
        context = new ToolContext(null, System.getProperty("user.dir"), null, null, null);
    }

    @Test
    void nameIsBash() {
        assertThat(bashTool.name()).isEqualTo("Bash");
    }

    @Test
    void executeSimpleEchoCommand() {
        BashInput input = new BashInput("echo hello");
        ToolResult<String> result = bashTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("hello");
    }

    @Test
    void executeCommandCapturesOutput() {
        BashInput input = new BashInput("echo -n 'line1'; echo ' line2'");
        ToolResult<String> result = bashTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("line1");
        assertThat(result.data()).contains("line2");
    }

    @Test
    void executeCommandWithNonZeroExitCodeIsError() {
        BashInput input = new BashInput("exit 1");
        ToolResult<String> result = bashTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
    }

    @Test
    void executeCommandWithTimeout() {
        // Short timeout with a long-running command
        BashInput input = new BashInput("sleep 10", null, 500, false);
        ToolResult<String> result = bashTool.execute(input, context, p -> {});

        assertThat(result.isError()).isTrue();
        assertThat(result.data()).contains("timed out");
    }

    @Test
    void executeBackgroundCommand() {
        BashInput input = new BashInput("echo background", null, 120_000, true);
        ToolResult<String> result = bashTool.execute(input, context, p -> {});

        assertThat(result.isError()).isFalse();
        assertThat(result.data()).contains("background");
    }

    @Test
    void isConcurrencySafeWhenBackground() {
        BashInput bgInput = new BashInput("echo hi", null, 120_000, true);
        assertThat(bashTool.isConcurrencySafe(bgInput)).isTrue();

        BashInput fgInput = new BashInput("echo hi");
        assertThat(bashTool.isConcurrencySafe(fgInput)).isFalse();
    }

    @Test
    void isNotReadOnly() {
        BashInput input = new BashInput("echo hi");
        assertThat(bashTool.isReadOnly(input)).isFalse();
    }

    @Test
    void parseInputFromJson() throws Exception {
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var json = mapper.createObjectNode();
        json.put("command", "ls -la");
        json.put("timeout", 5000);
        json.put("run_in_background", true);

        BashInput parsed = bashTool.parseInput(json);
        assertThat(parsed.command()).isEqualTo("ls -la");
        assertThat(parsed.timeout()).isEqualTo(5000);
        assertThat(parsed.runInBackground()).isTrue();
    }
}
