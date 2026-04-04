package com.claudecode.cli;

import com.claudecode.api.ClaudeApiClient;
import com.claudecode.api.MessageRequestBuilder;
import com.claudecode.api.provider.AnthropicDirectProvider;
import com.claudecode.api.provider.AnthropicDirectProvider.AuthMode;
import com.claudecode.api.retry.RetryPolicy;
import com.claudecode.api.streaming.StreamEvent;
import com.claudecode.cli.pipe.PipeMode;
import com.claudecode.cli.repl.InteractiveRepl;
import com.claudecode.config.SettingsEnvLoader;
import com.claudecode.core.model.ModelResolver;
import com.claudecode.core.tool.ToolRegistry;
import com.claudecode.session.state.SessionState;
import com.claudecode.tools.DefaultToolRegistry;
import com.claudecode.tools.ToolRegistrar;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.util.Map;

/**
 * Bootstrap and initialization logic for the CLI.
 *
 * Initialization order (matches TS bootstrap):
 * 1. Load settings.json env section and merge with real environment
 * 2. Resolve credential: ANTHROPIC_API_KEY → ANTHROPIC_AUTH_TOKEN → apiKeyHelper → config
 * 3. Determine auth mode and base URL
 * 4. Resolve model (alias or full ID)
 * 5. Create API client and run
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

            // 3. Load settings.json env (merges with real env)
            SettingsEnvLoader env = new SettingsEnvLoader();

            // 4. Resolve credential and auth mode
            // Priority (matches TS getAnthropicApiKey + configureApiKeyHeaders):
            //   ANTHROPIC_API_KEY (x-api-key header)
            //   ANTHROPIC_AUTH_TOKEN (Authorization: Bearer header)
            //   apiKeyHelper from settings
            //   primaryApiKey from global config
            String credential = null;
            AuthMode authMode = AuthMode.API_KEY;

            // Check ANTHROPIC_API_KEY first
            String apiKey = env.get("ANTHROPIC_API_KEY");
            if (apiKey != null && !apiKey.isBlank()) {
                credential = apiKey;
                authMode = AuthMode.API_KEY;
            }

            // Then check ANTHROPIC_AUTH_TOKEN (Bearer mode)
            if (credential == null) {
                String authToken = env.get("ANTHROPIC_AUTH_TOKEN");
                if (authToken != null && !authToken.isBlank()) {
                    credential = authToken;
                    authMode = AuthMode.BEARER_TOKEN;
                }
            }

            // Fall back to apiKeyHelper and config file
            if (credential == null) {
                var resolver = new com.claudecode.api.auth.ApiKeyResolver();
                var resolution = resolver.resolve();
                if (resolution.hasKey()) {
                    credential = resolution.key();
                    authMode = AuthMode.API_KEY;
                }
            }

            if (credential == null) {
                System.err.println("No API key found. Configure one of:");
                System.err.println("  1. env.ANTHROPIC_API_KEY in ~/.claude/settings.json");
                System.err.println("  2. env.ANTHROPIC_AUTH_TOKEN in ~/.claude/settings.json");
                System.err.println("  3. ANTHROPIC_API_KEY environment variable");
                System.err.println("  4. apiKeyHelper in ~/.claude/settings.json");
                System.err.println("  5. primaryApiKey in ~/.claude.json");
                return 1;
            }

            // 5. Resolve base URL
            String baseUrl = env.getOrDefault("ANTHROPIC_BASE_URL", "https://api.anthropic.com");

            if (options.isDebug()) {
                System.err.println("Auth mode: " + authMode);
                System.err.println("Base URL: " + baseUrl);
                System.err.println("Credential: " + credential.substring(0, Math.min(8, credential.length())) + "...");
            }

            // 6. Create API client
            AnthropicDirectProvider provider = new AnthropicDirectProvider(
                    credential, authMode, baseUrl, Map.of());
            ClaudeApiClient apiClient = new ClaudeApiClient(provider, new RetryPolicy(),
                    warning -> System.err.println("[warn] " + warning));

            // 7. Determine initial prompt
            String initialPrompt = options.getMessage();
            if (initialPrompt == null && options.getPositionalArgs() != null
                    && !options.getPositionalArgs().isEmpty()) {
                initialPrompt = String.join(" ", options.getPositionalArgs());
            }

            // 8. Resolve model: CLI --model > settings.json model > default
            String model = options.getModel();
            if (model == null || model.isBlank()) {
                model = env.getSettingsModel();
            }
            model = ModelResolver.resolve(model);

            if (options.isDebug()) {
                System.err.println("Model: " + model);
            }

            // 9. Run pipe mode or interactive mode
            if (options.isPipe()) {
                state.setInteractive(false);
                return runPipeMode(apiClient, state, model, initialPrompt);
            }

            // Interactive REPL — register all built-in tools
            state.setInteractive(true);
            DefaultToolRegistry toolRegistry = new DefaultToolRegistry();
            new ToolRegistrar().registerAll(toolRegistry);

            InteractiveRepl repl = new InteractiveRepl(apiClient, state, model, toolRegistry);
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
            var pipeMode = new PipeMode();
            initialPrompt = pipeMode.readStdin();
        }

        if (initialPrompt == null || initialPrompt.isBlank()) {
            System.err.println("No input provided");
            return 1;
        }

        return runSinglePrompt(apiClient, model, initialPrompt);
    }

    /**
     * Execute a single prompt in pipe mode.
     */
    private int runSinglePrompt(ClaudeApiClient apiClient, String model, String prompt) {
        try {
            var mapper = new ObjectMapper();
            var userMsg = mapper.createObjectNode();
            userMsg.put("role", "user");
            var content = userMsg.putArray("content");
            content.addObject().put("type", "text").put("text", prompt);

            var request = new MessageRequestBuilder()
                    .model(model)
                    .addMessage(userMsg)
                    .maxTokens(16384)
                    .build();

            apiClient.streamMessages(request, event -> {
                if (event instanceof StreamEvent.ContentBlockDelta delta
                        && "text_delta".equals(delta.type())) {
                    System.out.print(delta.text());
                    System.out.flush();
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
