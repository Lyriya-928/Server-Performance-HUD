package dev.saku.serverperformancehud.bossbar;

import dev.saku.serverperformancehud.config.BarColor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BossBarDifferTest {
    @Test
    void firstSyncAddsAndSecondSyncIsNoOp() {
        BossBarDiffer differ = new BossBarDiffer();
        assertEquals(BossBarDiffer.ADD, differ.diff("TPS: 20", 1.0f, BarColor.GREEN));
        differ.applied("TPS: 20", 1.0f, BarColor.GREEN);
        assertTrue(differ.attached());
        assertEquals(BossBarDiffer.NONE, differ.diff("TPS: 20", 1.0f, BarColor.GREEN));
    }

    @Test
    void reportsMinimalUpdateSet() {
        BossBarDiffer differ = new BossBarDiffer();
        differ.applied("TPS: 20", 1.0f, BarColor.GREEN);

        assertEquals(BossBarDiffer.TITLE, differ.diff("TPS: 19", 1.0f, BarColor.GREEN));
        assertEquals(BossBarDiffer.PROGRESS, differ.diff("TPS: 20", 0.5f, BarColor.GREEN));
        assertEquals(BossBarDiffer.STYLE, differ.diff("TPS: 20", 1.0f, BarColor.RED));
        assertEquals(BossBarDiffer.TITLE | BossBarDiffer.PROGRESS | BossBarDiffer.STYLE,
                differ.diff("TPS: 19", 0.5f, BarColor.RED));
    }

    @Test
    void detachedBarIsReAdded() {
        BossBarDiffer differ = new BossBarDiffer();
        differ.applied("TPS: 20", 1.0f, BarColor.GREEN);
        differ.detached();
        assertFalse(differ.attached());
        assertEquals(BossBarDiffer.ADD, differ.diff("TPS: 20", 1.0f, BarColor.GREEN));
    }
}
