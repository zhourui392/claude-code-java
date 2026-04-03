package com.claudecode.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Callable;

/**
 * Main CLI entry point using Picocli.
 * Parses command-line options and delegates to ClaudeCodeRunner.
 */
@Command(
    name = "claude",
    description = "Claude Code - AI coding assistant",
    mixinStandardHelpOptions = true,
    version = "0.1.0-SNAPSHOT"
)
public class ClaudeCodeApp implements Callable<Integer> {

    @Option(names = {"-m", "--message"}, description = "Initial message/prompt")
    private String message;

    @Option(names = {"-p", "--pipe"}, description = "Non-interactive pipe mode")
    private boolean pipe;

    @Option(names = {"-c", "--continue"}, description = "Continue last session")
    private boolean continueSession;

    @Option(names = {"--resume"}, description = "Resume a specific session by ID",
            arity = "0..1", fallbackValue = "last")
    private String resumeSessionId;

    @Option(names = {"--cwd"}, description = "Working directory")
    private Path cwd;

    @Option(names = {"--debug"}, description = "Enable debug logging")
    private boolean debug;

    @Option(names = {"--model"}, description = "Model to use")
    private String model;

    @Option(names = {"--max-turns"}, description = "Maximum number of agentic turns")
    private int maxTurns;

    @Option(names = {"--no-trust"}, description = "Skip trust dialog")
    private boolean noTrust;

    @Option(names = {"--version"}, versionHelp = true, description = "Print version and exit")
    private boolean versionRequested;

    @Parameters(description = "Initial prompt (positional)", arity = "0..*")
    private List<String> positionalArgs;

    @Override
    public Integer call() {
        var runner = new ClaudeCodeRunner();
        return runner.initialize(this);
    }

    public static void main(String[] args) {
        int exitCode = new CommandLine(new ClaudeCodeApp()).execute(args);
        System.exit(exitCode);
    }

    // --- Getters ---

    public String getMessage() {
        return message;
    }

    public boolean isPipe() {
        return pipe;
    }

    public boolean isContinueSession() {
        return continueSession;
    }

    public String getResumeSessionId() {
        return resumeSessionId;
    }

    public Path getCwd() {
        return cwd;
    }

    public boolean isDebug() {
        return debug;
    }

    public String getModel() {
        return model;
    }

    public int getMaxTurns() {
        return maxTurns;
    }

    public boolean isNoTrust() {
        return noTrust;
    }

    public boolean isVersionRequested() {
        return versionRequested;
    }

    public List<String> getPositionalArgs() {
        return positionalArgs;
    }
}
