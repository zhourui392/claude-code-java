package com.claudecode.context.git;

import java.util.List;

public record GitContext(
    String branch,
    List<String> recentCommits,
    String status
) {
    public String toPromptString() {
        var sb = new StringBuilder();
        sb.append("Current branch: ").append(branch).append("\n");
        if (recentCommits != null && !recentCommits.isEmpty()) {
            sb.append("Recent commits:\n");
            recentCommits.forEach(c -> sb.append("  ").append(c).append("\n"));
        }
        if (status != null && !status.isEmpty()) {
            sb.append("Working tree status:\n").append(status);
        }
        return sb.toString();
    }
}
