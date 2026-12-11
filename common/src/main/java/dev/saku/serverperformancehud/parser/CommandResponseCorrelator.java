package dev.saku.serverperformancehud.parser;

/**
 * Attributes incoming system chat lines to the current polling request, a recent late
 * response, or an unrelated/manual message.
 *
 * <p>Minecraft system chat carries no request id, so attribution combines an explicit
 * session id with the request window and a short grace period. Anything outside that
 * window is treated as manual output and is never hidden from the user.</p>
 */
public final class CommandResponseCorrelator {
    public enum Attribution { CURRENT, LATE, MANUAL }

    private CommandSession current;
    private CommandSession late;
    private long lateUntil;
    private long graceMillis;

    public CommandSession start(long now, long timeoutMillis, long graceMillis) {
        this.current = new CommandSession(now, now + Math.max(1L, timeoutMillis));
        this.late = null;
        this.lateUntil = 0;
        this.graceMillis = Math.max(0L, graceMillis);
        return current;
    }

    /** Moves an expired request into the late window and reports whether it expired now. */
    public boolean expire(long now) {
        if (current == null || !current.isExpired(now)) return false;
        late = current;
        lateUntil = current.deadlineTime() + graceMillis;
        current = null;
        return true;
    }

    public Attribution attribute(long receivedAt) {
        if (current != null) {
            if (current.accepts(receivedAt)) return Attribution.CURRENT;
            if (current.isExpired(receivedAt)) {
                late = current;
                lateUntil = current.deadlineTime() + graceMillis;
                current = null;
                return receivedAt <= lateUntil ? Attribution.LATE : Attribution.MANUAL;
            }
        }
        if (late != null && receivedAt <= lateUntil) return Attribution.LATE;
        return Attribution.MANUAL;
    }

    public void complete() {
        current = null;
        late = null;
        lateUntil = 0;
    }

    public void clear() {
        complete();
        graceMillis = 0;
    }

    public boolean hasActiveSession() { return current != null; }

    public long activeSessionId() { return current == null ? -1 : current.sessionId(); }
}
