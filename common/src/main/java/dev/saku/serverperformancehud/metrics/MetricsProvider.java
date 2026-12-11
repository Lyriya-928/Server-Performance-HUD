package dev.saku.serverperformancehud.metrics;

import java.util.Optional;

/** A platform data source that produces {@link ServerMetrics} snapshots. */
public interface MetricsProvider {
    void start();

    void stop();

    Optional<ServerMetrics> getLatestMetrics();
}
