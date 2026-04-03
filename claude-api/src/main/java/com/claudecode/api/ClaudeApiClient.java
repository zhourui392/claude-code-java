package com.claudecode.api;

import com.claudecode.api.provider.ApiProviderStrategy;
import com.claudecode.api.retry.RetryPolicy;
import com.claudecode.api.streaming.StreamEvent;
import com.claudecode.api.streaming.StreamEventProcessor;
import com.claudecode.api.streaming.StreamWatchdog;
import com.claudecode.core.message.AssistantMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * Main API client for interacting with the Claude API.
 * Supports streaming and non-streaming message requests.
 */
public class ClaudeApiClient {

    private final ApiProviderStrategy provider;
    private final RetryPolicy retryPolicy;
    private final Consumer<String> warningHandler;

    /**
     * Creates a new ClaudeApiClient.
     *
     * @param provider the API provider strategy
     * @param retryPolicy the retry policy to use
     */
    public ClaudeApiClient(ApiProviderStrategy provider, RetryPolicy retryPolicy) {
        this(provider, retryPolicy, null);
    }

    /**
     * Creates a new ClaudeApiClient with a warning handler.
     *
     * @param provider the API provider strategy
     * @param retryPolicy the retry policy to use
     * @param warningHandler callback for stream warnings
     */
    public ClaudeApiClient(ApiProviderStrategy provider, RetryPolicy retryPolicy, Consumer<String> warningHandler) {
        this.provider = Objects.requireNonNull(provider, "provider must not be null");
        this.retryPolicy = retryPolicy != null ? retryPolicy : new RetryPolicy();
        this.warningHandler = warningHandler != null ? warningHandler : s -> {};
    }

    /**
     * Stream messages from the API, returning a list of stream events.
     * In a full implementation, this would return an Iterator/Flow for lazy consumption.
     *
     * @param request the message request
     * @return list of stream events
     */
    public List<StreamEvent> streamMessages(MessageRequest request) {
        Objects.requireNonNull(request, "request must not be null");

        // Create a watchdog for timeout monitoring
        try (StreamWatchdog watchdog = new StreamWatchdog(warningHandler, () -> {
            warningHandler.accept("Stream timed out after 90000ms");
        })) {
            // Create the client from the provider
            Object client = provider.createClient(0);

            // Create event processor
            StreamEventProcessor processor = new StreamEventProcessor();

            // In a real implementation, this would:
            // 1. Send the request via the client
            // 2. Process the SSE stream
            // 3. Record chunks to the watchdog
            // 4. Yield events through the processor

            // For now, return empty list - actual streaming will be wired up
            // when the HTTP layer is implemented
            return new ArrayList<>();
        }
    }

    /**
     * Send a message and wait for the complete response.
     * This is the non-streaming counterpart to streamMessages().
     *
     * @param request the message request
     * @return the complete assistant message, or null if no response
     */
    public AssistantMessage sendMessage(MessageRequest request) {
        List<StreamEvent> events = streamMessages(request);
        AssistantMessage last = null;
        for (StreamEvent event : events) {
            if (event instanceof StreamEvent.AssistantMessageEvent e) {
                last = e.message();
            }
        }
        return last;
    }

    /**
     * Get the provider strategy.
     */
    public ApiProviderStrategy getProvider() {
        return provider;
    }

    /**
     * Get the retry policy.
     */
    public RetryPolicy getRetryPolicy() {
        return retryPolicy;
    }
}
