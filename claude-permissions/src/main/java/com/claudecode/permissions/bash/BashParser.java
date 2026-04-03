package com.claudecode.permissions.bash;

import java.util.List;

/**
 * Simplified bash command parser.
 * Focuses on command splitting and pattern matching rather than full AST parsing.
 */
public final class BashParser {

    private BashParser() {
    }

    /**
     * Parses a bash command string into its individual sub-commands.
     *
     * @param command the bash command string
     * @return list of individual commands
     */
    public static List<String> parseCommands(String command) {
        return CommandSplitter.split(command);
    }
}
