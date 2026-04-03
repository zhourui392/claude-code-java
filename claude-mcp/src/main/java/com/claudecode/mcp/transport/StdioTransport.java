package com.claudecode.mcp.transport;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * MCP transport that communicates with a child process via stdin/stdout.
 * Each message is a single line of JSON (newline-delimited JSON-RPC).
 */
public class StdioTransport implements McpTransport {

    private final String command;
    private final List<String> args;
    private final Map<String, String> env;
    private final ObjectMapper objectMapper;

    private Process process;
    private BufferedWriter writer;
    private BufferedReader reader;

    public StdioTransport(String command, List<String> args, Map<String, String> env) {
        this.command = command;
        this.args = args != null ? List.copyOf(args) : List.of();
        this.env = env != null ? Map.copyOf(env) : Map.of();
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void start() throws IOException {
        var cmd = new ArrayList<String>();
        cmd.add(command);
        cmd.addAll(args);

        var pb = new ProcessBuilder(cmd)
                .redirectErrorStream(false);
        if (!env.isEmpty()) {
            pb.environment().putAll(env);
        }

        process = pb.start();
        writer = new BufferedWriter(
                new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        reader = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
    }

    @Override
    public JsonNode sendRequest(JsonNode request) throws IOException {
        if (process == null || !process.isAlive()) {
            throw new IOException("Transport process is not running");
        }

        String json = objectMapper.writeValueAsString(request);
        writer.write(json);
        writer.newLine();
        writer.flush();

        String responseLine = reader.readLine();
        if (responseLine == null) {
            throw new IOException("Transport process closed stdout (no response)");
        }

        return objectMapper.readTree(responseLine);
    }

    @Override
    public boolean isAlive() {
        return process != null && process.isAlive();
    }

    @Override
    public void close() {
        if (process != null) {
            try {
                if (writer != null) {
                    writer.close();
                }
            } catch (IOException ignored) {
                // best effort
            }
            process.destroyForcibly();
            process = null;
        }
    }

    /**
     * Returns the command used to start the process.
     */
    public String getCommand() {
        return command;
    }

    /**
     * Returns the arguments passed to the command.
     */
    public List<String> getArgs() {
        return args;
    }

    /**
     * Returns the environment variables set for the process.
     */
    public Map<String, String> getEnv() {
        return env;
    }
}
