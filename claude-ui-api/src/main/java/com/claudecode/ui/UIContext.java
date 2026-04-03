package com.claudecode.ui;

/**
 * Context information provided to a UIProvider during initialization.
 *
 * @param interactive    whether the UI is running in interactive mode
 * @param colorEnabled   whether color output is supported
 * @param terminalWidth  the terminal width in columns
 * @param theme          the theme name (e.g. "dark", "light")
 */
public record UIContext(
        boolean interactive,
        boolean colorEnabled,
        int terminalWidth,
        String theme
) {}
