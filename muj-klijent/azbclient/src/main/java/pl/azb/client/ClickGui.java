package pl.azb.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class ClickGui extends Screen {
    public ClickGui() { super(Text.literal("azbclient")); }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0xAA000000);
        int x = 20, y = 20, w = 120;
        ctx.fill(x, y, x + w, y + 16, 0xFF1A0033);
        ctx.drawText(textRenderer, "azbclient", x + 4, y + 4, 0xFFB388FF, true);
        y += 16;
        for (Module m : ModuleManager.MODULES) {
            ctx.fill(x, y, x + w, y + 14, m.enabled ? 0xFF4A148C : 0xFF121212);
            ctx.drawText(textRenderer, m.name, x + 4, y + 3, 0xFFFFFFFF, false);
            y += 14;
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int x = 20, y = 36, w = 120;
        for (Module m : ModuleManager.MODULES) {
            if (mx >= x && mx <= x + w && my >= y && my <= y + 14) { m.toggle(); return true; }
            y += 14;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override public boolean shouldPause() { return false; }
}
