package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class Hud {
    public static int y = 4;

    public static void reset() { y = 4; }

    /** Linia informacji: ciemny zaokraglony panel z paskiem w kolorze motywu. */
    public static void line(DrawContext ctx, MinecraftClient mc, String text, int color) {
        int w = mc.textRenderer.getWidth(text);
        Draw.rect(ctx, 3, y - 1, w + 11, 12, 3, 0xAA0B0016);
        ctx.fill(5, y - 1, w + 12, y, 0x22FFFFFF);
        Draw.rect(ctx, 3, y - 1, 2, 12, 1, Colors.accent(y * 0.006f));
        ctx.drawText(mc.textRenderer, text, 9, y + 1, color, true);
        y += 14;
    }
}
