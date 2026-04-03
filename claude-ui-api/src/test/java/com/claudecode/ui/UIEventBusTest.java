package com.claudecode.ui;

import com.claudecode.ui.event.DefaultUIEventBus;
import com.claudecode.ui.event.UIEvent;
import com.claudecode.ui.event.UIEventBus;
import com.claudecode.ui.event.UIEventListener;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;

class UIEventBusTest {

    private UIEventBus eventBus;

    @BeforeEach
    void setUp() {
        eventBus = new DefaultUIEventBus();
    }

    @Test
    void subscribedListenerReceivesPublishedEvents() {
        List<UIEvent> received = new ArrayList<>();
        eventBus.subscribe(received::add);

        var event = new UIEvent.StreamTextEvent("hello");
        eventBus.publish(event);

        assertThat(received).containsExactly(event);
    }

    @Test
    void multipleListenersReceiveEvents() {
        List<UIEvent> received1 = new ArrayList<>();
        List<UIEvent> received2 = new ArrayList<>();

        eventBus.subscribe(received1::add);
        eventBus.subscribe(received2::add);

        var event = new UIEvent.QueryStartEvent();
        eventBus.publish(event);

        assertThat(received1).containsExactly(event);
        assertThat(received2).containsExactly(event);
    }

    @Test
    void unsubscribedListenerDoesNotReceiveEvents() {
        List<UIEvent> received = new ArrayList<>();
        UIEventListener listener = received::add;

        eventBus.subscribe(listener);
        eventBus.publish(new UIEvent.QueryStartEvent());
        assertThat(received).hasSize(1);

        eventBus.unsubscribe(listener);
        eventBus.publish(new UIEvent.StreamTextEvent("after unsubscribe"));
        assertThat(received).hasSize(1);
    }

    @Test
    void publishWithNoSubscribersDoesNotThrow() {
        assertThatCode(() -> eventBus.publish(new UIEvent.ErrorEvent("test")))
                .doesNotThrowAnyException();
    }

    @Test
    void subscribeWithNullThrowsNullPointerException() {
        assertThatThrownBy(() -> eventBus.subscribe(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void publishWithNullThrowsNullPointerException() {
        assertThatThrownBy(() -> eventBus.publish(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void concurrentPublishAndSubscribeIsSafe() throws InterruptedException {
        List<UIEvent> received = Collections.synchronizedList(new ArrayList<>());
        int threadCount = 10;
        int eventsPerThread = 100;
        CountDownLatch latch = new CountDownLatch(threadCount);

        eventBus.subscribe(received::add);

        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        for (int t = 0; t < threadCount; t++) {
            executor.submit(() -> {
                try {
                    for (int i = 0; i < eventsPerThread; i++) {
                        eventBus.publish(new UIEvent.StreamTextEvent("text-" + i));
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(received).hasSize(threadCount * eventsPerThread);
    }

    @Test
    void concurrentSubscribeAndUnsubscribeIsSafe() throws InterruptedException {
        int iterations = 100;
        CountDownLatch latch = new CountDownLatch(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);

        executor.submit(() -> {
            try {
                for (int i = 0; i < iterations; i++) {
                    UIEventListener listener = e -> {};
                    eventBus.subscribe(listener);
                    eventBus.unsubscribe(listener);
                }
            } finally {
                latch.countDown();
            }
        });

        executor.submit(() -> {
            try {
                for (int i = 0; i < iterations; i++) {
                    eventBus.publish(new UIEvent.QueryStartEvent());
                }
            } finally {
                latch.countDown();
            }
        });

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();
        // No exception means test passes
    }
}
