package com.claudecode.session.history;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class FileHistoryTest {

    private FileHistory history;

    @BeforeEach
    void setUp() {
        history = new FileHistory();
    }

    @Test
    void testTrackEdit() {
        Path path = Path.of("/tmp/file.txt");
        history.trackEdit(path, "write");

        assertThat(history.size()).isEqualTo(1);
        var entries = history.getHistory();
        assertThat(entries).hasSize(1);
        assertThat(entries.get(0).path()).isEqualTo(path);
        assertThat(entries.get(0).operation()).isEqualTo("write");
        assertThat(entries.get(0).timestamp()).isNotNull();
    }

    @Test
    void testMultipleEdits() {
        Path path1 = Path.of("/tmp/a.txt");
        Path path2 = Path.of("/tmp/b.txt");

        history.trackEdit(path1, "write");
        history.trackEdit(path2, "write");
        history.trackEdit(path1, "delete");

        assertThat(history.size()).isEqualTo(3);
    }

    @Test
    void testGetHistory() {
        history.trackEdit(Path.of("/tmp/a.txt"), "write");
        history.trackEdit(Path.of("/tmp/b.txt"), "read");

        var entries = history.getHistory();
        assertThat(entries).hasSize(2);
        assertThat(entries.get(0).operation()).isEqualTo("write");
        assertThat(entries.get(1).operation()).isEqualTo("read");
    }

    @Test
    void testGetHistoryByPath() {
        Path target = Path.of("/tmp/target.txt");
        Path other = Path.of("/tmp/other.txt");

        history.trackEdit(target, "write");
        history.trackEdit(other, "write");
        history.trackEdit(target, "modify");

        var filtered = history.getHistoryByPath(target);
        assertThat(filtered).hasSize(2);
        assertThat(filtered).allMatch(e -> e.path().equals(target));
    }

    @Test
    void testHistorySizeLimit() {
        var smallHistory = new FileHistory(5);

        for (int i = 0; i < 10; i++) {
            smallHistory.trackEdit(Path.of("/tmp/file" + i + ".txt"), "write");
        }

        assertThat(smallHistory.size()).isLessThanOrEqualTo(5);
    }

    @Test
    void testGetHistoryReturnsUnmodifiableList() {
        history.trackEdit(Path.of("/tmp/a.txt"), "write");
        var entries = history.getHistory();

        org.junit.jupiter.api.Assertions.assertThrows(
                UnsupportedOperationException.class,
                () -> entries.add(new FileHistoryEntry(Path.of("/tmp"), java.time.Instant.now(), "x"))
        );
    }

    @Test
    void testClear() {
        history.trackEdit(Path.of("/tmp/a.txt"), "write");
        history.trackEdit(Path.of("/tmp/b.txt"), "write");
        assertThat(history.size()).isEqualTo(2);

        history.clear();
        assertThat(history.size()).isEqualTo(0);
        assertThat(history.getHistory()).isEmpty();
    }

    @Test
    void testEmptyHistory() {
        assertThat(history.size()).isEqualTo(0);
        assertThat(history.getHistory()).isEmpty();
        assertThat(history.getHistoryByPath(Path.of("/tmp/x"))).isEmpty();
    }
}
