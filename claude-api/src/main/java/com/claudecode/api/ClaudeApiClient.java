package com.claudecode.api;

import com.claudecode.api.provider.AnthropicDirectProvider;
import com.claudecode.api.provider.ApiProviderStrategy;
import com.claudecode.api.retry.RetryPolicy;
import com.claudecode.api.streaming.SseStreamClient;
import com.claudecode.api.streaming.StreamEvent;
import com.claudecode.api.streaming.StreamWatchdog;
import com.claudecode.core.message.AssistantMessage;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Main API client for interacting with the Claude API.
 * Supports streaming and non-streaming message requests.
 */
public class ClaudeApiClient {

    private static final Logger LOG = Logger.getLogger(ClaudeApiClient.class.getName());

    private final ApiProviderStrategy provider;
    private final RetryPolicy retryPolicy;
    private final Consumer<String> warningHandler;
    private final SseStreamClient sseClient;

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
        this.sseClient = new SseStreamClient();
    }

    /**
     * Stream messages from the API with a per-event callback for real-time processing.
     *
     * @param request the message request
     * @param onEvent callback invoked for each stream event as it arrives
     * @return list of all stream events
     */
    public List<StreamEvent> streamMessages(MessageRequest request, Consumer<StreamEvent> onEvent) {
        Objects.requireNonNull(request, "request must not be null");

        try (StreamWatchdog watchdog = new StreamWatchdog(warningHandler, () -> {
            warningHandler.accept("Stream timed out after 90000ms");
        })) {
            if (!(provider instanceof AnthropicDirectProvider anthropicProvider)) {
                throw new UnsupportedOperationException(
                        "Streaming is currently only supported for AnthropicDirectProvider");
            }

            // Wrap onEvent to also feed the watchdog
            Consumer<StreamEvent> wrappedOnEvent = event -> {
                watchdog.recordChunk();
                if (onEvent != null) {
                    onEvent.accept(event);
                }
            };

            return sseClient.stream(anthropicProvider, request, wrappedOnEvent);
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Stream I/O error: " + e.getMessage(), e);
            throw new RuntimeException("API streaming failed: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("API streaming interrupted", e);
        }
    }

    /**
     * Stream messages from the API, returning a list of stream events.
     *
     * @param request the message request
     * @return list of stream events
     */
    public List<StreamEvent> streamMessages(MessageRequest request) {
        return streamMessages(request, null);
    }

    /**
     * Send a message and wait for the complete response.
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
