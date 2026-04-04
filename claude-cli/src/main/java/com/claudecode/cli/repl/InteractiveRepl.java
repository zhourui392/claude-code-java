package com.claudecode.cli.repl;

import com.claudecode.api.ClaudeApiClient;
import com.claudecode.api.MessageRequest;
import com.claudecode.api.MessageRequestBuilder;
import com.claudecode.api.streaming.StreamEvent;
import com.claudecode.core.message.ContentBlock;
import com.claudecode.core.message.TextBlock;
import com.claudecode.core.message.ToolUseBlock;
import com.claudecode.core.permission.PermissionMode;
import com.claudecode.core.session.SessionId;
import com.claudecode.core.tool.ToolContext;
import com.claudecode.core.tool.ToolRegistry;
import com.claudecode.query.tool.ToolExecutor;
import com.claudecode.query.tool.ToolSchemaGenerator;
import com.claudecode.session.state.SessionState;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.jline.reader.EndOfFileException;
import org.jline.reader.LineReader;
import org.jline.reader.LineReaderBuilder;
import org.jline.reader.UserInterruptException;
import org.jline.terminal.Terminal;
import org.jline.terminal.TerminalBuilder;

/**
 * Interactive REPL that implements the user input -> API call -> tool execution -> streaming output loop.
 * This is the core interactive experience of the CLI.
 */
public class InteractiveRepl {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String DEFAULT_MODEL = "claude-sonnet-4-6";
    private static final int MAX_TOOL_TURNS = 50;

    private final ClaudeApiClient apiClient;
    private final SessionState sessionState;
    private final String model;
    private final PrintStream out;
    private final PrintStream err;
    private final List<JsonNode> conversationHistory = new ArrayList<>();
    private final ToolRegistry toolRegistry;
    private final ToolExecutor toolExecutor;
    private final List<JsonNode> toolDefinitions;

    public InteractiveRepl(ClaudeApiClient apiClient, SessionState sessionState, String model,
                           ToolRegistry toolRegistry) {
        this(apiClient, sessionState, model, toolRegistry, System.out, System.err);
    }

    public InteractiveRepl(ClaudeApiClient apiClient, SessionState sessionState,
                           String model, ToolRegistry toolRegistry,
                           PrintStream out, PrintStream err) {
        this.apiClient = apiClient;
        this.sessionState = sessionState;
        this.model = model != null ? model : DEFAULT_MODEL;
        this.out = out;
        this.err = err;
        this.toolRegistry = toolRegistry;

        // Build tool context
        String cwd = System.getProperty("user.dir");
        ToolContext toolContext = new ToolContext(
                SessionId.generate(), cwd, cwd,
                PermissionMode.DEFAULT, new AtomicBoolean(false));

        this.toolExecutor = new ToolExecutor(toolRegistry, toolContext, out);
        this.toolDefinitions = ToolSchemaGenerator.generateToolDefinitions(toolRegistry, toolContext);
    }

    /**
     * Backward-compatible constructor (no tools).
     */
    public InteractiveRepl(ClaudeApiClient apiClient, SessionState sessionState, String model) {
        this(apiClient, sessionState, model, (ToolRegistry) null, System.out, System.err);
    }

