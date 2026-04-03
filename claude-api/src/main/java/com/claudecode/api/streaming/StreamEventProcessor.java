package com.claudecode.api.streaming;

import com.claudecode.api.error.ApiError;
import com.claudecode.core.message.*;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Processes raw SSE events into high-level StreamEvent instances.
 * Tracks usage accumulation across the stream.
 */
public class StreamEventProcessor {

    private final ContentBlockAccumulator accumulator = new ContentBlockAccumulator();
    private Usage currentUsage = Usage.EMPTY;
    private String stopReason;
    private String messageId;
    private String model;
    private long ttfbMs = -1;
    private final long startTimeNanos = System.nanoTime();
    private final List<ContentBlock> completedBlocks = new ArrayList<>();

    /**
     * Process a message_start event.
     */
    public List<StreamEvent> processMessageStart(String id, String model, Usage usage) {
        this.messageId = id;
        this.model = model;
        if (usage != null) {
            this.currentUsage = usage;
        }
        if (ttfbMs < 0) {
            ttfbMs = elapsedMs();
        }
        return List.of(new StreamEvent.MessageStart(id, currentUsage));
    }

    /**
     * Process a content_block_start event.
     */
    public List<StreamEvent> processContentBlockStart(int index, ContentBlock block) {
        accumulator.startBlock(index, block);
        return List.of(new StreamEvent.ContentBlockStart(index, block));
    }

    /**
     * Process a content_block_delta event.
     *
     * @param index the block index
     * @param deltaType the delta type (e.g., "text_delta", "input_json_delta")
     * @param deltaText the delta text fragment
     */
    public List<StreamEvent> processContentBlockDelta(int index, String deltaType, String deltaText) {
        accumulator.appendDelta(index, deltaType, deltaText);
        return List.of(new StreamEvent.ContentBlockDelta(index, deltaType, deltaText));
    }

    /**
     * Process a content_block_stop event. May emit an AssistantMessageEvent
     * if a complete block was accumulated.
     */
    public List<StreamEvent> processContentBlockStop(int index) {
        ContentBlock block = accumulator.finishBlock(index);
        var results = new ArrayList<StreamEvent>();
        results.add(new StreamEvent.ContentBlockStop(index));

        if (block != null) {
            completedBlocks.add(block);
        }

        return results;
    }

    /**
     * Process a message_delta event (contains stop_reason and usage updates).
     */
    public List<StreamEvent> processMessageDelta(String stopReason, Usage deltaUsage) {
        this.stopReason = stopReason;
        if (deltaUsage != null) {
            this.currentUsage = this.currentUsage.add(deltaUsage);
        }
        return List.of(new StreamEvent.MessageDelta(stopReason, currentUsage));
    }

    /**
     * Process a message_stop event. Emits the final AssistantMessageEvent.
     */
    public List<StreamEvent> processMessageStop() {
        var results = new ArrayList<StreamEvent>();
        results.add(new StreamEvent.MessageStop());

        // Build the final AssistantMessage from accumulated blocks
        AssistantMessage message = new AssistantMessage(
                UUID.randomUUID(),
                Instant.now(),
                messageId,
                List.copyOf(completedBlocks),
                stopReason,
                currentUsage,
                model,
                null,
                0.0
        );
        results.add(new StreamEvent.AssistantMessageEvent(message));

        return results;
    }

    /**
     * Process an error event.
     */
    public List<StreamEvent> processError(int statusCode, String message, String type) {
        return List.of(new StreamEvent.ErrorEvent(new ApiError(statusCode, message, type)));
    }

