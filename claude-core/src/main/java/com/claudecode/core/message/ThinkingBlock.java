package com.claudecode.core.message;

public record ThinkingBlock(String thinking, String signature) implements ContentBlock {

    @Override
    public String type() {
        return "thinking";
    }
}
