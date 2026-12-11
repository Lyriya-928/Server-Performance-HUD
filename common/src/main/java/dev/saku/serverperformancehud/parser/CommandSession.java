package dev.saku.serverperformancehud.parser;

import java.util.concurrent.atomic.AtomicLong;

/** One command request/response window. Identity is explicit rather than inferred from time alone. */
public final class CommandSession {
    private static final AtomicLong IDS = new AtomicLong();

    private final long sessionId;
    private final long startTime;
    private final long deadlineTime;

    public CommandSession(long startTime, long deadlineTime) {
        this.sessionId = IDS.incrementAndGet();
        this.startTime = startTime;
        this.deadlineTime = deadlineTime;
    }

    public long sessionId() { return sessionId; }

    public long startTime() { return startTime; }

    public long deadlineTime() { return deadlineTime; }

    public boolean accepts(long receivedAt) {
        return receivedAt >= startTime && receivedAt <= deadlineTime;
    }

    public boolean isExpired(long now) {
        return now > deadlineTime;
    }
}
