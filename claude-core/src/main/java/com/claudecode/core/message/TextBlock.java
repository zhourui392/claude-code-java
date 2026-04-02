package com.claudecode.core.message;

import java.util.Objects;

public record TextBlock(String text) implements ContentBlock {

    public TextBlock {
        Objects.requireNonNull(text, "text must not be null");
    }

    @Override
    public String type() {
        return "text";
    }
}
