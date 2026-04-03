package com.claudecode.api.streaming;

import com.claudecode.core.message.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.HashMap;
import java.util.Map;

/**
 * Accumulates content block deltas, especially for tool_use JSON fragments
 * which arrive incrementally via input_json_delta events.
 */
public class ContentBlockAccumulator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final Map<Integer, ContentBlock> startBlocks = new HashMap<>();
    private final Map<Integer, StringBuilder> jsonBuffers = new HashMap<>();
    private final Map<Integer, StringBuilder> textBuffers = new HashMap<>();
    private final Map<Integer, StringBuilder> thinkingBuffers = new HashMap<>();
    private final Map<Integer, String> thinkingSignatures = new HashMap<>();

    /**
     * Start tracking a new content block at the given index.
     */
    public void startBlock(int index, ContentBlock block) {
        startBlocks.put(index, block);
        if (block instanceof ToolUseBlock) {
            jsonBuffers.put(index, new StringBuilder());
        } else if (block instanceof TextBlock) {
            textBuffers.put(index, new StringBuilder());
        } else if (block instanceof ThinkingBlock) {
            thinkingBuffers.put(index, new StringBuilder());
        }
    }

    /**
     * Append a delta to the block at the given index.
     *
     * @param index the block index
     * @param deltaType the type of delta: "text_delta", "input_json_delta", "thinking_delta", "signature_delta"
     * @param deltaText the delta text/json fragment
     */
    public void appendDelta(int index, String deltaType, String deltaText) {
        if (deltaText == null) return;

        switch (deltaType) {
            case "input_json_delta" -> {
                StringBuilder buf = jsonBuffers.get(index);
                if (buf != null) {
                    buf.append(deltaText);
                }
            }
            case "text_delta" -> {
                StringBuilder buf = textBuffers.get(index);
                if (buf != null) {
                    buf.append(deltaText);
                }
            }
            case "thinking_delta" -> {
                StringBuilder buf = thinkingBuffers.get(index);
                if (buf != null) {
                    buf.append(deltaText);
                }
            }
            case "signature_delta" -> {
                thinkingSignatures.merge(index, deltaText, String::concat);
            }
            default -> {
                // Unknown delta type, try text buffer as fallback
                StringBuilder buf = textBuffers.get(index);
                if (buf != null) {
                    buf.append(deltaText);
                }
            }
        }
    }

    /**
     * Finish the block at the given index and return the completed ContentBlock.
     * Returns the accumulated block, or null if the index was not tracked.
     */
    public ContentBlock finishBlock(int index) {
        ContentBlock start = startBlocks.remove(index);
        if (start == null) {
            return null;
        }

        if (start instanceof ToolUseBlock toolUse) {
            StringBuilder buf = jsonBuffers.remove(index);
            String json = buf != null ? buf.toString() : "";
            JsonNode input = parseJsonSafe(json);
            return new ToolUseBlock(toolUse.id(), toolUse.name(), input);
        } else if (start instanceof TextBlock) {
            StringBuilder buf = textBuffers.remove(index);
            String text = buf != null ? buf.toString() : "";
            return new TextBlock(text);
        } else if (start instanceof ThinkingBlock) {
            StringBuilder buf = thinkingBuffers.remove(index);
            String thinking = buf != null ? buf.toString() : "";
            String signature = thinkingSignatures.remove(index);
            return new ThinkingBlock(thinking, signature);
        }

        return start;
    }

    /**
     * Returns the number of blocks currently being accumulated.
     */
    public int activeBlockCount() {
        return startBlocks.size();
    }

    /**
     * Safely parse JSON, returning an empty ObjectNode on failure.
     */
    static JsonNode parseJsonSafe(String json) {
        if (json == null || json.isBlank()) {
            return MAPPER.createObjectNode();
        }
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            // Return empty object for malformed JSON
            return MAPPER.createObjectNode();
        }
    }
}
