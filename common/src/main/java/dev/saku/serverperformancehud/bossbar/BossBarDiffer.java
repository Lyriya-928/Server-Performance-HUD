package dev.saku.serverperformancehud.bossbar;

import dev.saku.serverperformancehud.config.BarColor;

import java.util.Objects;

/**
 * Tracks the last state pushed to one vanilla boss bar and computes the minimal update set.
 *
 * <p>This keeps the manager from re-sending a boss bar packet every tick: an unchanged value
 * produces {@link #NONE}, a missing bar produces {@link #ADD}, and style changes are only sent
 * when the color actually changes.</p>
 */
public final class BossBarDiffer {
    public static final int NONE = 0;
    public static final int ADD = 1;
    public static final int TITLE = 2;
    public static final int PROGRESS = 4;
    public static final int STYLE = 8;

    private boolean attached;
    private String title = "";
    private float progress;
    private BarColor color = BarColor.GREEN;

    public int diff(String newTitle, float newProgress, BarColor newColor) {
        if (!attached) return ADD;
        int mask = NONE;
        if (!Objects.equals(title, newTitle)) mask |= TITLE;
        if (Math.abs(progress - newProgress) > 0.0001f) mask |= PROGRESS;
        if (color != newColor) mask |= STYLE;
        return mask;
    }

    public void applied(String newTitle, float newProgress, BarColor newColor) {
        this.title = newTitle == null ? "" : newTitle;
        this.progress = newProgress;
        this.color = newColor;
        this.attached = true;
    }

    public void detached() {
        this.attached = false;
        this.title = "";
        this.progress = 0f;
    }

    public void reset() {
        this.attached = false;
        this.title = "";
        this.progress = 0f;
        this.color = BarColor.GREEN;
    }

    public boolean attached() { return attached; }

    public String title() { return title; }

    public float progress() { return progress; }

    public BarColor color() { return color; }
}
