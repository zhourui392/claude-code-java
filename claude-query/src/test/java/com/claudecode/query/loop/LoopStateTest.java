package com.claudecode.query.loop;

import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class LoopStateTest {

    @Test
    void testInitialState() {
        var state = new LoopState(List.of(), null);
        assertThat(state.messages()).isEmpty();
        assertThat(state.maxOutputTokensOverride()).isNull();
        assertThat(state.maxOutputTokensRecoveryCount()).isEqualTo(0);
        assertThat(state.turnCount()).isEqualTo(0);
    }

    @Test
    void testInitialStateWithMessages() {
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new TextBlock("Hello")), "Hello", null);
        var state = new LoopState(List.of(msg), 8192);

        assertThat(state.messages()).hasSize(1);
        assertThat(state.maxOutputTokensOverride()).isEqualTo(8192);
    }

    @Test
    void testIncrementRecoveryCount() {
        var state = new LoopState(List.of(), null);
        assertThat(state.maxOutputTokensRecoveryCount()).isEqualTo(0);
        state.incrementRecoveryCount();
        assertThat(state.maxOutputTokensRecoveryCount()).isEqualTo(1);
        state.incrementRecoveryCount();
        assertThat(state.maxOutputTokensRecoveryCount()).isEqualTo(2);
    }

    @Test
    void testIncrementTurnCount() {
        var state = new LoopState(List.of(), null);
        assertThat(state.turnCount()).isEqualTo(0);
        state.incrementTurnCount();
        assertThat(state.turnCount()).isEqualTo(1);
    }

    @Test
    void testMessagesAreMutable() {
        var state = new LoopState(List.of(), null);
        var msg = new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new TextBlock("Hello")), "Hello", null);
        state.messages().add(msg);
        assertThat(state.messages()).hasSize(1);
    }

    @Test
    void testSetMaxOutputTokensOverride() {
        var state = new LoopState(List.of(), null);
        state.setMaxOutputTokensOverride(4096);
        assertThat(state.maxOutputTokensOverride()).isEqualTo(4096);
    }
}
