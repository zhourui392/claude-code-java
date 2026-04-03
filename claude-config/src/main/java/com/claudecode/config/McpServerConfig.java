package com.claudecode.config;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;
import java.util.Map;

/**
 * Configuration for an MCP (Model Context Protocol) server.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record McpServerConfig(
        @JsonProperty("type") String type,
        @JsonProperty("command") String command,
        @JsonProperty("args") List<String> args,
        @JsonProperty("env") Map<String, String> env,
        @JsonProperty("url") String url,
        @JsonProperty("headers") Map<String, String> headers
) {
    @JsonCreator
    public McpServerConfig(
            @JsonProperty("type") String type,
            @JsonProperty("command") String command,
            @JsonProperty("args") List<String> args,
            @JsonProperty("env") Map<String, String> env,
            @JsonProperty("url") String url,
            @JsonProperty("headers") Map<String, String> headers
    ) {
        this.type = type;
        this.command = command;
        this.args = args != null ? List.copyOf(args) : List.of();
        this.env = env != null ? Map.copyOf(env) : Map.of();
        this.url = url;
        this.headers = headers != null ? Map.copyOf(headers) : Map.of();
    }
}
