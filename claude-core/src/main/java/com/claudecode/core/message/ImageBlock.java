package com.claudecode.core.message;

public record ImageBlock(String mediaType, String data, String source) implements ContentBlock {

    @Override
    public String type() {
        return "image";
    }
}
