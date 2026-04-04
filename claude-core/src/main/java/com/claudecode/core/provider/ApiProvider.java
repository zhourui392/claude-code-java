package com.claudecode.core.provider;

/**
 * API provider types.
 * Matches TS: type APIProvider = 'firstParty' | 'bedrock' | 'vertex' | 'foundry'
 * Determined by environment variables:
 *   CLAUDE_CODE_USE_BEDROCK → bedrock
 *   CLAUDE_CODE_USE_VERTEX  → vertex
 *   CLAUDE_CODE_USE_FOUNDRY → foundry
 *   otherwise               → firstParty (FIRST_PARTY)
 */
public enum ApiProvider {
    FIRST_PARTY,
    BEDROCK,
    VERTEX,
    FOUNDRY
}
