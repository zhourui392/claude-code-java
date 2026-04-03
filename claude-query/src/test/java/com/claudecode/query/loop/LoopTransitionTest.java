package com.claudecode.query.loop;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LoopTransitionTest {

    @Test
    void testContinue() {
        var transition = LoopTransition.continueLoop("tool_use");
        assertThat(transition).isInstanceOf(LoopTransition.Continue.class);
        assertThat(((LoopTransition.Continue) transition).reason()).isEqualTo("tool_use");
    }

    @Test
    void testTerminal() {
        var transition = LoopTransition.terminal("end_turn");
        assertThat(transition).isInstanceOf(LoopTransition.Terminal.class);
        assertThat(((LoopTransition.Terminal) transition).stopReason()).isEqualTo("end_turn");
    }

    @Test
    void testPatternMatching() {
        LoopTransition transition = LoopTransition.continueLoop("tool_use");
        String result = switch (transition) {
            case LoopTransition.Continue c -> "continue:" + c.reason();
            case LoopTransition.Terminal t -> "terminal:" + t.stopReason();
        };
        assertThat(result).isEqualTo("continue:tool_use");
    }
}
