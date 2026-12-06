package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public class Hud {
    public static int y = 4;

    public static void reset() { y = 4; }

    public static void line(DrawContext ctx, MinecraftClient mc, String text, int color) {
        ctx.drawText(mc.textRenderer, text, 4, y, color, true);
        y += 11;
    }
}
