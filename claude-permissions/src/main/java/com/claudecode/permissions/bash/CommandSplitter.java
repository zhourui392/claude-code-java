package com.claudecode.permissions.bash;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits compound bash commands on operators (&&, ||, |, ;).
 * Respects quoted strings so that operators inside quotes are not split on.
 */
public final class CommandSplitter {

    private CommandSplitter() {
    }

    /**
     * Splits a compound command string into individual sub-commands.
     * Splits on &&, ||, |, and ; while respecting single and double quotes.
     *
     * @param command the compound command string
     * @return list of individual command strings (trimmed)
     */
    public static List<String> split(String command) {
        if (command == null || command.isBlank()) {
            return List.of();
        }

        List<String> commands = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;

        int i = 0;
        while (i < command.length()) {
            char c = command.charAt(i);

            // Handle quote toggling
            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
                current.append(c);
                i++;
                continue;
            }
            if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
                current.append(c);
                i++;
                continue;
            }

            // Only split on operators outside of quotes
            if (!inSingleQuote && !inDoubleQuote) {
                // Check for && or ||
                if (i + 1 < command.length()) {
                    String twoChar = command.substring(i, i + 2);
                    if ("&&".equals(twoChar) || "||".equals(twoChar)) {
                        addIfNotBlank(commands, current);
                        current.setLength(0);
                        i += 2;
                        continue;
                    }
                }
                // Check for | or ;
                if (c == '|' || c == ';') {
                    addIfNotBlank(commands, current);
                    current.setLength(0);
                    i++;
                    continue;
                }
            }

            current.append(c);
            i++;
        }

        addIfNotBlank(commands, current);
        return List.copyOf(commands);
    }

    private static void addIfNotBlank(List<String> list, StringBuilder sb) {
        String trimmed = sb.toString().trim();
        if (!trimmed.isEmpty()) {
            list.add(trimmed);
        }
    }
}
