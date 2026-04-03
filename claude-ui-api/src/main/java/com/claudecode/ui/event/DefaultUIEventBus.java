package com.claudecode.ui.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Default implementation of {@link UIEventBus} backed by a {@link CopyOnWriteArrayList}
 * for thread-safe concurrent access.
 */
public class DefaultUIEventBus implements UIEventBus {

    private final List<UIEventListener> listeners = new CopyOnWriteArrayList<>();

    @Override
    public void subscribe(UIEventListener listener) {
        if (listener == null) {
            throw new NullPointerException("listener must not be null");
        }
        listeners.add(listener);
    }

    @Override
    public void unsubscribe(UIEventListener listener) {
        listeners.remove(listener);
    }

    @Override
    public void publish(UIEvent event) {
        if (event == null) {
            throw new NullPointerException("event must not be null");
        }
        for (UIEventListener listener : listeners) {
            listener.onEvent(event);
        }
    }
}
