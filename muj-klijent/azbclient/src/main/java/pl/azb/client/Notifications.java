package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

/** Male powiadomienia (toasty) w prawym dolnym rogu, np. "Freecam wlaczony". */
public class Notifications {
    private static class Toast {
        String text;
        boolean on;
        long time;
    }

    private static final List<Toast> TOASTS = new ArrayList<>();

    public static void push(String text, boolean on) {
        Module m = ModuleManager.NOTIFICATIONS;
        if (m == null || !m.enabled) return;
        Toast t = new Toast();
        t.text = text;
        t.on = on;
        t.time = System.currentTimeMillis();
        TOASTS.add(t);
        if (TOASTS.size() > 5) TOASTS.remove(0);
    }

    public static void render(DrawContext ctx, MinecraftClient mc) {
        long now = System.currentTimeMillis();
        TOASTS.removeIf(t -> now - t.time > 2600L);
        int w = mc.getWindow().getScaledWidth();
        int h = mc.getWindow().getScaledHeight();
        int y = h - 46;
        for (int i = TOASTS.size() - 1; i >= 0; i--) {
            Toast t = TOASTS.get(i);
            long age = now - t.time;
            float in = Math.min(1f, age / 220f);
            float out = age > 2200L ? 1f - (age - 2200L) / 400f : 1f;
            float a = Math.max(0f, Math.min(in, out));
            int tw = mc.textRenderer.getWidth(t.text);
            int bw = tw + 24;
            int x = w - bw - 8 + (int) ((1f - in) * (bw + 12));
            Draw.shadow(ctx, x, y, bw, 20, 5);
            Draw.rect(ctx, x, y, bw, 20, 5, Draw.alpha(0xE60B0016, a));
            Draw.rect(ctx, x, y + 3, 3, 14, 1, Draw.alpha(t.on ? 0xFF4BFF7A : 0xFFFF5252, a));
            ctx.drawText(mc.textRenderer, t.text, x + 10, y + 6, Draw.alpha(0xFFFFFFFF, a), false);
            y -= 24;
        }
    }
}
