package dev.saku.serverperformancehud.metrics;

import java.util.Optional;

/**
 * Thread-safe holder for the newest metrics snapshot and its lifecycle state.
 *
 * <p>Each mutation bumps {@link #revision()} so renderers can rebuild formatted content only
 * when data actually changed instead of every frame.</p>
 */
public final class MetricsStore {
    private ServerMetrics latest;
    private MetricsState state = MetricsState.DISCONNECTED;
    private String detail = "";
    private long revision;
    private long staleAfterMillis = 12_000;

    public synchronized Optional<ServerMetrics> latest() {
        return Optional.ofNullable(latest);
    }

    public synchronized ServerMetrics latestOrNull() {
        return latest;
    }

    public synchronized void publish(ServerMetrics metrics) {
        this.latest = metrics;
        this.state = MetricsState.CONNECTED;
        this.detail = "";
        this.revision++;
    }

    /** Marks "waiting for the first sample" without discarding an existing fresh snapshot. */
    public synchronized void waiting(String detail) {
        if (latest == null) {
            this.state = MetricsState.WAITING;
            this.detail = detail == null ? "" : detail;
            this.revision++;
        }
    }

    public synchronized void error(String detail) {
        this.state = MetricsState.ERROR;
        this.detail = detail == null ? "" : detail;
        this.revision++;
    }

    public synchronized void stale(String detail) {
        this.state = MetricsState.STALE;
        this.detail = detail == null ? "" : detail;
        this.revision++;
    }

    public synchronized void disconnect() {
        this.latest = null;
        this.state = MetricsState.DISCONNECTED;
        this.detail = "";
        this.revision++;
    }

    public synchronized void staleAfterMillis(long value) {
        this.staleAfterMillis = Math.max(1_000L, value);
        this.revision++;
    }

    public synchronized long staleAfterMillis() { return staleAfterMillis; }

    public synchronized long revision() { return revision; }

    public synchronized String detail() { return detail; }

    /** Returns the effective state, promoting CONNECTED data to STALE when it aged out. */
    public synchronized MetricsState state(long nowMillis) {
        if (latest != null && (state == MetricsState.CONNECTED || state == MetricsState.STALE)
                && nowMillis - latest.timestamp() > staleAfterMillis) {
            return MetricsState.STALE;
        }
        return state;
    }

    public synchronized boolean hasData() { return latest != null; }

    public synchronized boolean isStale(long nowMillis) {
        return state(nowMillis) == MetricsState.STALE;
    }

    public synchronized void clear() {
        disconnect();
    }
}
