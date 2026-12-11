package dev.saku.serverperformancehud.parser;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CommandResponseCorrelatorTest {
    @Test
    void attributesWithinWindowAndLateGrace() {
        CommandResponseCorrelator correlator = new CommandResponseCorrelator();
        correlator.start(1_000L, 3_000L, 1_500L);
        assertEquals(CommandResponseCorrelator.Attribution.CURRENT, correlator.attribute(1_100L));
        assertEquals(CommandResponseCorrelator.Attribution.CURRENT, correlator.attribute(4_000L));
        assertEquals(CommandResponseCorrelator.Attribution.LATE, correlator.attribute(4_600L));
        assertEquals(CommandResponseCorrelator.Attribution.MANUAL, correlator.attribute(6_000L));
    }

    @Test
    void expireMovesSessionIntoLateWindow() {
        CommandResponseCorrelator correlator = new CommandResponseCorrelator();
        correlator.start(1_000L, 1_000L, 500L);
        assertEquals(false, correlator.expire(1_500L));
        assertEquals(true, correlator.hasActiveSession());
        assertEquals(true, correlator.expire(2_100L));
        assertEquals(false, correlator.hasActiveSession());
        assertEquals(CommandResponseCorrelator.Attribution.LATE, correlator.attribute(2_400L));
        assertEquals(CommandResponseCorrelator.Attribution.MANUAL, correlator.attribute(2_600L));
    }

    @Test
    void completeClearsAttribution() {
        CommandResponseCorrelator correlator = new CommandResponseCorrelator();
        correlator.start(1_000L, 3_000L, 1_000L);
        correlator.complete();
        assertEquals(CommandResponseCorrelator.Attribution.MANUAL, correlator.attribute(1_500L));
    }

    @Test
    void messagesBeforeTheRequestAreManual() {
        CommandResponseCorrelator correlator = new CommandResponseCorrelator();
        correlator.start(1_000L, 3_000L, 1_000L);
        assertEquals(CommandResponseCorrelator.Attribution.MANUAL, correlator.attribute(900L));
    }
}
