package com.claudecode.cli;

import com.claudecode.cli.pipe.PipeMode;
import com.claudecode.session.state.SessionState;

import java.nio.file.Path;

/**
 * Bootstrap and initialization logic for the CLI.
 * Creates SessionState, ConfigManager, and runs the appropriate mode.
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

            // 3. Determine initial prompt
            String initialPrompt = options.getMessage();
            if (initialPrompt == null && options.getPositionalArgs() != null
                    && !options.getPositionalArgs().isEmpty()) {
                initialPrompt = String.join(" ", options.getPositionalArgs());
            }

            // 4. Run pipe mode or interactive mode
            if (options.isPipe()) {
                state.setInteractive(false);
                var pipeMode = new PipeMode();
                return pipeMode.run(initialPrompt);
            }

            // Interactive mode would launch the REPL here.
            // For now, return success.
            return 0;

        } catch (Exception e) {
            System.err.println("Fatal error: " + e.getMessage());
            if (options.isDebug()) {
                e.printStackTrace();
            }
            return 1;
        }
    }
}
