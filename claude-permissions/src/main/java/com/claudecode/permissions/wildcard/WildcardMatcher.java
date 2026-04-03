package com.claudecode.permissions.wildcard;

import java.util.regex.Pattern;

/**
 * Glob-to-regex conversion for path and pattern matching.
 * Supports *, **, and ? wildcards.
 */
public final class WildcardMatcher {

    private WildcardMatcher() {
    }

    /**
     * Tests whether the given path matches the glob pattern.
     *
     * @param pattern glob pattern (e.g. "src/**&#47;*.java")
     * @param path    the path to test
     * @return true if the path matches
     */
    public static boolean matches(String pattern, String path) {
        if (pattern == null || path == null) {
            return false;
        }
        if (pattern.equals(path)) {
            return true;
        }
        String regex = globToRegex(pattern);
        return Pattern.compile(regex).matcher(path).matches();
    }

    /**
     * Converts a glob pattern to a regex string.
     */
    static String globToRegex(String glob) {
        var sb = new StringBuilder("^");
        int i = 0;
        while (i < glob.length()) {
            char c = glob.charAt(i);
            switch (c) {
                case '*' -> {
                    if (i + 1 < glob.length() && glob.charAt(i + 1) == '*') {
                        // ** matches anything including path separators
                        sb.append(".*");
                        i++; // skip second *
                        // skip trailing slash after **
                        if (i + 1 < glob.length() && glob.charAt(i + 1) == '/') {
                            i++;
                        }
                    } else {
                        // * matches anything except path separator
                        sb.append("[^/]*");
                    }
                }
                case '?' -> sb.append("[^/]");
                case '.' -> sb.append("\\.");
                case '(' -> sb.append("\\(");
                case ')' -> sb.append("\\)");
                case '{' -> sb.append("\\{");
                case '}' -> sb.append("\\}");
                case '[' -> sb.append("\\[");
                case ']' -> sb.append("\\]");
                case '+' -> sb.append("\\+");
                case '^' -> sb.append("\\^");
                case '$' -> sb.append("\\$");
                case '|' -> sb.append("\\|");
                case '\\' -> sb.append("\\\\");
                default -> sb.append(c);
            }
            i++;
        }
        sb.append("$");
        return sb.toString();
    }
}
