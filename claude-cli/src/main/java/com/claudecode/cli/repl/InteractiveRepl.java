package com.claudecode.cli.repl;

import com.claudecode.api.ClaudeApiClient;
import com.claudecode.api.MessageRequest;
import com.claudecode.api.MessageRequestBuilder;
import com.claudecode.api.streaming.StreamEvent;
import com.claudecode.core.message.TextBlock;
import com.claudecode.core.message.ToolUseBlock;
import com.claudecode.session.state.SessionState;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;

import com.fasterxml.jackson.databind.JsonNode;
import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

/**
 * Interactive REPL that implements the user input -> API call -> streaming output loop.
 * This is the core interactive experience of the CLI.
 */
public class InteractiveRepl {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DEFAULT_MODEL = "claude-sonnet-4-20250514";

    private final ClaudeApiClient apiClient;
    private final SessionState sessionState;
    private final String model;
    private final PrintStream out;
    private final PrintStream err;
    private final List<JsonNode> conversationHistory = new ArrayList<>();

    public InteractiveRepl(ClaudeApiClient apiClient, SessionState sessionState, String model) {
        this(apiClient, sessionState, model, System.out, System.err);
    }

    public InteractiveRepl(ClaudeApiClient apiClient, SessionState sessionState,
                           String model, PrintStream out, PrintStream err) {
        this.apiClient = apiClient;
        this.sessionState = sessionState;
        this.model = model != null ? model : DEFAULT_MODEL;
        this.out = out;
        this.err = err;
    }

    /**
     * Run the REPL loop. Optionally processes an initial prompt first.
     *
     * @param initialPrompt if non-null, process this prompt before entering the loop
     * @return exit code
     */
    public int run(String initialPrompt) {
        printWelcome();

        try (Terminal terminal = TerminalBuilder.builder()
                .system(true)
                .build()) {

            LineReader reader = LineReaderBuilder.builder()
                    .terminal(terminal)
                    .build();

            // Process initial prompt if provided
            if (initialPrompt != null && !initialPrompt.isBlank()) {
                processUserInput(initialPrompt);
            }

            // Main REPL loop
            while (true) {
                String input;
                try {
                    input = reader.readLine("\u001b[1m> \u001b[0m");
                } catch (UserInterruptException e) {
                    // Ctrl+C: clear current input, continue loop
                    out.println();
                    continue;
                } catch (EndOfFileException e) {
                    // Ctrl+D: exit
                    break;
                }

                if (input == null || input.isBlank()) {
                    continue;
                }

                String trimmed = input.trim();

                // Handle slash commands
                if (InputHandler.isSlashCommand(trimmed)) {
                    if (handleSlashCommand(trimmed)) {
                        break; // exit command
                    }
                    continue;
                }

                // Handle shell commands
                if (InputHandler.isShellCommand(trimmed)) {
                    handleShellCommand(trimmed);
                    continue;
                }

                // Regular input -> API call
                processUserInput(trimmed);
            }

        } catch (Exception e) {
            err.println("REPL error: " + e.getMessage());
            return 1;
        }

        return 0;
    }

