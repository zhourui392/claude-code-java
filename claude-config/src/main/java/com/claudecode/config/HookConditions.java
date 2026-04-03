package com.claudecode.config;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * Conditions under which a hook rule should be triggered.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record HookConditions(
        @JsonProperty("toolNames") List<String> toolNames,
        @JsonProperty("event") String event
) {
    @JsonCreator
    public HookConditions(
            @JsonProperty("toolNames") List<String> toolNames,
            @JsonProperty("event") String event
    ) {
        this.toolNames = toolNames != null ? List.copyOf(toolNames) : List.of();
        this.event = event;
    }
}
