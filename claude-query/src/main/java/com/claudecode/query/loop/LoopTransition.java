package com.claudecode.query.loop;

/**
 * Represents the transition decision at the end of a loop iteration.
 */
public sealed interface LoopTransition permits
    LoopTransition.Continue,
    LoopTransition.Terminal {

    record Continue(String reason) implements LoopTransition {}
    record Terminal(String stopReason) implements LoopTransition {}

    static LoopTransition continueLoop(String reason) { return new Continue(reason); }
    static LoopTransition terminal(String stopReason) { return new Terminal(stopReason); }
}
