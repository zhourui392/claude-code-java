package com.claudecode.context.claudemd;

public enum MemoryType {
    USER("User CLAUDE.md"),
    PROJECT("Project CLAUDE.md"),
    LOCAL("Local CLAUDE.md"),
    MANAGED("Managed CLAUDE.md");

    private final String label;

    MemoryType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
