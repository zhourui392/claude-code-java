package com.claudecode.core.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.*;

class ExceptionTest {

    @Test
    void testApiException() {
        ApiException ex = new ApiException("Rate limited", 429);

        assertThat(ex).isInstanceOf(ClaudeException.class);
        assertThat(ex).isInstanceOf(RuntimeException.class);
        assertThat(ex.getMessage()).isEqualTo("Rate limited");
        assertThat(ex.statusCode()).isEqualTo(429);
    }

    @Test
    void testApiExceptionWithCause() {
        RuntimeException cause = new RuntimeException("connection error");
        ApiException ex = new ApiException("API call failed", 500, cause);

        assertThat(ex.getCause()).isEqualTo(cause);
        assertThat(ex.statusCode()).isEqualTo(500);
    }

    @Test
    void testToolExecutionException() {
        ToolExecutionException ex = new ToolExecutionException("bash", "Command failed");

        assertThat(ex).isInstanceOf(ClaudeException.class);
        assertThat(ex.getMessage()).isEqualTo("Command failed");
        assertThat(ex.toolName()).isEqualTo("bash");
    }

    @Test
    void testToolExecutionExceptionWithCause() {
        Exception cause = new Exception("IO error");
        ToolExecutionException ex = new ToolExecutionException("file_read", "Failed to read", cause);

        assertThat(ex.getCause()).isEqualTo(cause);
        assertThat(ex.toolName()).isEqualTo("file_read");
    }

    @Test
    void testPermissionDeniedException() {
        PermissionDeniedException ex = new PermissionDeniedException("bash", "Not allowed by policy");

        assertThat(ex).isInstanceOf(ClaudeException.class);
        assertThat(ex.getMessage()).isEqualTo("Not allowed by policy");
        assertThat(ex.toolName()).isEqualTo("bash");
    }

    @Test
    void testSessionException() {
        SessionException ex = new SessionException("Session expired");

        assertThat(ex).isInstanceOf(ClaudeException.class);
        assertThat(ex.getMessage()).isEqualTo("Session expired");
    }

    @Test
    void testSessionExceptionWithCause() {
        Exception cause = new Exception("timeout");
        SessionException ex = new SessionException("Session timed out", cause);

        assertThat(ex.getCause()).isEqualTo(cause);
    }

    @Test
    void testConfigException() {
        ConfigException ex = new ConfigException("Invalid config key");

        assertThat(ex).isInstanceOf(ClaudeException.class);
        assertThat(ex.getMessage()).isEqualTo("Invalid config key");
    }

    @Test
    void testConfigExceptionWithCause() {
        Exception cause = new Exception("parse error");
        ConfigException ex = new ConfigException("Failed to parse config", cause);

        assertThat(ex.getCause()).isEqualTo(cause);
    }

    @Test
    void testCompactionException() {
        CompactionException ex = new CompactionException("Compaction failed");

        assertThat(ex).isInstanceOf(ClaudeException.class);
        assertThat(ex.getMessage()).isEqualTo("Compaction failed");
    }

    @Test
    void testCompactionExceptionWithCause() {
        Exception cause = new Exception("API error");
        CompactionException ex = new CompactionException("Could not compact", cause);

        assertThat(ex.getCause()).isEqualTo(cause);
    }

    @Test
    void testSealedHierarchy() {
        // All exception types extend ClaudeException
        ClaudeException api = new ApiException("err", 500);
        ClaudeException tool = new ToolExecutionException("t", "err");
        ClaudeException perm = new PermissionDeniedException("t", "err");
        ClaudeException session = new SessionException("err");
        ClaudeException config = new ConfigException("err");
        ClaudeException compact = new CompactionException("err");

        assertThat(api).isInstanceOf(ClaudeException.class);
        assertThat(tool).isInstanceOf(ClaudeException.class);
        assertThat(perm).isInstanceOf(ClaudeException.class);
        assertThat(session).isInstanceOf(ClaudeException.class);
        assertThat(config).isInstanceOf(ClaudeException.class);
        assertThat(compact).isInstanceOf(ClaudeException.class);
    }
}
