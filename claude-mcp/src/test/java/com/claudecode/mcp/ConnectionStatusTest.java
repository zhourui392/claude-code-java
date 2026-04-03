package com.claudecode.mcp;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectionStatusTest {

    @Test
    void shouldHaveAllExpectedValues() {
        ConnectionStatus[] values = ConnectionStatus.values();
        assertThat(values).hasSize(4);
        assertThat(values).containsExactly(
                ConnectionStatus.DISCONNECTED,
                ConnectionStatus.CONNECTING,
                ConnectionStatus.CONNECTED,
                ConnectionStatus.ERROR);
    }

    @Test
    void shouldReturnCorrectName() {
        assertThat(ConnectionStatus.DISCONNECTED.name()).isEqualTo("DISCONNECTED");
        assertThat(ConnectionStatus.CONNECTING.name()).isEqualTo("CONNECTING");
        assertThat(ConnectionStatus.CONNECTED.name()).isEqualTo("CONNECTED");
        assertThat(ConnectionStatus.ERROR.name()).isEqualTo("ERROR");
    }

    @Test
    void shouldResolveFromString() {
        assertThat(ConnectionStatus.valueOf("DISCONNECTED")).isEqualTo(ConnectionStatus.DISCONNECTED);
        assertThat(ConnectionStatus.valueOf("CONNECTED")).isEqualTo(ConnectionStatus.CONNECTED);
    }

    @Test
    void shouldHaveCorrectOrdinals() {
        assertThat(ConnectionStatus.DISCONNECTED.ordinal()).isEqualTo(0);
        assertThat(ConnectionStatus.CONNECTING.ordinal()).isEqualTo(1);
        assertThat(ConnectionStatus.CONNECTED.ordinal()).isEqualTo(2);
        assertThat(ConnectionStatus.ERROR.ordinal()).isEqualTo(3);
    }
}
