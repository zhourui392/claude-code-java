package com.claudecode.ui.event;

/**
 * Event bus for publishing and subscribing to UI events.
 */
public interface UIEventBus {

    /**
     * Subscribes a listener to receive UI events.
     *
     * @param listener the listener to subscribe
     */
    void subscribe(UIEventListener listener);

    /**
     * Unsubscribes a listener from receiving UI events.
     *
     * @param listener the listener to unsubscribe
     */
    void unsubscribe(UIEventListener listener);

    /**
     * Publishes an event to all subscribed listeners.
     *
     * @param event the event to publish
     */
    void publish(UIEvent event);
}
