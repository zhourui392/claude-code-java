package com.claudecode.core.tool;

import com.claudecode.core.message.Message;

import java.util.List;

public record ToolResult<O>(
        O data,
        List<Message> newMessages,
        ContextModifier contextModifier,
        boolean isError
) {
    public static <O> ToolResult<O> success(O data) {
        return new ToolResult<>(data, List.of(), null, false);
    }

    public static <O> ToolResult<O> error(O data) {
        return new ToolResult<>(data, List.of(), null, true);
    }
}
