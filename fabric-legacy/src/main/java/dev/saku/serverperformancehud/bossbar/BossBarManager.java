package dev.saku.serverperformancehud.bossbar;

import dev.saku.serverperformancehud.config.BarColor;
import dev.saku.serverperformancehud.config.HudConfig;
import dev.saku.serverperformancehud.config.HudMode;
import dev.saku.serverperformancehud.config.HudSlotConfig;
import dev.saku.serverperformancehud.hud.BossBarStyleRenderer;
import dev.saku.serverperformancehud.hud.HudSlotView;
import dev.saku.serverperformancehud.hud.PerformanceStatusCalculator;
import dev.saku.serverperformancehud.mixin.BossHealthOverlayAccessor;
import dev.saku.serverperformancehud.platform.ClientCompat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.BossHealthOverlay;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.world.BossEvent;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;

/**
 * Drives real client-side vanilla boss bars through {@link BossHealthOverlay}.
 *
 * <p>No packet is sent to the server: a local {@link LerpingBossEvent} is registered via the
 * same overlay the vanilla HUD renders. Updates are diffed, so an unchanged tick sends no
 * packet and a bar is never recreated between ticks.</p>
 */
public final class BossBarManager {
    private static final int SLOTS = 5;
    private final Minecraft minecraft;
    private final BossBarDiffer[] differs = new BossBarDiffer[SLOTS];
    private final LerpingBossEvent[] templates = new LerpingBossEvent[SLOTS];

    public BossBarManager(Minecraft minecraft) {
        this.minecraft = minecraft;
        for (int i = 0; i < SLOTS; i++) {
            differs[i] = new BossBarDiffer();
            templates[i] = new LerpingBossEvent(id(i), Component.empty(), 0.0f,
                    BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.PROGRESS,
                    false, false, false);
        }
    }

    public static UUID id(int slot) {
        return UUID.nameUUIDFromBytes(("server-performance-hud:bossbar:" + slot).getBytes(StandardCharsets.UTF_8));
    }

    public void sync(HudConfig config, HudSlotView[] views) {
        BossHealthOverlay overlay = ClientCompat.bossOverlay(minecraft);
        if (overlay == null) return;
        Map<UUID, LerpingBossEvent> events = events(overlay);
        for (int i = 0; i < SLOTS; i++) {
            HudSlotView view = views != null && i < views.length ? views[i] : null;
            boolean show = config.enabled && config.displayMode == HudMode.BOSSBAR
                    && view != null && !view.isEmpty() && view.slot().enabled;
            if (!show) {
                remove(overlay, events, i);
                continue;
            }
            if (events != null && !events.containsKey(id(i))) {
                differs[i].detached();
            }
            HudSlotConfig slot = view.slot();
            BarColor color = BossBarStyleRenderer.resolveColor(view.content().status(), slot.bar);
            float progress = (float) Math.max(0.0, Math.min(1.0, view.content().progress()));
            String title = view.bossBarTitle().getString();
            int mask = differs[i].diff(title, progress, color);
            if (mask == BossBarDiffer.NONE) continue;

            LerpingBossEvent template = templates[i];
            template.setName(view.bossBarTitle());
            template.setProgress(progress);
            template.setColor(BossBarStyleRenderer.toMinecraft(color));
            template.setOverlay(BossEvent.BossBarOverlay.PROGRESS);

            if (mask == BossBarDiffer.ADD) {
                overlay.update(ClientboundBossEventPacket.createAddPacket(template));
            } else {
                if ((mask & BossBarDiffer.TITLE) != 0) {
                    overlay.update(ClientboundBossEventPacket.createUpdateNamePacket(template));
                }
                if ((mask & BossBarDiffer.PROGRESS) != 0) {
                    overlay.update(ClientboundBossEventPacket.createUpdateProgressPacket(template));
                }
                if ((mask & BossBarDiffer.STYLE) != 0) {
                    overlay.update(ClientboundBossEventPacket.createUpdateStylePacket(template));
                }
            }
            differs[i].applied(title, progress, color);
        }
    }

    public void removeAll() {
        BossHealthOverlay overlay = ClientCompat.bossOverlay(minecraft);
        if (overlay == null) {
            for (BossBarDiffer differ : differs) differ.reset();
            return;
        }
        Map<UUID, LerpingBossEvent> events = events(overlay);
        for (int i = 0; i < SLOTS; i++) {
            remove(overlay, events, i);
        }
    }

    public void invalidate() {
        for (BossBarDiffer differ : differs) differ.reset();
    }

    public int vanillaBarCount() {
        BossHealthOverlay overlay = ClientCompat.bossOverlay(minecraft);
        Map<UUID, LerpingBossEvent> events = events(overlay);
        if (events == null) return 0;
        int ours = 0;
        for (int i = 0; i < SLOTS; i++) {
            if (events.containsKey(id(i))) ours++;
        }
        return Math.max(0, events.size() - ours);
    }

    private void remove(BossHealthOverlay overlay, Map<UUID, LerpingBossEvent> events, int slot) {
        if (events == null || events.containsKey(id(slot)) || differs[slot].attached()) {
            overlay.update(ClientboundBossEventPacket.createRemovePacket(id(slot)));
        }
        differs[slot].reset();
    }

    private static Map<UUID, LerpingBossEvent> events(BossHealthOverlay overlay) {
        if (overlay instanceof BossHealthOverlayAccessor accessor) {
            return accessor.serverPerformanceHud$getEvents();
        }
        return null;
    }
}
