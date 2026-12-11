package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudPosition;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HudLayoutTest {
    @Test
    void anchorsStackIndependently() {
        List<HudLayout.Request> requests = List.of(
                new HudLayout.Request(0, HudPosition.TOP_LEFT, 1.0, 0, 0, 100, 10),
                new HudLayout.Request(1, HudPosition.TOP_LEFT, 1.0, 0, 0, 100, 20),
                new HudLayout.Request(2, HudPosition.TOP_RIGHT, 1.0, 0, 0, 100, 10));

        HudLayout.Placement[] placements = HudLayout.place(400, 300, requests, 0, 6);

        // Top base = 12 (vanilla start) + 6 (spacing).
        assertEquals(18, placements[0].y());
        assertEquals(34, placements[1].y());
        // The right anchor is not pushed down by the left stack.
        assertEquals(18, placements[2].y());
        assertEquals(8, placements[0].x());
        assertEquals(400 - 100 - 8, placements[2].x());
    }

    @Test
    void bottomAnchorsStackUpward() {
        List<HudLayout.Request> requests = List.of(
                new HudLayout.Request(0, HudPosition.BOTTOM_LEFT, 1.0, 0, 0, 100, 10),
                new HudLayout.Request(1, HudPosition.BOTTOM_LEFT, 1.0, 0, 0, 100, 10));

        HudLayout.Placement[] placements = HudLayout.place(400, 300, requests, 0, 6);

        assertEquals(300 - 8 - 10, placements[0].y());
        assertEquals(300 - 8 - 10 - 6 - 10, placements[1].y());
    }

    @Test
    void vanillaBossBarsPushTopRowsDown() {
        List<HudLayout.Request> requests = List.of(
                new HudLayout.Request(0, HudPosition.TOP_CENTER, 1.0, 0, 0, 182, 10));

        HudLayout.Placement single = HudLayout.place(400, 300, requests, 1, 6)[0];
        HudLayout.Placement triple = HudLayout.place(400, 300, requests, 3, 6)[0];

        assertEquals(12 + 19 + 6, single.y());
        assertEquals(12 + 3 * 19 + 6, triple.y());
    }

    @Test
    void scaleAffectsAnchoringAndSize() {
        List<HudLayout.Request> requests = List.of(
                new HudLayout.Request(0, HudPosition.TOP_CENTER, 2.0, 0, 0, 100, 10));

        HudLayout.Placement placement = HudLayout.place(400, 300, requests, 0, 6)[0];

        assertEquals(200, placement.width());
        assertEquals(20, placement.height());
        assertEquals((400 - 200) / 2, placement.x());
    }

    @Test
    void globalAndSlotOffsetsAreApplied() {
        List<HudLayout.Request> requests = List.of(
                new HudLayout.Request(0, HudPosition.TOP_LEFT, 1.0, 5, 7, 100, 10));

        HudLayout.Placement placement = HudLayout.place(400, 300, requests, 0, 6, 10, 20)[0];

        assertEquals(8 + 10 + 5, placement.x());
        assertEquals(12 + 6 + 20 + 7, placement.y());
    }
}
