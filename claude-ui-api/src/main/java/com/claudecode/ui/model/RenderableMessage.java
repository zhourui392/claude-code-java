package com.claudecode.ui.model;

import java.time.Instant;

/**
 * A message that can be rendered by a {@link com.claudecode.ui.UIRenderer}.
 *
 * @param role      the message role (e.g. "user", "assistant")
 * @param content   the message content
 * @param timestamp when the message was created
 */
public record RenderableMessage(
        String role,
        String content,
        Instant timestamp
) {}
