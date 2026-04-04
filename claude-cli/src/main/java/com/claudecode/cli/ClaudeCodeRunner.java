package com.claudecode.cli;

import com.claudecode.api.ClaudeApiClient;
import com.claudecode.api.auth.ApiKeyResolver;
import com.claudecode.api.auth.ApiKeyResolver.ApiKeyResolution;
import com.claudecode.api.provider.AnthropicDirectProvider;
import com.claudecode.api.retry.RetryPolicy;
import com.claudecode.cli.pipe.PipeMode;
import com.claudecode.cli.repl.InteractiveRepl;
import com.claudecode.session.state.SessionState;

import java.nio.file.Path;

/**
 * Bootstrap and initialization logic for the CLI.
 * Creates SessionState, resolves API key, creates API client,
 * and runs the appropriate mode (pipe or interactive).
 */
public class ClaudeCodeRunner {

    /**
     * Initialize and run the application based on CLI options.
     *
     * @param options the parsed CLI options
     * @return exit code (0 for success)
     */
    public int initialize(ClaudeCodeApp options) {
        try {
            // 1. Setup working directory
            Path workDir = options.getCwd() != null
                    ? options.getCwd().toAbsolutePath().normalize()
                    : Path.of(".").toAbsolutePath().normalize();

            // 2. Initialize session
            SessionState state = SessionState.create(workDir);

            // 3. Resolve API key
            ApiKeyResolver resolver = new ApiKeyResolver();
            ApiKeyResolution resolution = resolver.resolve();

            if (!resolution.hasKey()) {
                System.err.println("No API key found. Set ANTHROPIC_API_KEY environment variable,");
                System.err.println("or configure apiKeyHelper in ~/.claude/settings.json,");
                System.err.println("or set primaryApiKey in ~/.claude.json");
                return 1;
            }

            if (options.isDebug()) {
                System.err.println("API key resolved from: " + resolution.source());
            }

            // 4. Create API client
            AnthropicDirectProvider provider = new AnthropicDirectProvider(resolution.key());
            ClaudeApiClient apiClient = new ClaudeApiClient(provider, new RetryPolicy(),
                    warning -> System.err.println("[warn] " + warning));

            // 5. Determine initial prompt
            String initialPrompt = options.getMessage();
            if (initialPrompt == null && options.getPositionalArgs() != null
                    && !options.getPositionalArgs().isEmpty()) {
                initialPrompt = String.join(" ", options.getPositionalArgs());
            }

            // 6. Determine model
            String model = options.getModel();

            // 7. Run pipe mode or interactive mode
            if (options.isPipe()) {
                state.setInteractive(false);
                return runPipeMode(apiClient, state, model, initialPrompt);
            }

            // Interactive REPL
            state.setInteractive(true);
            InteractiveRepl repl = new InteractiveRepl(apiClient, state, model);
            return repl.run(initialPrompt);

        } catch (Exception e) {
            System.err.println("Fatal error: " + e.getMessage());
            if (options.isDebug()) {
                e.printStackTrace();
            }
            return 1;
        }
    }

    /**
     * Run pipe (non-interactive) mode: single prompt in, response out.
     */
    private int runPipeMode(ClaudeApiClient apiClient, SessionState state,
                            String model, String initialPrompt) {
        if (initialPrompt == null || initialPrompt.isBlank()) {
            // Read from stdin
            var pipeMode = new PipeMode();
            initialPrompt = pipeMode.readStdin();
        }

        if (initialPrompt == null || initialPrompt.isBlank()) {
            System.err.println("No input provided");
            return 1;
        }

        // Use the InteractiveRepl in single-shot mode (process one prompt then exit)
        InteractiveRepl repl = new InteractiveRepl(apiClient, state, model);
        // For pipe mode, we process the input directly and exit
        // The REPL's processUserInput handles the API call and output
        return runSinglePrompt(apiClient, state, model, initialPrompt);
    }

    /**
     * Execute a single prompt in pipe mode.
     */
    private int runSinglePrompt(ClaudeApiClient apiClient, SessionState state,
                                String model, String prompt) {
        try {
            var requestBuilder = new com.claudecode.api.MessageRequestBuilder()
                    .model(model != null ? model : "claude-sonnet-4-20250514")
                    .maxTokens(16384);

            var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            var userMsg = mapper.createObjectNode();
            userMsg.put("role", "user");
            var content = userMsg.putArray("content");
            var textBlock = content.addObject();
            textBlock.put("type", "text");
            textBlock.put("text", prompt);
            requestBuilder.addMessage(userMsg);

            var request = requestBuilder.build();

            apiClient.streamMessages(request, event -> {
                if (event instanceof com.claudecode.api.streaming.StreamEvent.ContentBlockDelta delta) {
                    if ("text_delta".equals(delta.type())) {
                        System.out.print(delta.text());
                        System.out.flush();
                    }
                }
            });

            System.out.println();
            return 0;
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            return 1;
        }
    }
}
