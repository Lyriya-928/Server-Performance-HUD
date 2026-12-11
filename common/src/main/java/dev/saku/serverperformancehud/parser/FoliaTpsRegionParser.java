package dev.saku.serverperformancehud.parser;

import dev.saku.serverperformancehud.metrics.DataSource;
import dev.saku.serverperformancehud.metrics.PeriodMetrics;
import dev.saku.serverperformancehud.metrics.ServerMetrics;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Order-independent parser for the human-readable Folia {@code /tps region} response.
 *
 * <p>The parser tolerates field reordering, missing optional counters, comma decimals and
 * thousands separators. Values outside the sane range are rejected as {@code INVALID_DATA}
 * instead of being clamped silently. Parsing never throws; a malformed response can at worst
 * time out.</p>
 */
public final class FoliaTpsRegionParser implements CommandParser {
    private static final Pattern REGION = Pattern.compile(
            "(?i)\\[\\s*(?:(?:w|world)\\s*:\\s*)?[\"']?([^,'\"\\]]+?)[\"']?\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*,\\s*(-?\\d+)\\s*\\]");
    private static final Pattern PERIOD = Pattern.compile("(?i)\\b(\\d+(?:\\.\\d+)?[smh])\\s*:");
    private static final Pattern UTIL_PERCENT = Pattern.compile("(?i)([-+]?\\d+(?:[.,]\\d+)?)\\s*%\\s*util(?:ization)?");
    private static final Pattern UTIL_LABEL = Pattern.compile("(?i)util(?:ization)?\\s*[:=]?\\s*([-+]?\\d+(?:[.,]\\d+)?)\\s*%");
    private static final Pattern MSPT = Pattern.compile("(?i)([-+]?\\d+(?:[.,]\\d+)?)\\s*(?:mspt|ms/t|ms/tick|ms per tick)");
    private static final Pattern TPS = Pattern.compile("(?i)([-+]?\\d+(?:[.,]\\d+)?)\\s*(?:tps|ticks/s|ticks per second)");
    private static final Pattern TPS_LABEL = Pattern.compile("(?i)(?:tps|ticks/s|ticks per second)\\s*[:=]?\\s*([-+]?\\d+(?:[.,]\\d+)?)");
    private static final Pattern CHUNKS = Pattern.compile("(?i)\\bchunks?\\s*[:=]\\s*([\\d][\\d,.]*)");
    private static final Pattern PLAYERS = Pattern.compile("(?i)\\bplayers?\\s*[:=]\\s*([\\d][\\d,.]*)");
    private static final Pattern ENTITIES = Pattern.compile("(?i)\\bentities\\s*[:=]\\s*([\\d][\\d,.]*)");
    private static final Pattern RESPONSE_MARKER = Pattern.compile(
            "(?i)(?:region\\s+around\\s+block\\s*\\[|\\b\\d+(?:\\.\\d+)?[smh]\\s*:\\s*.*\\b(?:util|mspt|tps)\\b|"
                    + "\\b(?:chunks?|players?|entities)\\s*:"
                    + "|\\b(?:unknown\\s+command|command\\s+not\\s+found|no\\s+permission|do\\s+not\\s+have\\s+permission|not\\s+allowed)\\b)");

    private ParserState state = ParserState.IDLE;
    private String world;
    private int x, y, z;
    private final Map<String, PeriodMetrics> periods = new LinkedHashMap<>();
    private Integer chunks, players, entities;
    private long lastReceivedAt;

