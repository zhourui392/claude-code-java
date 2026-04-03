package com.claudecode.permissions.bash;

import java.util.List;
import java.util.regex.Pattern;

/**
 * Regex-based dangerous command detection for bash commands.
 */
public final class DangerousPatterns {

    private DangerousPatterns() {
    }

    private record DangerousPattern(Pattern pattern, String description) {
    }

    private static final List<DangerousPattern> PATTERNS = List.of(
            // rm -rf / (but allow /tmp)
            new DangerousPattern(
                    Pattern.compile("rm\\s+(-[a-zA-Z]*r[a-zA-Z]*f|-[a-zA-Z]*f[a-zA-Z]*r)\\s+/(?!tmp)"),
                    "Recursive force delete on root or system path"
            ),
            // chmod 777
            new DangerousPattern(
                    Pattern.compile("chmod\\s+777"),
                    "Setting world-writable permissions"
            ),
            // dd if=/dev
            new DangerousPattern(
                    Pattern.compile("dd\\s+.*if=/dev"),
                    "Direct device read with dd"
            ),
            // mkfs
            new DangerousPattern(
                    Pattern.compile("mkfs\\."),
                    "Filesystem creation command"
            ),
            // Fork bomb: :(){ :|:& };:
            new DangerousPattern(
                    Pattern.compile(":\\(\\)\\s*\\{\\s*:\\|:\\s*&\\s*\\}\\s*;\\s*:"),
                    "Fork bomb detected"
            )
    );

    /**
     * Checks a command string for dangerous patterns.
     *
     * @param command the command to check
     * @return security result: Allowed if safe, Blocked with reason if dangerous
     */
    public static BashSecurityResult check(String command) {
        if (command == null || command.isBlank()) {
            return BashSecurityResult.allowed();
        }
        for (var dp : PATTERNS) {
            if (dp.pattern().matcher(command).find()) {
                return BashSecurityResult.blocked(dp.description());
            }
        }
        return BashSecurityResult.allowed();
    }
}
