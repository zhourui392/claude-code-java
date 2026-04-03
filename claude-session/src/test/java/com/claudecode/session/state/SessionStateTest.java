package com.claudecode.session.state;

import com.claudecode.core.session.SessionId;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

class SessionStateTest {

    @AfterEach
    void cleanup() {
        SessionState.clearCurrent();
    }

    @Test
    void testCreateSession() {
        Path cwd = Path.of("/tmp/test");
        SessionState state = SessionState.create(cwd);

        assertThat(state).isNotNull();
        assertThat(state.sessionId()).isNotNull();
        assertThat(state.cwd()).isEqualTo(cwd);
        assertThat(state.originalCwd()).isEqualTo(cwd);
        assertThat(state.startTime()).isNotNull();
        assertThat(state.costTracker()).isNotNull();
        assertThat(state.isInteractive()).isTrue();
    }

    @Test
    void testResumeSession() {
        SessionId id = SessionId.generate();
        Path cwd = Path.of("/tmp/resume");
        SessionState state = SessionState.resume(id, cwd);

        assertThat(state.sessionId()).isEqualTo(id);
        assertThat(state.cwd()).isEqualTo(cwd);
    }

    @Test
    void testCurrentIsSetOnCreate() {
        Path cwd = Path.of("/tmp/test");
        SessionState state = SessionState.create(cwd);

        assertThat(SessionState.current()).isSameAs(state);
    }

    @Test
    void testCurrentIsSetOnResume() {
        SessionId id = SessionId.generate();
        Path cwd = Path.of("/tmp/test");
        SessionState state = SessionState.resume(id, cwd);

        assertThat(SessionState.current()).isSameAs(state);
    }

    @Test
    void testCwdManagement() {
        SessionState state = SessionState.create(Path.of("/tmp/original"));
        Path newCwd = Path.of("/tmp/changed");

        state.setCwd(newCwd);

        assertThat(state.cwd()).isEqualTo(newCwd);
        assertThat(state.originalCwd()).isEqualTo(Path.of("/tmp/original"));
    }

    @Test
    void testProjectRoot() {
        SessionState state = SessionState.create(Path.of("/tmp/test"));
        Path root = Path.of("/projects/myapp");

        state.setProjectRoot(root);

        assertThat(state.projectRoot()).isEqualTo(root);
    }

    @Test
    void testRecordAPIDuration() {
        SessionState state = SessionState.create(Path.of("/tmp/test"));

        state.recordAPIDuration(100);
        state.recordAPIDuration(200);

        assertThat(state.totalAPIDurationMs()).isEqualTo(300);
    }

    @Test
    void testRecordToolDuration() {
        SessionState state = SessionState.create(Path.of("/tmp/test"));

        state.recordToolDuration(50);
        state.recordToolDuration(75);

        assertThat(state.totalToolDurationMs()).isEqualTo(125);
    }

    @Test
    void testInteractiveFlag() {
        SessionState state = SessionState.create(Path.of("/tmp/test"));
        assertThat(state.isInteractive()).isTrue();

        state.setInteractive(false);
        assertThat(state.isInteractive()).isFalse();
    }

    @Test
    void testThreadLocalIsolation() throws Exception {
        Path cwd1 = Path.of("/tmp/thread1");
        Path cwd2 = Path.of("/tmp/thread2");

        SessionState state1 = SessionState.create(cwd1);

        AtomicReference<SessionState> otherThreadState = new AtomicReference<>();
        AtomicReference<SessionState> otherThreadCurrent = new AtomicReference<>();
        CountDownLatch latch = new CountDownLatch(1);

        Thread t = new Thread(() -> {
            SessionState state2 = SessionState.create(cwd2);
            otherThreadState.set(state2);
            otherThreadCurrent.set(SessionState.current());
            SessionState.clearCurrent();
            latch.countDown();
        });
        t.start();
        latch.await();

        // This thread's state should be unchanged
        assertThat(SessionState.current()).isSameAs(state1);
        assertThat(SessionState.current().cwd()).isEqualTo(cwd1);

        // Other thread had its own state
        assertThat(otherThreadState.get().cwd()).isEqualTo(cwd2);
        assertThat(otherThreadCurrent.get()).isSameAs(otherThreadState.get());
    }

    @Test
    void testClearCurrent() {
        SessionState.create(Path.of("/tmp/test"));
        assertThat(SessionState.current()).isNotNull();

        SessionState.clearCurrent();
        assertThat(SessionState.current()).isNull();
    }
}
