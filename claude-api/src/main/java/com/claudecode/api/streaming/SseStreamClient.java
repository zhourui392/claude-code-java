package com.claudecode.api.streaming;

import com.claudecode.api.MessageRequest;
import com.claudecode.api.provider.AnthropicDirectProvider;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * SSE (Server-Sent Events) streaming client for the Anthropic Messages API.
 * Uses Java HttpClient to POST to /v1/messages with stream:true,
 * parses the SSE frame protocol, and feeds events into StreamEventProcessor.
 */
public class SseStreamClient {

    private static final Logger LOG = Logger.getLogger(SseStreamClient.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String API_VERSION = "2023-06-01";
    private static final Duration REQUEST_TIMEOUT = Duration.ofMinutes(10);

    private final HttpClient httpClient;

    public SseStreamClient() {
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(30))
                .build();
    }

    public SseStreamClient(HttpClient httpClient) {
        this.httpClient = httpClient;
    }

    /**
     * Stream a message request, invoking the event callback for each parsed StreamEvent.
     * Returns the full list of events after the stream completes.
     *
     * @param provider the Anthropic provider (supplies base URL, API key, headers)
     * @param request  the message request
     * @param onEvent  callback invoked for each stream event (for real-time processing)
     * @return all stream events collected during the stream
     * @throws IOException          on I/O errors
     * @throws InterruptedException if the request is interrupted
     */
    public List<StreamEvent> stream(
            AnthropicDirectProvider provider,
            MessageRequest request,
            Consumer<StreamEvent> onEvent
    ) throws IOException, InterruptedException {
        // Build the JSON request body
        String body = buildRequestBody(request);

        // Build HTTP request
        String url = provider.getBaseUrl() + "/v1/messages";
        Map<String, String> headers = provider.buildHeaders();

        var requestBuilder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(REQUEST_TIMEOUT)
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .header("anthropic-version", API_VERSION)
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));

        // Set auth header based on mode (matches TS configureApiKeyHeaders)
        if (provider.getAuthMode() == AnthropicDirectProvider.AuthMode.BEARER_TOKEN) {
            requestBuilder.header("Authorization", "Bearer " + provider.getApiKey());
        } else {
            requestBuilder.header("x-api-key", provider.getApiKey());
        }

        // Add provider headers
        headers.forEach(requestBuilder::header);

        HttpRequest httpRequest = requestBuilder.build();

        LOG.fine(() -> "Streaming request to " + url + " model=" + request.model());

        // Send request and process SSE stream
        HttpResponse<InputStream> response = httpClient.send(
                httpRequest, HttpResponse.BodyHandlers.ofInputStream());

        int statusCode = response.statusCode();
        if (statusCode != 200) {
            String errorBody = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
            LOG.warning("API returned status " + statusCode + ": " + errorBody);
            throw new IOException("Anthropic API returned HTTP " + statusCode + ": " + errorBody);
        }

        return parseSseStream(response.body(), onEvent);
    }

    /**
     * Parse SSE frames from the input stream and produce StreamEvents.
     */
    private List<StreamEvent> parseSseStream(
            InputStream inputStream,
            Consumer<StreamEvent> onEvent
    ) throws IOException {
        StreamEventProcessor processor = new StreamEventProcessor();
        List<StreamEvent> allEvents = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {

            String currentEventType = null;
            StringBuilder dataBuffer = new StringBuilder();

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.isEmpty()) {
                    // Empty line = end of SSE frame, dispatch event
                    if (currentEventType != null && dataBuffer.length() > 0) {
                        dispatchSseEvent(currentEventType, dataBuffer.toString(),
                                processor, allEvents, onEvent);
                    }
                    currentEventType = null;
                    dataBuffer.setLength(0);
                    continue;
                }

                if (line.startsWith("event:")) {
                    currentEventType = line.substring(6).trim();
                } else if (line.startsWith("data:")) {
                    if (dataBuffer.length() > 0) {
                        dataBuffer.append("\n");
                    }
                    dataBuffer.append(line.substring(5).trim());
                }
                // Ignore id:, retry:, and comment lines (starting with :)
            }

            // Handle any remaining buffered event
            if (currentEventType != null && dataBuffer.length() > 0) {
                dispatchSseEvent(currentEventType, dataBuffer.toString(),
                        processor, allEvents, onEvent);
            }
        }

        return allEvents;
    }

    /**
     * Dispatch a single SSE event through the processor.
     */
    private void dispatchSseEvent(
            String eventType,
            String data,
            StreamEventProcessor processor,
            List<StreamEvent> allEvents,
            Consumer<StreamEvent> onEvent
    ) {
        if ("ping".equals(eventType)) {
            return; // Skip keepalive pings
        }

        try {
            JsonNode dataNode = MAPPER.readTree(data);
            List<StreamEvent> events = processor.processRawEvent(eventType, dataNode);
            for (StreamEvent event : events) {
                allEvents.add(event);
                if (onEvent != null) {
                    onEvent.accept(event);
                }
            }
        } catch (Exception e) {
            LOG.log(Level.WARNING, "Failed to parse SSE event: type=" + eventType
                    + " data=" + data, e);
        }
    }

    /**
     * Build the JSON request body for the Messages API.
     */
    String buildRequestBody(MessageRequest request) {
        try {
            ObjectNode body = MAPPER.createObjectNode();
            body.put("model", request.model());
            body.put("max_tokens", request.maxTokens());
            body.put("stream", true);

            // System prompt
            if (request.systemPrompt() != null && !request.systemPrompt().isBlank()) {
                body.put("system", request.systemPrompt());
            }

            // Messages
            ArrayNode messagesArray = body.putArray("messages");
            for (JsonNode msg : request.messages()) {
                messagesArray.add(msg);
            }

            // Tools
            if (!request.tools().isEmpty()) {
                ArrayNode toolsArray = body.putArray("tools");
                for (JsonNode tool : request.tools()) {
                    toolsArray.add(tool);
                }
            }

            // Thinking
            if (request.thinking() != null) {
                body.set("thinking", request.thinking());
            }

            // Extra body fields
            if (request.extraBody() != null) {
                for (var entry : request.extraBody().entrySet()) {
                    body.set(entry.getKey(),
                            MAPPER.valueToTree(entry.getValue()));
                }
            }

            return MAPPER.writeValueAsString(body);
        } catch (Exception e) {
            throw new RuntimeException("Failed to build request body", e);
        }
    }
}
