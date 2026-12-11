package dev.saku.serverperformancehud.parser;

import dev.saku.serverperformancehud.metrics.ServerMetrics;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoliaTpsRegionParserTest {
    private static final long NOW = 1_700_000_000_000L;

    @Test
    void parsesOrderIndependentFivePeriodResponse() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        assertInstanceOf(ParseResult.InProgress.class,
                parser.accept(Message.of("Chunks: 1,449 Players: 4 Entities: 2,605", NOW)));
        assertInstanceOf(ParseResult.InProgress.class,
                parser.accept(Message.of("5s: 12.4% util at 9.1 MSPT at 19.8 TPS", NOW)));
        assertInstanceOf(ParseResult.InProgress.class,
                parser.accept(Message.of("15s: 19,9%util at 10,04MSPT at 20.00TPS", NOW)));
        assertInstanceOf(ParseResult.InProgress.class,
                parser.accept(Message.of("1m: 18% util at 11 MSPT at 19.5 TPS", NOW)));
        assertInstanceOf(ParseResult.InProgress.class,
                parser.accept(Message.of("5m: 17% util at 12 MSPT at 19 TPS", NOW)));
        assertInstanceOf(ParseResult.InProgress.class,
                parser.accept(Message.of("15m: 16% util at 13 MSPT at 18.5 TPS", NOW)));

        ParseResult result = parser.accept(Message.of("Region around block [w:'world_nether',-30000009,80,29999751]:", NOW));
        ParseResult.Success success = assertInstanceOf(ParseResult.Success.class, result);
        ServerMetrics metrics = success.metrics();
        assertTrue(metrics.periods().containsKey("15s"));
        assertEquals(10.04, metrics.period("15s").mspt(), 1e-9);
        assertEquals(19.9, metrics.period("15s").utilization(), 1e-9);
        assertEquals(5, metrics.periods().size());
        assertEquals("world_nether", metrics.world());
        assertEquals(-30000009, metrics.x());
        assertEquals(80, metrics.y());
        assertEquals(29999751, metrics.z());
        assertEquals(1449, metrics.chunks());
        assertEquals(4, metrics.players());
        assertEquals(2605, metrics.entities());
        assertEquals(NOW, metrics.timestamp());
    }

    @Test
    void acceptsRegionWithoutKeyAndWhitespaceVariants() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        parser.accept(Message.of("Chunks: 10 Players: 2 Entities: 3", NOW));
        for (String period : new String[]{"5s: 1%util 1MSPT 20TPS", "15s: 2%util 2MSPT 19TPS",
                "1m: 3%util 3MSPT 18TPS", "5m: 4%util 4MSPT 17TPS", "15m: 5%util 5MSPT 16TPS"}) {
            parser.accept(Message.of(period, NOW));
        }
        ParseResult result = parser.accept(Message.of("Region around block [ world_nether , 1 , 64 , 2 ]", NOW));
        ParseResult.Success success = assertInstanceOf(ParseResult.Success.class, result);
        assertEquals("world_nether", success.metrics().world());
        assertEquals(1, success.metrics().x());
    }

    @Test
    void completesWhenPeriodsArePresentButCountersAreMissing() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        for (String period : new String[]{"5s: 1%util 1MSPT 20TPS", "15s: 2%util 2MSPT 19TPS",
                "1m: 3%util 3MSPT 18TPS", "5m: 4%util 4MSPT 17TPS", "15m: 5%util 5MSPT 16TPS"}) {
            parser.accept(Message.of(period, NOW));
        }
        ParseResult result = parser.accept(Message.of("Region around block [w:'world',0,0,0]", NOW));
        ParseResult.Success success = assertInstanceOf(ParseResult.Success.class, result);
        assertNull(success.metrics().chunks());
        assertNotNull(success.metrics().periods());
    }

    @Test
    void keepsPartialDataForTimeoutPublication() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        parser.accept(Message.of("Chunks: 1,449 Players: 4 Entities: 2,605", NOW));
        parser.accept(Message.of("15s: 19.9% util at 10.04 MSPT at 20.00 TPS", NOW));
        assertTrue(parser.hasPartialData());
        ServerMetrics partial = parser.partialMetrics();
        assertNotNull(partial);
        assertEquals(1, partial.periods().size());
        assertNull(partial.world());
        assertInstanceOf(ParseResult.Failure.class, parser.timeout());
        assertFalse(parser.hasPartialData());
    }

    @Test
    void rejectsOutOfRangeNumbers() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        ParseResult result = parser.accept(Message.of("15s: 150% util at 10 MSPT at 20 TPS", NOW));
        ParseResult.Failure failure = assertInstanceOf(ParseResult.Failure.class, result);
        assertEquals(ParseError.INVALID_DATA, failure.error());

        parser = new FoliaTpsRegionParser();
        result = parser.accept(Message.of("15s: 30% util at 10 MSPT at 25 TPS", NOW));
        assertEquals(ParseError.INVALID_DATA, assertInstanceOf(ParseResult.Failure.class, result).error());
    }

    @Test
    void toleratesUnknownFieldsAndUnits() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        parser.accept(Message.of("Chunks: 12 Players: 3 Entities: 40", NOW));
        parser.accept(Message.of("15s: utilization: 12,5% | 9,5 ms/t | ticks/s 19.6 | something: 42", NOW));
        ParseResult result = parser.accept(Message.of("Region around block [w:'world',1,2,3]:", NOW));
        ParseResult.Success success = assertInstanceOf(ParseResult.Success.class, result);
        assertEquals(12.5, success.metrics().period("15s").utilization(), 1e-9);
        assertEquals(9.5, success.metrics().period("15s").mspt(), 1e-9);
        assertEquals(19.6, success.metrics().period("15s").tps(), 1e-9);
    }

    @Test
    void recognizesFailureMessages() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        assertEquals(ParseError.NO_PERMISSION,
                assertInstanceOf(ParseResult.Failure.class, parser.accept(Message.of("You do not have permission to run this command", NOW))).error());
        assertEquals(ParseError.COMMAND_NOT_FOUND,
                assertInstanceOf(ParseResult.Failure.class, parser.accept(Message.of("Unknown command: tps", NOW))).error());
    }

    @Test
    void responseClassifierIsConservative() {
        assertTrue(FoliaTpsRegionParser.looksLikeResponse("Region around block [w:'world',1,64,2]:"));
        assertTrue(FoliaTpsRegionParser.looksLikeResponse("15s: 19,9%util at 10,04MSPT at 20.00TPS"));
        assertTrue(FoliaTpsRegionParser.looksLikeResponse("Chunks: 1,449"));
        assertFalse(FoliaTpsRegionParser.looksLikeResponse("Player chat: my TPS is 20"));
        assertFalse(FoliaTpsRegionParser.looksLikeResponse(null));
    }

    @Test
    void resetClearsCollectedState() {
        FoliaTpsRegionParser parser = new FoliaTpsRegionParser();
        parser.accept(Message.of("Chunks: 5 Players: 1 Entities: 2", NOW));
        parser.reset();
        assertFalse(parser.hasPartialData());
        assertNull(parser.partialMetrics());
    }
}
