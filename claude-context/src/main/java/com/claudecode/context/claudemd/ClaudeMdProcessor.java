package com.claudecode.context.claudemd;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

/**
 * Processes CLAUDE.md content, expanding conditional directives.
 * Supports @if-file-exists, @if-env, @if-command-available.
 */
public final class ClaudeMdProcessor {

    private static final Pattern CONDITIONAL_PATTERN =
        Pattern.compile("@(if-file-exists|if-env|if-command-available)\\s+(.+?)\\n(.*?)(?=@if-|\\z)",
            Pattern.DOTALL);

    private ClaudeMdProcessor() {}

    public static String process(String content, Path projectRoot) {
        if (content == null || content.isEmpty()) {
            return "";
        }

        var matcher = CONDITIONAL_PATTERN.matcher(content);
        var result = new StringBuilder();
        int lastEnd = 0;

        while (matcher.find()) {
            result.append(content, lastEnd, matcher.start());

            String directive = matcher.group(1);
            String argument = matcher.group(2).trim();
            String body = matcher.group(3);

            if (evaluateCondition(directive, argument, projectRoot)) {
                result.append(body);
            }
            lastEnd = matcher.end();
        }

        result.append(content.substring(lastEnd));
        return result.toString().trim();
    }

    static boolean evaluateCondition(String directive, String argument, Path projectRoot) {
        return switch (directive) {
            case "if-file-exists" -> {
                var path = projectRoot.resolve(argument);
                yield Files.exists(path);
            }
            case "if-env" -> System.getenv(argument) != null;
            case "if-command-available" -> isCommandAvailable(argument);
            default -> false;
        };
    }

    private static boolean isCommandAvailable(String command) {
        try {
            var process = new ProcessBuilder("which", command)
                .redirectErrorStream(true).start();
            return process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (Exception e) {
            return false;
        }
    }
}
