package com.claudecode.permissions.bash;

import java.util.List;

/**
 * Checks bash commands for dangerous patterns.
 * Splits compound commands and checks each sub-command individually.
 */
public class BashSecurityChecker {

    /**
     * Checks whether a bash command is safe to execute.
     *
     * @param command the full bash command string
     * @return Allowed if safe, Blocked with reason if dangerous
     */
    public BashSecurityResult check(String command) {
        if (command == null || command.isBlank()) {
            return BashSecurityResult.allowed();
        }

        // First check the full command for patterns that span operators (e.g. fork bomb)
        BashSecurityResult fullCheck = DangerousPatterns.check(command);
        if (fullCheck.isBlocked()) {
            return fullCheck;
        }

        // Then split into sub-commands and check each individually
        List<String> subCommands = CommandSplitter.split(command);
        for (String subCommand : subCommands) {
            BashSecurityResult result = DangerousPatterns.check(subCommand);
            if (result.isBlocked()) {
                return result;
            }
        }

        return BashSecurityResult.allowed();
    }
}
