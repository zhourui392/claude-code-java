package com.claudecode.query.compact;

import com.claudecode.core.message.*;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class AutoCompactPolicyTest {

    @Test
    void testShouldNotCompact_plentyRoom() {
        var policy = new AutoCompactPolicy(200_000);
        var messages = createMessagesWithTokens(1000); // ~1000 tokens, 200K window
        assertThat(policy.shouldAutoCompact(messages)).isFalse();
    }

    @Test
    void testShouldCompact_nearLimit() {
        var policy = new AutoCompactPolicy(50_000);
        // Create messages totaling ~45K tokens (close to 50K window)
        var messages = createMessagesWithTokens(45_000);
        assertThat(policy.shouldAutoCompact(messages)).isTrue();
    }

    @Test
    void testShouldNotCompact_afterMaxFailures() {
        var policy = new AutoCompactPolicy(50_000);
        policy.recordFailure();
        policy.recordFailure();
        policy.recordFailure();

        var messages = createMessagesWithTokens(45_000);
        assertThat(policy.shouldAutoCompact(messages)).isFalse();
    }

    @Test
    void testRecordSuccessResetsFailures() {
        var policy = new AutoCompactPolicy(50_000);
        policy.recordFailure();
        policy.recordFailure();
        policy.recordSuccess();

        var messages = createMessagesWithTokens(45_000);
        assertThat(policy.shouldAutoCompact(messages)).isTrue();
    }

    @Test
    void testWarningState_safe() {
        var policy = new AutoCompactPolicy(200_000);
        var state = policy.calculateWarningState(50_000);
        assertThat(state.isAboveWarningThreshold()).isFalse();
        assertThat(state.isAboveAutoCompactThreshold()).isFalse();
        assertThat(state.percentLeft()).isGreaterThan(0.5);
    }

    @Test
    void testWarningState_warning() {
        var policy = new AutoCompactPolicy(200_000);
        var state = policy.calculateWarningState(185_000); // 15K remaining
        assertThat(state.isAboveWarningThreshold()).isTrue();
        assertThat(state.isAboveAutoCompactThreshold()).isFalse();
    }

    @Test
    void testWarningState_autoCompact() {
        var policy = new AutoCompactPolicy(200_000);
        var state = policy.calculateWarningState(190_000); // 10K remaining
        assertThat(state.isAboveWarningThreshold()).isTrue();
        assertThat(state.isAboveAutoCompactThreshold()).isTrue();
    }

    private List<Message> createMessagesWithTokens(int targetTokens) {
        var messages = new ArrayList<Message>();
        int charsNeeded = targetTokens * 4;
        String content = "x".repeat(Math.min(charsNeeded, 100_000));
        messages.add(new UserMessage(UUID.randomUUID(), Instant.now(),
            List.of(new TextBlock(content)), content, null));
        // Add more if needed
        while (charsNeeded > 100_000) {
            charsNeeded -= 100_000;
            String moreContent = "y".repeat(Math.min(charsNeeded, 100_000));
            messages.add(new UserMessage(UUID.randomUUID(), Instant.now(),
                List.of(new TextBlock(moreContent)), moreContent, null));
        }
        return messages;
    }
}
