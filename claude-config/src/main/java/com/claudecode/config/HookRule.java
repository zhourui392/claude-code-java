package com.claudecode.config;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A single hook rule definition.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record HookRule(
        @JsonProperty("command") String command,
        @JsonProperty("timeout") int timeout,
        @JsonProperty("conditions") HookConditions conditions
) {
    /** Default timeout in milliseconds. */
    public static final int DEFAULT_TIMEOUT = 60000;

    @JsonCreator
    public HookRule(
            @JsonProperty("command") String command,
            @JsonProperty("timeout") Integer timeout,
            @JsonProperty("conditions") HookConditions conditions
    ) {
        this(command, timeout != null ? timeout : DEFAULT_TIMEOUT, conditions);
    }

    /**
     * Convenience constructor with default timeout.
     */
    public HookRule(String command, HookConditions conditions) {
        this(command, DEFAULT_TIMEOUT, conditions);
    }
}