    public InteractiveRepl(ClaudeApiClient apiClient, SessionState sessionState,
                           String model, PrintStream out, PrintStream err) {
        this(apiClient, sessionState, model, (ToolRegistry) null, out, err);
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

                // Regular input -> API call with tool loop
                processUserInput(trimmed);
            }

        } catch (Exception e) {
            err.println("REPL error: " + e.getMessage());
            return 1;
        }

        return 0;
    }

    /**
     * Process user input: add to conversation, call API, execute tools in a loop until end_turn.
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

        // Enter the agentic loop: call API -> maybe execute tools -> repeat
        runAgenticLoop();
    }

    /**
     * The core agentic loop: calls the API, checks for tool_use blocks,
     * executes tools, feeds results back, and repeats until end_turn.
     */
    private void runAgenticLoop() {
        for (int turn = 0; turn < MAX_TOOL_TURNS; turn++) {
            // Build the API request (with tool definitions if available)
            MessageRequestBuilder requestBuilder = new MessageRequestBuilder()
                    .model(model)
                    .messages(conversationHistory)
                    .maxTokens(16384);

            if (toolDefinitions != null && !toolDefinitions.isEmpty()) {
                requestBuilder.tools(toolDefinitions);
            }

            MessageRequest request = requestBuilder.build();

            out.println();

            AssistantResponse response;
            try {
                response = streamAndCollectResponse(request);
            } catch (Exception e) {
                err.println("\nError: " + e.getMessage());
                // Remove the last user/tool_result message to allow retry
                if (!conversationHistory.isEmpty()) {
                    conversationHistory.remove(conversationHistory.size() - 1);
                }
                return;
            }

            // Add assistant message to conversation history
            if (response.assistantNode.has("content") &&
                    response.assistantNode.get("content").size() > 0) {
                conversationHistory.add(response.assistantNode);
            }

            // Check if we got tool_use blocks that need execution
            List<ToolUseBlock> toolUseBlocks = response.toolUseBlocks;

            if (toolUseBlocks.isEmpty() || toolExecutor == null) {
                // No tool calls or no tool support — we're done
                return;
            }

            // Execute tools and build tool_result message
            out.println();
            List<ToolExecutor.ToolExecResult> toolResults =
                    toolExecutor.executeToolUseBlocks(response.contentBlocks);

            // Build user message containing tool_result blocks
            ObjectNode toolResultMsg = MAPPER.createObjectNode();
            toolResultMsg.put("role", "user");
            ArrayNode resultContent = toolResultMsg.putArray("content");

            for (ToolExecutor.ToolExecResult result : toolResults) {
                ObjectNode resultBlock = resultContent.addObject();
                resultBlock.put("type", "tool_result");
                resultBlock.put("tool_use_id", result.toolUseId());
                resultBlock.put("content", result.content());
                if (result.isError()) {
                    resultBlock.put("is_error", true);
                }
            }

            conversationHistory.add(toolResultMsg);

            // Loop back to call API again with tool results
        }

        err.println("\nWarning: reached maximum tool turns (" + MAX_TOOL_TURNS + "), stopping.");
    }

    /**
     * Stream the API response and collect the full assistant message.
     */
    private AssistantResponse streamAndCollectResponse(MessageRequest request) throws Exception {
        StringBuilder assistantText = new StringBuilder();

        List<StreamEvent> events = apiClient.streamMessages(request, event -> {
            switch (event) {
                case StreamEvent.ContentBlockStart blockStart -> {
                    if (blockStart.block() instanceof ToolUseBlock tu) {
                        // Show tool call header as it starts streaming
                        out.println("\u001b[1;36m── " + tu.name() + " ──\u001b[0m");
                    }
                }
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
                    // Other events handled silently
                }
            }
        });

        out.println();

        // Build assistant message JSON and collect content blocks
        ObjectNode assistantNode = MAPPER.createObjectNode();
        assistantNode.put("role", "assistant");
        ArrayNode assistantContent = assistantNode.putArray("content");

        List<ContentBlock> contentBlocks = new ArrayList<>();
        List<ToolUseBlock> toolUseBlocks = new ArrayList<>();

        for (StreamEvent event : events) {
            if (event instanceof StreamEvent.AssistantMessageEvent ame) {
                for (var block : ame.message().content()) {
                    contentBlocks.add(block);

                    if (block instanceof TextBlock tb) {
                        ObjectNode tb2 = assistantContent.addObject();
                        tb2.put("type", "text");
                        tb2.put("text", tb.text());
                    } else if (block instanceof ToolUseBlock tu) {
                        toolUseBlocks.add(tu);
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

        return new AssistantResponse(assistantNode, contentBlocks, toolUseBlocks);
    }

    private record AssistantResponse(
            ObjectNode assistantNode,
            List<ContentBlock> contentBlocks,
            List<ToolUseBlock> toolUseBlocks
    ) {}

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
        int toolCount = toolRegistry != null ? toolRegistry.getAllTools().size() : 0;
        out.println("Tools: " + toolCount + " registered");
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
