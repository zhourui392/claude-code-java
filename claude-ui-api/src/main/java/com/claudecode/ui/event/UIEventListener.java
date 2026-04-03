package com.claudecode.ui.event;

/**
 * Functional interface for listening to UI events.
 */
@FunctionalInterface
public interface UIEventListener {

    /**
     * Called when a UI event is published.
     *
     * @param event the event
     */
    void onEvent(UIEvent event);
}