    /**
     * Process user input: add to conversation, call API, stream response.
     */
    private void processUserInput(String userText) {
        // Build user message JSON (Anthropic API format)
        ObjectNode userMsg = MAPPER.createObjectNode();
        userMsg.put("role", "user");
        ArrayNode content = userMsg.putArray("content");
        ObjectNode textBlock = content.addObject();
        textBlock.put("type", "text");
        textBlock.put("text", userText);

        conversationHistory.add(userMsg);

        // Build the API request
        MessageRequest request = new MessageRequestBuilder()
                .model(model)
                .messages(conversationHistory)
                .maxTokens(16384)
                .build();

        out.println();

        try {
            // Stream the response, printing text deltas in real-time
            StringBuilder assistantText = new StringBuilder();

            List<StreamEvent> events = apiClient.streamMessages(request, event -> {
                switch (event) {
                    case StreamEvent.ContentBlockDelta delta -> {
                        if ("text_delta".equals(delta.type())) {
                            out.print(delta.text());
                            out.flush();
                            assistantText.append(delta.text());
                        }
                    }
                    case StreamEvent.ErrorEvent error -> {
                        err.println("\nAPI Error: " + error.error().message());
                    }
                    default -> {
                        // Other events (MessageStart, ContentBlockStart, etc.) are handled silently
                    }
                }
            });

            out.println();
            out.println();

            // Add assistant response to conversation history
            ObjectNode assistantMsg = MAPPER.createObjectNode();
            assistantMsg.put("role", "assistant");
            ArrayNode assistantContent = assistantMsg.putArray("content");

            // Extract all content blocks from the final AssistantMessage
            for (StreamEvent event : events) {
                if (event instanceof StreamEvent.AssistantMessageEvent ame) {
                    for (var block : ame.message().content()) {
                        if (block instanceof TextBlock tb) {
                            ObjectNode tb2 = assistantContent.addObject();
                            tb2.put("type", "text");
                            tb2.put("text", tb.text());
                        } else if (block instanceof ToolUseBlock tu) {
                            ObjectNode tu2 = assistantContent.addObject();
                            tu2.put("type", "tool_use");
                            tu2.put("id", tu.id());
                            tu2.put("name", tu.name());
                            tu2.set("input", tu.input());
                        }
                    }

                    // Update session cost tracking
                    var usage = ame.message().usage();
                    if (usage != null) {
                        sessionState.costTracker().addCost(
                                ame.message().model() != null ? ame.message().model() : model,
                                usage, 0L);
                    }
                }
            }

            // Only add if we got content
            if (assistantContent.size() > 0) {
                conversationHistory.add(assistantMsg);
            }

        } catch (Exception e) {
            err.println("\nError: " + e.getMessage());
            // Remove the failed user message from history to allow retry
            conversationHistory.remove(conversationHistory.size() - 1);
        }
    }

    /**
     * Handle slash commands. Returns true if the REPL should exit.
     */
    private boolean handleSlashCommand(String input) {
        String[] parsed = InputHandler.parseSlashCommand(input);
        String command = parsed[0].toLowerCase();

        return switch (command) {
            case "exit", "quit" -> {
                out.println("Goodbye!");
                yield true;
            }
            case "clear" -> {
                conversationHistory.clear();
                out.println("Conversation cleared.");
                yield false;
            }
            case "history" -> {
                out.println("Conversation has " + conversationHistory.size() + " messages.");
                yield false;
            }
            case "model" -> {
                out.println("Current model: " + model);
                yield false;
            }
            case "help" -> {
                printHelp();
                yield false;
            }
            default -> {
                out.println("Unknown command: /" + command + ". Type /help for available commands.");
                yield false;
            }
        };
    }

    /**
     * Handle shell commands (! prefix).
     */
    private void handleShellCommand(String input) {
        String command = InputHandler.parseShellCommand(input);
        try {
            ProcessBuilder pb = new ProcessBuilder("sh", "-c", command);
            pb.inheritIO();
            Process process = pb.start();
            process.waitFor();
        } catch (Exception e) {
            err.println("Shell command error: " + e.getMessage());
        }
    }

    private void printWelcome() {
        out.println("\u001b[1mClaude Code\u001b[0m (Java) v0.1.0");
        out.println("Model: " + model);
        out.println("Type /help for commands, /exit to quit.");
        out.println();
    }

    private void printHelp() {
        out.println("Commands:");
        out.println("  /help     - Show this help");
        out.println("  /clear    - Clear conversation history");
        out.println("  /history  - Show conversation message count");
        out.println("  /model    - Show current model");
        out.println("  /exit     - Exit the REPL");
        out.println("  !<cmd>    - Run a shell command");
    }
}
