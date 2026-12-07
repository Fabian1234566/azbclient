package pl.azb.client;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;

/** Male pomocnicze funkcje do ladnego rysowania (zaokraglone panele, cienie, gradienty, przelaczniki). */
public class Draw {

    public static int alpha(int color, float a) {
        int al = (int) (((color >>> 24) & 0xFF) * Math.max(0f, Math.min(1f, a)));
        return (al << 24) | (color & 0xFFFFFF);
    }

    public static int lerp(int c1, int c2, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int a = (int) (((c1 >>> 24) & 0xFF) + (((c2 >>> 24) & 0xFF) - ((c1 >>> 24) & 0xFF)) * t);
        int r = (int) (((c1 >> 16) & 0xFF) + (((c2 >> 16) & 0xFF) - ((c1 >> 16) & 0xFF)) * t);
        int g = (int) (((c1 >> 8) & 0xFF) + (((c2 >> 8) & 0xFF) - ((c1 >> 8) & 0xFF)) * t);
        int b = (int) ((c1 & 0xFF) + ((c2 & 0xFF) - (c1 & 0xFF)) * t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    /** Zaokraglony prostokat. */
    public static void rect(DrawContext ctx, int x, int y, int w, int h, int r, int color) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) {
            ctx.fill(x, y, x + w, y + h, color);
            return;
        }
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = (int) Math.round(r - Math.sqrt(Math.max(0.0, r * r - dy * dy)));
            ctx.fill(x + inset, y + i, x + w - inset, y + i + 1, color);
            ctx.fill(x + inset, y + h - 1 - i, x + w - inset, y + h - i, color);
        }
        ctx.fill(x, y + r, x + w, y + h - r, color);
    }

    /** Miekki cien pod panelem. */
    public static void shadow(DrawContext ctx, int x, int y, int w, int h, int r) {
        for (int i = 4; i >= 1; i--) {
            rect(ctx, x - i, y - i + 1, w + 2 * i, h + 2 * i, r + i, 0x12000000);
        }
    }

    /** Pozioma linia z gradientem. */
    public static void hbar(DrawContext ctx, int x, int y, int w, int h, int c1, int c2) {
        for (int i = 0; i < w; i++) {
            ctx.fill(x + i, y, x + i + 1, y + h, lerp(c1, c2, i / (float) Math.max(1, w - 1)));
        }
    }

    /** Tekst, ktorego litery plynnie zmieniaja kolor (motyw). */
    public static void gradientText(DrawContext ctx, TextRenderer tr, String s, int x, int y, float offset) {
        int cx = x;
        for (int i = 0; i < s.length(); i++) {
            String ch = s.substring(i, i + 1);
            ctx.drawText(tr, ch, cx, y, Colors.accent(offset + i * 0.07f), true);
            cx += tr.getWidth(ch);
        }
    }

    /** Przelacznik (suwak on/off) 18x8. anim 0..1. */
    public static void toggle(DrawContext ctx, int x, int y, float anim, int onColor, float alphaMul) {
        int off = 0xFF39334A;
        int bg = lerp(off, 0xFF000000 | onColor, anim);
        rect(ctx, x, y, 18, 8, 4, alpha(bg, alphaMul));
        int kx = x + 1 + Math.round(anim * 10f);
        rect(ctx, kx, y + 1, 6, 6, 3, alpha(0xFFFFFFFF, alphaMul));
    }
}
