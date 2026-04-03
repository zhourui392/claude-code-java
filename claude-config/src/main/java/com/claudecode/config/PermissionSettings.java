package com.claudecode.config;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Objects;

/**
 * Permission settings for a tool, specifying always-allow and always-deny lists.
 */
public record PermissionSettings(
        @JsonProperty("alwaysAllow") List<String> alwaysAllow,
        @JsonProperty("alwaysDeny") List<String> alwaysDeny
) {
    @JsonCreator
    public PermissionSettings(
            @JsonProperty("alwaysAllow") List<String> alwaysAllow,
            @JsonProperty("alwaysDeny") List<String> alwaysDeny
    ) {
        this.alwaysAllow = alwaysAllow != null ? List.copyOf(alwaysAllow) : List.of();
        this.alwaysDeny = alwaysDeny != null ? List.copyOf(alwaysDeny) : List.of();
    }
}
