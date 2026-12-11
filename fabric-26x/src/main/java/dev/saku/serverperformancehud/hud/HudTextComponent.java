package dev.saku.serverperformancehud.hud;

import net.minecraft.network.chat.Component;

/**
 * One cached label/value pair. Both components are already styled; the renderer only needs
 * the integer colors for {@code drawString} and the shadow flag.
 */
public record HudTextComponent(Component label, Component value, int labelColor, int valueColor, boolean shadow) { }
