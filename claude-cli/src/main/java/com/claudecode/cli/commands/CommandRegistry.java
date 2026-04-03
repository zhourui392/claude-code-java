package com.claudecode.cli.commands;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registry for slash commands. Supports registration, lookup by name,
 * and aliases (e.g., /quit -> /exit).
 */
public class CommandRegistry {

    private final Map<String, SlashCommand> commands = new LinkedHashMap<>();
    private final Map<String, String> aliases = new LinkedHashMap<>();

    /**
     * Register a slash command.
     */
    public void register(SlashCommand command) {
        commands.put(command.name(), command);
    }

    /**
     * Register an alias for a command name.
     * For example, registerAlias("quit", "exit") means /quit maps to /exit.
     */
    public void registerAlias(String alias, String commandName) {
        aliases.put(alias, commandName);
    }

    /**
     * Find a command by name or alias.
     *
     * @return the command, or null if not found
     */
    public SlashCommand find(String name) {
        SlashCommand cmd = commands.get(name);
        if (cmd != null) {
            return cmd;
        }
        // Check aliases
        String resolved = aliases.get(name);
        if (resolved != null) {
            return commands.get(resolved);
        }
        return null;
    }

    /**
     * Returns all registered command names (not aliases) for enabled commands.
     */
    public List<String> allCommandNames() {
        return commands.values().stream()
                .filter(SlashCommand::isEnabled)
                .map(SlashCommand::name)
                .toList();
    }

    /**
     * Returns all registered commands (unmodifiable).
     */
    public Map<String, SlashCommand> allCommands() {
        return Collections.unmodifiableMap(commands);
    }
}
