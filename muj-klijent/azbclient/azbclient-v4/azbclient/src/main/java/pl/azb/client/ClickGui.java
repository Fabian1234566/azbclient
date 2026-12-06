package pl.azb.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class ClickGui extends Screen {
    private static final int W = 84, ROW = 14, HEAD = 16, GAP = 4, X0 = 8, Y0 = 24;

    public ClickGui() { super(Text.literal("azbclient")); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0xCC050008);
        ctx.drawText(textRenderer, "azbclient  |  LPM = wlacz  |  PPM = zmien kolor", X0, 8, 0xFFB388FF, true);

        Module.Category[] cats = Module.Category.values();
        for (int ci = 0; ci < cats.length; ci++) {
            int x = X0 + ci * (W + GAP);
            int y = Y0;
            ctx.fill(x, y, x + W, y + HEAD, 0xFF1A0033);
            ctx.drawText(textRenderer, cats[ci].name(), x + 4, y + 4, 0xFFB388FF, true);
            y += HEAD;
            for (Module m : ModuleManager.MODULES) {
                if (m.category != cats[ci]) continue;
                boolean hover = mx >= x && mx <= x + W && my >= y && my < y + ROW;
                int bg = m.enabled ? (hover ? 0xFF6A1B9A : 0xFF4A148C) : (hover ? 0xFF2A2A2A : 0xFF121212);
                ctx.fill(x, y, x + W, y + ROW, bg);
                ctx.drawText(textRenderer, m.name, x + 4, y + 3, 0xFFFFFFFF, false);
                if (m.hasColor) {
                    ctx.fill(x + W - 11, y + 3, x + W - 4, y + 11, 0xFF000000 | m.color());
                }
                y += ROW;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 || button == 1) {
            Module.Category[] cats = Module.Category.values();
            for (int ci = 0; ci < cats.length; ci++) {
                int x = X0 + ci * (W + GAP);
                int y = Y0 + HEAD;
                for (Module m : ModuleManager.MODULES) {
                    if (m.category != cats[ci]) continue;
                    if (mx >= x && mx <= x + W && my >= y && my < y + ROW) {
                        if (button == 0) {
                            m.toggle();
                        } else if (m.hasColor) {
                            m.colorIndex = (m.colorIndex + 1) % Colors.COUNT;
                        }
                        Config.save();
                        return true;
                    }
                    y += ROW;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override public boolean shouldPause() { return false; }
}
