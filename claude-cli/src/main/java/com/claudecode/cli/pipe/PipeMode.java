package com.claudecode.cli.pipe;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Non-interactive pipe mode.
 * Reads input from stdin or the provided prompt, processes it, and writes to stdout.
 */
public class PipeMode {

    private final InputStream inputStream;
    private final PrintStream outputStream;
    private final PrintStream errorStream;

    /**
     * Creates a PipeMode with default system streams.
     */
    public PipeMode() {
        this(System.in, System.out, System.err);
    }

    /**
     * Creates a PipeMode with custom streams (for testing).
     */
    public PipeMode(InputStream inputStream, PrintStream outputStream, PrintStream errorStream) {
        this.inputStream = inputStream;
        this.outputStream = outputStream;
        this.errorStream = errorStream;
    }

    /**
     * Run pipe mode with the given initial prompt.
     * If initialPrompt is null, reads from stdin.
     *
     * @param initialPrompt the prompt text, or null to read from stdin
     * @return exit code (0 for success, 1 for error)
     */
    public int run(String initialPrompt) {
        String input;
        if (initialPrompt != null && !initialPrompt.isBlank()) {
            input = initialPrompt;
        } else {
            input = readStdin();
        }

        if (input == null || input.isBlank()) {
            errorStream.println("No input provided");
            return 1;
        }

        // In a full implementation, this would send input to the QueryEngine
        // and stream the response. For now, echo the input as a placeholder.
        outputStream.print(input);
        return 0;
    }

    /**
     * Read all input from stdin.
     */
    public String readStdin() {
        try {
            var reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));
            var sb = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                if (sb.length() > 0) {
                    sb.append("\n");
                }
                sb.append(line);
            }
            return sb.toString();
        } catch (IOException e) {
            return "";
        }
    }
}