    @Override
    public ParseResult accept(Message message) {
        if (state == ParserState.COMPLETE) return new ParseResult.InProgress();
        if (state == ParserState.IDLE) state = ParserState.COLLECTING;
        String line = message.normalized();
        String lower = line.toLowerCase(Locale.ROOT);
        if (lower.contains("no permission") || lower.contains("do not have permission")
                || lower.contains("not allowed") || lower.contains("permission denied")) {
            return fail(ParseError.NO_PERMISSION);
        }
        if (lower.contains("unknown command") || lower.contains("command not found")
                || lower.contains("unknown or incomplete command")) {
            return fail(ParseError.COMMAND_NOT_FOUND);
        }
        lastReceivedAt = message.receivedAt();
        try {
            Matcher regionMatcher = REGION.matcher(line);
            if (regionMatcher.find()) {
                world = regionMatcher.group(1).trim();
                x = Integer.parseInt(regionMatcher.group(2));
                y = Integer.parseInt(regionMatcher.group(3));
                z = Integer.parseInt(regionMatcher.group(4));
            }

            Matcher periodMatcher = PERIOD.matcher(line);
            if (periodMatcher.find()) {
                String name = periodMatcher.group(1).toLowerCase(Locale.ROOT);
                Double utilization = number(UTIL_PERCENT, line);
                if (utilization == null) utilization = number(UTIL_LABEL, line);
                Double mspt = number(MSPT, line);
                Double tps = number(TPS, line);
                if (tps == null) tps = number(TPS_LABEL, line);
                if ((utilization != null && !valid(utilization, 0, 100))
                        || (mspt != null && !valid(mspt, 0, 1_000_000))
                        || (tps != null && !valid(tps, 0, 20.01))) {
                    return fail(ParseError.INVALID_DATA);
                }
                if (utilization != null || mspt != null || tps != null) {
                    periods.put(name, new PeriodMetrics(utilization, mspt, tps));
                }
            }

            chunks = updateCount(CHUNKS, line, chunks);
            players = updateCount(PLAYERS, line, players);
            entities = updateCount(ENTITIES, line, entities);
        } catch (NumberFormatException error) {
            return fail(ParseError.INVALID_DATA);
        }

        boolean allPeriods = periods.size() >= 5;
        boolean countsComplete = chunks != null && players != null && entities != null;
        if (world != null && !periods.isEmpty() && (allPeriods || countsComplete)) {
            state = ParserState.COMPLETE;
            return new ParseResult.Success(build());
        }
        return new ParseResult.InProgress();
    }

    public ParseResult timeout() {
        reset();
        return new ParseResult.Failure(ParseError.TIMEOUT);
    }

    public ServerMetrics partialMetrics() {
        if (!hasPartialData()) return null;
        return build();
    }

    public boolean hasPartialData() {
        return world != null || !periods.isEmpty() || chunks != null || players != null || entities != null;
    }

    public ParserState state() { return state; }

    /** Conservative classifier used before cancelling a system chat packet. */
    public static boolean looksLikeResponse(String raw) {
        return raw != null && RESPONSE_MARKER.matcher(TextNormalizer.normalize(raw)).find();
    }

    @Override
    public void reset() {
        state = ParserState.RESET;
        world = null;
        x = 0;
        y = 0;
        z = 0;
        periods.clear();
        chunks = null;
        players = null;
        entities = null;
        state = ParserState.IDLE;
    }

    private ServerMetrics build() {
        return new ServerMetrics(DataSource.COMMAND, world, x, y, z,
                new LinkedHashMap<>(periods), chunks, players, entities,
                lastReceivedAt == 0 ? System.currentTimeMillis() : lastReceivedAt);
    }

    private ParseResult.Failure fail(ParseError error) {
        reset();
        return new ParseResult.Failure(error);
    }

    private static Double number(Pattern pattern, String value) {
        Matcher matcher = pattern.matcher(value);
        if (!matcher.find()) return null;
        return Double.parseDouble(matcher.group(1).replace(',', '.'));
    }

    private static boolean valid(double value, double min, double max) {
        return Double.isFinite(value) && value >= min && value <= max;
    }

    private static int count(String value) {
        return Integer.parseInt(value.replace(",", "").replace(".", ""));
    }

    private static Integer updateCount(Pattern pattern, String line, Integer previous) {
        Matcher matcher = pattern.matcher(line);
        if (matcher.find()) return count(matcher.group(1));
        return previous;
    }
}
