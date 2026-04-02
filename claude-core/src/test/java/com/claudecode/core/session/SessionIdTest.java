package com.claudecode.core.session;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.*;

class SessionIdTest {

    @Test
    void testGenerate() {
        SessionId id = SessionId.generate();

        assertThat(id).isNotNull();
        assertThat(id.value()).isNotNull();
    }

    @Test
    void testCreationFromUUID() {
        UUID uuid = UUID.randomUUID();
        SessionId id = new SessionId(uuid);

        assertThat(id.value()).isEqualTo(uuid);
    }

    @Test
    void testFromString() {
        String uuidStr = "550e8400-e29b-41d4-a716-446655440000";
        SessionId id = SessionId.fromString(uuidStr);

        assertThat(id.value().toString()).isEqualTo(uuidStr);
    }

    @Test
    void testFromStringInvalid() {
        assertThatThrownBy(() -> SessionId.fromString("not-a-uuid"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void testNullUUIDThrows() {
        assertThatThrownBy(() -> new SessionId(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testEquality() {
        UUID uuid = UUID.randomUUID();
        SessionId a = new SessionId(uuid);
        SessionId b = new SessionId(uuid);

        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    void testInequality() {
        SessionId a = SessionId.generate();
        SessionId b = SessionId.generate();

        assertThat(a).isNotEqualTo(b);
    }

    @Test
    void testToString() {
        UUID uuid = UUID.fromString("550e8400-e29b-41d4-a716-446655440000");
        SessionId id = new SessionId(uuid);

        assertThat(id.toString()).isEqualTo("550e8400-e29b-41d4-a716-446655440000");
    }

    @Test
    void testCostStateCreation() {
        CostState state = new CostState(1.5, 2000L, 500L, java.util.Map.of());

        assertThat(state.totalCostUSD()).isEqualTo(1.5);
        assertThat(state.totalAPIDurationMs()).isEqualTo(2000L);
        assertThat(state.totalToolDurationMs()).isEqualTo(500L);
        assertThat(state.modelUsage()).isEmpty();
    }

    @Test
    void testModelUsageCreation() {
        ModelUsage usage = new ModelUsage(1000, 500, 200, 100, 5, 0.05, 200000, 4096);

        assertThat(usage.inputTokens()).isEqualTo(1000);
        assertThat(usage.outputTokens()).isEqualTo(500);
        assertThat(usage.cacheReadInputTokens()).isEqualTo(200);
        assertThat(usage.cacheCreationInputTokens()).isEqualTo(100);
        assertThat(usage.webSearchRequests()).isEqualTo(5);
        assertThat(usage.costUSD()).isEqualTo(0.05);
        assertThat(usage.contextWindow()).isEqualTo(200000);
        assertThat(usage.maxOutputTokens()).isEqualTo(4096);
    }
}
