package com.claudecode.cli.commands;

/**
 * /exit (and /quit alias) - Exits the REPL.
 */
public class ExitCommand implements SlashCommand {

    /**
     * Exception thrown to signal a graceful exit from the REPL.
     */
    public static class ExitException extends RuntimeException {
        private final int exitCode;

        public ExitException(int exitCode) {
            super("Exit requested with code " + exitCode);
            this.exitCode = exitCode;
        }

        public int getExitCode() {
            return exitCode;
        }
    }

    @Override
    public String name() {
        return "exit";
    }

    @Override
    public String description() {
        return "Exit Claude Code";
    }

    @Override
    public void execute(String args, SlashCommandContext context) {
        context.println("Goodbye!");
        throw new ExitException(0);
    }
}
