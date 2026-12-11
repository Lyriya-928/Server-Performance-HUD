package dev.saku.serverperformancehud.hud;

import dev.saku.serverperformancehud.config.HudPosition;

import java.util.List;

/**
 * Pure HUD placement math.
 *
 * <p>Each anchor (left / center / right, top / bottom) owns an independent stack, so a tall
 * left-side HUD no longer pushes a right-side HUD down. Vanilla boss bars are avoided by
 * shifting the top row down by their measured height.</p>
 */
public final class HudLayout {
    public static final int SCREEN_EDGE = 8;
    public static final int VANILLA_BAR_START = 12;
    public static final int VANILLA_BAR_STEP = 19;

    private HudLayout() { }

    public record Request(int index, HudPosition position, double scale,
                          int xOffset, int yOffset, int contentWidth, int contentHeight) { }

    public record Placement(int x, int y, int width, int height) { }

    public static Placement[] place(int screenWidth, int screenHeight, List<Request> requests,
                                    int vanillaBossBarCount, int spacing) {
        return place(screenWidth, screenHeight, requests, vanillaBossBarCount, spacing, 0, 0);
    }

    public static Placement[] place(int screenWidth, int screenHeight, List<Request> requests,
                                    int vanillaBossBarCount, int spacing,
                                    int globalXOffset, int globalYOffset) {
        int gap = Math.max(0, spacing);
        int bars = Math.max(0, vanillaBossBarCount);
        int topBase = VANILLA_BAR_START + bars * VANILLA_BAR_STEP + gap + globalYOffset;
        int bottomBase = screenHeight - SCREEN_EDGE - globalYOffset;

        int[] topUsed = new int[3];
        int[] bottomUsed = new int[3];
        Placement[] placements = new Placement[requests.size()];

        for (int i = 0; i < requests.size(); i++) {
            Request request = requests.get(i);
            int anchor = anchorIndex(request.position());
            int width = Math.max(1, (int) Math.round(request.contentWidth() * request.scale()));
            int height = Math.max(1, (int) Math.round(request.contentHeight() * request.scale()));
            int x = switch (anchor) {
                case 0 -> SCREEN_EDGE + globalXOffset + request.xOffset();
                case 2 -> screenWidth - width - SCREEN_EDGE + globalXOffset + request.xOffset();
                default -> (screenWidth - width) / 2 + globalXOffset + request.xOffset();
            };
            int y;
            if (request.position().isBottom()) {
                bottomUsed[anchor] += height;
                y = bottomBase - bottomUsed[anchor] + globalYOffset + request.yOffset();
                bottomUsed[anchor] += gap;
            } else {
                y = topBase + topUsed[anchor] + request.yOffset();
                topUsed[anchor] += height + gap;
            }
            placements[request.index()] = new Placement(x, y, width, height);
        }
        return placements;
    }

    private static int anchorIndex(HudPosition position) {
        return switch (position) {
            case TOP_LEFT, BOTTOM_LEFT -> 0;
            case TOP_RIGHT, BOTTOM_RIGHT -> 2;
            default -> 1;
        };
    }
}
