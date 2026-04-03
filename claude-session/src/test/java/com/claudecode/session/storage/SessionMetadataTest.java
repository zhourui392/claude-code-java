package com.claudecode.session.storage;

import com.claudecode.core.session.SessionId;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SessionMetadataTest {

    @Test
    void testCreation() {
        SessionId id = SessionId.generate();
        Instant start = Instant.now();
        Instant modified = Instant.now();

        var metadata = new SessionMetadata(id, start, modified, "Test summary");

        assertThat(metadata.id()).isEqualTo(id);
        assertThat(metadata.startTime()).isEqualTo(start);
        assertThat(metadata.lastModified()).isEqualTo(modified);
        assertThat(metadata.summary()).isEqualTo("Test summary");
    }

    @Test
    void testNullSummaryAllowed() {
        SessionId id = SessionId.generate();
        Instant now = Instant.now();

        var metadata = new SessionMetadata(id, now, now, null);

        assertThat(metadata.summary()).isNull();
    }

    @Test
    void testNullIdThrows() {
        Instant now = Instant.now();
        assertThatThrownBy(() -> new SessionMetadata(null, now, now, "summary"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testNullStartTimeThrows() {
        SessionId id = SessionId.generate();
        Instant now = Instant.now();
        assertThatThrownBy(() -> new SessionMetadata(id, null, now, "summary"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testNullLastModifiedThrows() {
        SessionId id = SessionId.generate();
        Instant now = Instant.now();
        assertThatThrownBy(() -> new SessionMetadata(id, now, null, "summary"))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void testEquality() {
        SessionId id = SessionId.generate();
        Instant start = Instant.parse("2024-01-01T00:00:00Z");
        Instant modified = Instant.parse("2024-01-01T01:00:00Z");

        var m1 = new SessionMetadata(id, start, modified, "Summary");
        var m2 = new SessionMetadata(id, start, modified, "Summary");

        assertThat(m1).isEqualTo(m2);
        assertThat(m1.hashCode()).isEqualTo(m2.hashCode());
    }

    @Test
    void testInequality() {
        SessionId id1 = SessionId.generate();
        SessionId id2 = SessionId.generate();
        Instant now = Instant.now();

        var m1 = new SessionMetadata(id1, now, now, "Summary");
        var m2 = new SessionMetadata(id2, now, now, "Summary");

        assertThat(m1).isNotEqualTo(m2);
    }
}
