package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.List;

public class ModuleManager {
    public static final List<Module> MODULES = List.of(
        new Module("FPS HUD") {
            { enabled = true; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                ctx.drawText(mc.textRenderer, "azbclient | " + mc.getCurrentFps() + " FPS", 4, 4, 0xFFB388FF, true);
            }
        },
        new Module("Coords") {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                String s = String.format("XYZ %.1f %.1f %.1f", mc.player.getX(), mc.player.getY(), mc.player.getZ());
                ctx.drawText(mc.textRenderer, s, 4, 16, 0xFFFFFFFF, true);
            }
        },
        new Module("Toggle Sprint") {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player != null && mc.player.input.hasForwardMovement()) mc.player.setSprinting(true);
            }
        }
    );
}
