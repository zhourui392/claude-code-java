package com.claudecode.session.state;

import com.claudecode.core.message.Message;
import com.claudecode.core.session.SessionId;
import com.claudecode.session.cost.CostTracker;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Mutable session state with ThreadLocal support.
 * Contains session ID, working directory, project root, timing, cost tracking, and flags.
 */
public class SessionState {
    private static final ThreadLocal<SessionState> CURRENT = new ThreadLocal<>();

    private final SessionId sessionId;
    private volatile Path cwd;
    private final Path originalCwd;
    private volatile Path projectRoot;
    private final Instant startTime;

    // Cost tracking
    private final CostTracker costTracker;

    // Duration tracking
    private final AtomicLong totalAPIDurationMs = new AtomicLong();
    private final AtomicLong totalToolDurationMs = new AtomicLong();

    // API state
    private volatile Object lastAPIRequest;
    private volatile List<Message> lastAPIRequestMessages;

    // Session flags
    private volatile boolean interactive = true;

    private SessionState(SessionId sessionId, Path cwd, Path projectRoot, Instant startTime) {
        this.sessionId = Objects.requireNonNull(sessionId, "sessionId must not be null");
        this.cwd = Objects.requireNonNull(cwd, "cwd must not be null");
        this.originalCwd = cwd;
        this.projectRoot = projectRoot;
        this.startTime = Objects.requireNonNull(startTime, "startTime must not be null");
        this.costTracker = new CostTracker();
    }

    public static SessionState current() {
        return CURRENT.get();
    }

    public static void setCurrent(SessionState state) {
        CURRENT.set(state);
    }

    public static void clearCurrent() {
        CURRENT.remove();
    }

    /**
     * Create a new session.
     */
    public static SessionState create(Path cwd) {
        var state = new SessionState(SessionId.generate(), cwd, cwd, Instant.now());
        setCurrent(state);
        return state;
    }

    /**
     * Resume an existing session.
     */
    public static SessionState resume(SessionId sessionId, Path cwd) {
        var state = new SessionState(sessionId, cwd, cwd, Instant.now());
        setCurrent(state);
        return state;
    }

    public SessionId sessionId() {
        return sessionId;
    }

    public Path cwd() {
        return cwd;
    }

    public void setCwd(Path cwd) {
        this.cwd = Objects.requireNonNull(cwd);
    }

    public Path originalCwd() {
        return originalCwd;
    }

    public Path projectRoot() {
        return projectRoot;
    }

    public void setProjectRoot(Path root) {
        this.projectRoot = root;
    }

    public Instant startTime() {
        return startTime;
    }

    public CostTracker costTracker() {
        return costTracker;
    }

    public boolean isInteractive() {
        return interactive;
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
    }

    public void recordAPIDuration(long ms) {
        totalAPIDurationMs.addAndGet(ms);
    }

    public void recordToolDuration(long ms) {
        totalToolDurationMs.addAndGet(ms);
    }

    public long totalAPIDurationMs() {
        return totalAPIDurationMs.get();
    }

    public long totalToolDurationMs() {
        return totalToolDurationMs.get();
    }

    public Object lastAPIRequest() {
        return lastAPIRequest;
    }

    public void setLastAPIRequest(Object request) {
        this.lastAPIRequest = request;
    }

    public List<Message> lastAPIRequestMessages() {
        return lastAPIRequestMessages;
    }

    public void setLastAPIRequestMessages(List<Message> messages) {
        this.lastAPIRequestMessages = messages;
    }
}
