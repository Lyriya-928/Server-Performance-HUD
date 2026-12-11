package dev.saku.serverperformancehud.command;

import dev.saku.serverperformancehud.metrics.MetricsProvider;
import dev.saku.serverperformancehud.metrics.MetricsStore;
import dev.saku.serverperformancehud.metrics.ServerMetrics;
import dev.saku.serverperformancehud.parser.CommandResponseCorrelator;
import dev.saku.serverperformancehud.parser.FoliaTpsRegionParser;
import dev.saku.serverperformancehud.parser.Message;
import dev.saku.serverperformancehud.parser.ParseError;
import dev.saku.serverperformancehud.parser.ParseResult;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Polls a configurable server command and correlates the multi-line response with one request
 * session. Timed-out requests enter a short late window so a delayed answer is hidden instead
 * of being mistaken for server chat; anything outside the window is treated as manual output.
 */
public final class CommandMetricsProvider implements MetricsProvider {
    public static final int DEFAULT_INTERVAL_SECONDS = 5;
    public static final int DEFAULT_TIMEOUT_SECONDS = 3;
    private static final long LATE_GRACE_MILLIS = 1_500L;

    private final Minecraft minecraft;
    private final MetricsStore store;
    private final FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
    private final CommandResponseCorrelator correlator = new CommandResponseCorrelator();

    private String command = "/tps region";
    private int intervalSeconds = DEFAULT_INTERVAL_SECONDS;
    private int timeoutSeconds = DEFAULT_TIMEOUT_SECONDS;
    private long nextRequestTick;
    private long currentTick;
    private boolean running;
    private boolean probeOnly;
    private Consumer<Boolean> probeResult;

    public CommandMetricsProvider(Minecraft minecraft, MetricsStore store) {
        this.minecraft = minecraft;
        this.store = store;
    }

    public void configure(String command, int intervalSeconds, int timeoutSeconds) {
        this.command = command == null || command.isBlank() ? "/tps region" : command;
        if (!this.command.startsWith("/")) this.command = "/" + this.command;
        this.intervalSeconds = Math.max(1, intervalSeconds);
        this.timeoutSeconds = Math.max(1, timeoutSeconds);
    }

    public synchronized void tick(long clientTick) {
        currentTick = clientTick;
        if (!running || minecraft.player == null) return;
        long now = System.currentTimeMillis();
        if (correlator.expire(now)) {
            failCurrent(ParseError.TIMEOUT);
            return;
        }
        if (!probeOnly && !correlator.hasActiveSession() && clientTick >= nextRequestTick) {
            request(clientTick, true);
        }
    }

    public synchronized void testCommand() {
        if (minecraft.player == null) return;
        if (correlator.hasActiveSession()) return;
        // Deliberately does not set running: a one-off diagnostic must not start polling.
        request(currentTick, false);
    }

    /** Sends one isolated capability probe and never schedules normal polling. */
    public synchronized void probe(Consumer<Boolean> result) {
        if (minecraft.player == null) return;
        if (correlator.hasActiveSession() || probeOnly) return;
        running = true;
        probeOnly = true;
        probeResult = result;
        request(currentTick, false);
    }

    private void request(long clientTick, boolean scheduleNext) {
        parser.reset();
        long now = System.currentTimeMillis();
        correlator.start(now, timeoutSeconds * 1000L, LATE_GRACE_MILLIS);
        if (scheduleNext) nextRequestTick = clientTick + intervalTicks();
        store.waiting("requesting");
        String value = command.startsWith("/") ? command.substring(1) : command;
        if (minecraft.player != null && minecraft.player.connection != null) {
            minecraft.player.connection.sendCommand(value);
        }
    }

    /**
     * Accepts a likely automated response and reports whether the chat line should be hidden.
     * Manual commands are never hidden because no active session owns their messages.
     */
    public synchronized boolean acceptSystemMessage(String raw, long receivedAt) {
        if ((!running && !correlator.hasActiveSession()) || !FoliaTpsRegionParser.looksLikeResponse(raw)) return false;
        CommandResponseCorrelator.Attribution attribution = correlator.attribute(receivedAt);
        if (attribution == CommandResponseCorrelator.Attribution.MANUAL) return false;
        if (attribution == CommandResponseCorrelator.Attribution.LATE) {
            // A delayed answer for an already timed-out request: hide it, but never publish it.
            store.error("late-response");
            return true;
        }
        ParseResult result = parser.accept(Message.of(raw, receivedAt));
        if (result instanceof ParseResult.Success success) {
            store.publish(success.metrics());
            correlator.complete();
            nextRequestTick = currentTick + intervalTicks();
            finishProbe(true);
        } else if (result instanceof ParseResult.Failure failure) {
            correlator.complete();
            store.error(failure.error().name().toLowerCase(Locale.ROOT));
            nextRequestTick = currentTick + intervalTicks();
            finishProbe(false);
        }
        return true;
    }

    private void failCurrent(ParseError error) {
        ServerMetrics partial = parser.partialMetrics();
        parser.timeout();
        if (partial != null && partial.hasPeriodData()) {
            // Keep usable partial data but make the imperfect state explicit.
            store.publish(partial);
            store.error("incomplete-" + error.name().toLowerCase(Locale.ROOT));
        } else {
            store.error(error.name().toLowerCase(Locale.ROOT));
        }
        correlator.complete();
        nextRequestTick = currentTick + intervalTicks();
        finishProbe(false);
    }

    private void finishProbe(boolean success) {
        if (!probeOnly) return;
        probeOnly = false;
        Consumer<Boolean> callback = probeResult;
        probeResult = null;
        if (callback != null) callback.accept(success);
    }

    private long intervalTicks() { return intervalSeconds * 20L; }

    @Override
    public synchronized void start() {
        running = true;
        nextRequestTick = 0;
    }

    @Override
    public synchronized void stop() {
        running = false;
        correlator.clear();
        parser.reset();
        probeOnly = false;
        probeResult = null;
        nextRequestTick = 0;
    }

    @Override
    public Optional<ServerMetrics> getLatestMetrics() {
        return store.latest();
    }

    public boolean isRunning() { return running; }

    public boolean isProbing() { return probeOnly; }
}
