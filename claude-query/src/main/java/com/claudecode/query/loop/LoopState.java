package com.claudecode.query.loop;

import com.claudecode.core.message.Message;

import java.util.ArrayList;
import java.util.List;

/**
 * Mutable state for the query loop.
 */
public class LoopState {

    private final List<Message> messages;
    private Integer maxOutputTokensOverride;
    private int maxOutputTokensRecoveryCount;
    private int turnCount;

    public LoopState(List<Message> messages, Integer maxOutputTokensOverride) {
        this.messages = new ArrayList<>(messages);
        this.maxOutputTokensOverride = maxOutputTokensOverride;
        this.maxOutputTokensRecoveryCount = 0;
        this.turnCount = 0;
    }

    public List<Message> messages() { return messages; }
    public Integer maxOutputTokensOverride() { return maxOutputTokensOverride; }
    public int maxOutputTokensRecoveryCount() { return maxOutputTokensRecoveryCount; }
    public int turnCount() { return turnCount; }

    public void setMaxOutputTokensOverride(Integer override) {
        this.maxOutputTokensOverride = override;
    }

    public void incrementRecoveryCount() {
        maxOutputTokensRecoveryCount++;
    }

    public void incrementTurnCount() {
        turnCount++;
    }
}