    /**
     * Process a raw SSE event from a JsonNode.
     */
    public List<StreamEvent> processRawEvent(String eventType, JsonNode data) {
        return switch (eventType) {
            case "message_start" -> {
                JsonNode msg = data.get("message");
                String id = msg != null && msg.has("id") ? msg.get("id").asText() : null;
                String mdl = msg != null && msg.has("model") ? msg.get("model").asText() : null;
                Usage usage = parseUsage(msg != null ? msg.get("usage") : null);
                yield processMessageStart(id, mdl, usage);
            }
            case "content_block_start" -> {
                int index = data.has("index") ? data.get("index").asInt() : 0;
                ContentBlock block = parseContentBlock(data.get("content_block"));
                yield processContentBlockStart(index, block);
            }
            case "content_block_delta" -> {
                int index = data.has("index") ? data.get("index").asInt() : 0;
                JsonNode delta = data.get("delta");
                String deltaType = delta != null && delta.has("type") ? delta.get("type").asText() : "text_delta";
                String text = extractDeltaText(delta, deltaType);
                yield processContentBlockDelta(index, deltaType, text);
            }
            case "content_block_stop" -> {
                int index = data.has("index") ? data.get("index").asInt() : 0;
                yield processContentBlockStop(index);
            }
            case "message_delta" -> {
                JsonNode delta = data.get("delta");
                String sr = delta != null && delta.has("stop_reason") ? delta.get("stop_reason").asText() : null;
                Usage usage = parseUsage(data.get("usage"));
                yield processMessageDelta(sr, usage);
            }
            case "message_stop" -> processMessageStop();
            case "error" -> {
                JsonNode err = data.get("error");
                int code = err != null && err.has("status_code") ? err.get("status_code").asInt() : 500;
                String msg = err != null && err.has("message") ? err.get("message").asText() : "Unknown error";
                String type = err != null && err.has("type") ? err.get("type").asText() : "error";
                yield processError(code, msg, type);
            }
            default -> List.of();
        };
    }

    /**
     * Get the current accumulated usage.
     */
    public Usage getCurrentUsage() {
        return currentUsage;
    }

    /**
     * Get the time-to-first-byte in milliseconds, or -1 if not yet received.
     */
    public long getTtfbMs() {
        return ttfbMs;
    }

    /**
     * Get the stop reason from the last message_delta.
     */
    public String getStopReason() {
        return stopReason;
    }

    private long elapsedMs() {
        return (System.nanoTime() - startTimeNanos) / 1_000_000;
    }

    private static Usage parseUsage(JsonNode usageNode) {
        if (usageNode == null) return Usage.EMPTY;
        return new Usage(
                usageNode.has("input_tokens") ? usageNode.get("input_tokens").asLong() : 0,
                usageNode.has("output_tokens") ? usageNode.get("output_tokens").asLong() : 0,
                usageNode.has("cache_read_input_tokens") ? usageNode.get("cache_read_input_tokens").asLong() : 0,
                usageNode.has("cache_creation_input_tokens") ? usageNode.get("cache_creation_input_tokens").asLong() : 0
        );
    }

    private static ContentBlock parseContentBlock(JsonNode blockNode) {
        if (blockNode == null) return new TextBlock("");
        String type = blockNode.has("type") ? blockNode.get("type").asText() : "text";
        return switch (type) {
            case "tool_use" -> new ToolUseBlock(
                    blockNode.has("id") ? blockNode.get("id").asText() : "",
                    blockNode.has("name") ? blockNode.get("name").asText() : "",
                    blockNode.has("input") ? blockNode.get("input") : null
            );
            case "thinking" -> new ThinkingBlock(
                    blockNode.has("thinking") ? blockNode.get("thinking").asText() : "",
                    blockNode.has("signature") ? blockNode.get("signature").asText() : null
            );
            default -> new TextBlock(
                    blockNode.has("text") ? blockNode.get("text").asText() : ""
            );
        };
    }

    private static String extractDeltaText(JsonNode delta, String deltaType) {
        if (delta == null) return "";
        return switch (deltaType) {
            case "input_json_delta" -> delta.has("partial_json") ? delta.get("partial_json").asText() : "";
            case "thinking_delta" -> delta.has("thinking") ? delta.get("thinking").asText() : "";
            case "signature_delta" -> delta.has("signature") ? delta.get("signature").asText() : "";
            default -> delta.has("text") ? delta.get("text").asText() : "";
        };
    }
}
