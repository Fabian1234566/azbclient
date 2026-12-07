package pl.azb.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class ClickGui extends Screen {
    private static final int ROW = 16, HEAD = 18, GAP = 6, Y0 = 36;
    private final long openTime = System.currentTimeMillis();
    private Module hovered;

    public ClickGui() {
        super(Text.literal("azbclient"));
        for (Module m : ModuleManager.MODULES) m.anim = m.enabled ? 1f : 0f;
    }

    private int panelW() {
        int n = Module.Category.values().length;
        return Math.max(70, Math.min(104, (width - 16) / n - GAP));
    }

    private int x0() {
        int n = Module.Category.values().length;
        return (width - (n * panelW() + (n - 1) * GAP)) / 2;
    }

    private static String pretty(String s) {
        if (s.equals("HUD")) return s;
        return s.charAt(0) + s.substring(1).toLowerCase();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        hovered = null;
        float open = Math.min(1f, (System.currentTimeMillis() - openTime) / 240f);
        float ease = 1f - (1f - open) * (1f - open);
        int slide = (int) ((1f - ease) * 16f);

        ctx.fillGradient(0, 0, width, height, Draw.alpha(0xFF14062A, 0.82f * ease), Draw.alpha(0xFF000000, 0.93f * ease));

        int pw = panelW();
        int x0 = x0();

        // logo + podpowiedz
        Draw.gradientText(ctx, textRenderer, "azbclient", x0, 12 + slide, 0f);
        int hx = x0 + textRenderer.getWidth("azbclient") + 12;
        ctx.drawText(textRenderer, "LPM: wlacz   PPM: kolor   Kolko: ustawienia   Srodkowy: nastepne   Logo: motyw", hx, 12 + slide,
            Draw.alpha(0xFF8F88A5, ease), false);
        Draw.hbar(ctx, x0, 24 + slide, textRenderer.getWidth("azbclient"), 1,
            Draw.alpha(Colors.accent(0f), ease), Draw.alpha(Colors.accent(0.3f), ease));

        Module.Category[] cats = Module.Category.values();
        for (int ci = 0; ci < cats.length; ci++) {
            int x = x0 + ci * (pw + GAP);
            int y = Y0 + slide;
            int rows = 0;
            for (Module m : ModuleManager.MODULES) if (m.category == cats[ci]) rows++;
            int ph = HEAD + rows * ROW + 6;

            Draw.shadow(ctx, x, y, pw, ph, 6);
            Draw.rect(ctx, x, y, pw, ph, 6, Draw.alpha(0xF2110C1A, ease));
            Draw.rect(ctx, x, y, pw, HEAD, 6, Draw.alpha(0xFF1D1330, ease));
            String cn = pretty(cats[ci].name());
            ctx.drawText(textRenderer, cn, x + (pw - textRenderer.getWidth(cn)) / 2, y + 5,
                Draw.alpha(0xFFFFFFFF, ease), true);
            Draw.hbar(ctx, x + 6, y + HEAD - 2, pw - 12, 1,
                Draw.alpha(Colors.accent(ci * 0.12f), ease), Draw.alpha(Colors.accent(ci * 0.12f + 0.2f), ease));

            int ry = y + HEAD + 3;
            for (Module m : ModuleManager.MODULES) {
                if (m.category != cats[ci]) continue;
                boolean hover = mx >= x + 3 && mx <= x + pw - 3 && my >= ry && my < ry + ROW - 2;
                if (hover) hovered = m;
                m.anim += ((m.enabled ? 1f : 0f) - m.anim) * 0.22f;

                int bg = Draw.lerp(hover ? 0xFF251C37 : 0xFF181222, 0xFF2D2050, m.anim);
                Draw.rect(ctx, x + 3, ry, pw - 6, ROW - 2, 4, Draw.alpha(bg, ease));
                if (m.anim > 0.03f) {
                    Draw.rect(ctx, x + 3, ry + 3, 2, ROW - 8, 1, Draw.alpha(Colors.accent(ci * 0.12f), m.anim * ease));
                }
                int tc = Draw.lerp(0xFF9A93AD, 0xFFFFFFFF, m.anim);
                int ty = ry + (ROW - 2 - 8) / 2;
                ctx.drawText(textRenderer, m.name, x + 9, ty, Draw.alpha(tc, ease), false);

                int tx = x + pw - 3 - 21;
                Draw.toggle(ctx, tx, ty, m.anim, Colors.accent(ci * 0.12f), ease);
                if (m.hasColor) {
                    Draw.rect(ctx, tx - 12, ty, 8, 8, 3, Draw.alpha(0xFF000000 | m.color(), ease));
                }
                if (m.settingName != null) {
                    Draw.rect(ctx, tx - (m.hasColor ? 18 : 6), ty + 2, 3, 4, 1, Draw.alpha(Colors.accent(ci * 0.12f), ease));
                }
                ry += ROW;
            }
        }

        if (hovered != null && !hovered.settings.isEmpty()) {
            int n = hovered.settings.size();
            String[] lines = new String[n];
            int tw = 0;
            for (int i = 0; i < n; i++) {
                Setting st = hovered.settings.get(i);
                lines[i] = (i == hovered.selected ? "> " : "  ") + st.name + ": " + st.text();
                tw = Math.max(tw, textRenderer.getWidth(lines[i]));
            }
            String foot = n > 1 ? "kolko: zmien   srodkowy: nastepne" : "kolko: zmien";
            tw = Math.max(tw, textRenderer.getWidth(foot));
            int th = n * 11 + 20;
            Draw.shadow(ctx, mx + 8, my + 8, tw + 12, th, 4);
            Draw.rect(ctx, mx + 8, my + 8, tw + 12, th, 4, 0xF00B0016);
            for (int i = 0; i < n; i++) {
                ctx.drawText(textRenderer, lines[i], mx + 14, my + 13 + i * 11,
                    i == hovered.selected ? Colors.accent(0f) : 0xFFFFFFFF, false);
            }
            ctx.drawText(textRenderer, foot, mx + 14, my + 13 + n * 11 + 3, 0xFF8F88A5, false);
        }
    }

    private Module moduleAt(double mx, double my) {
        int pw = panelW();
        int x0 = x0();
        Module.Category[] cats = Module.Category.values();
        for (int ci = 0; ci < cats.length; ci++) {
            int x = x0 + ci * (pw + GAP);
            int ry = Y0 + HEAD + 3;
            for (Module m : ModuleManager.MODULES) {
                if (m.category != cats[ci]) continue;
                if (mx >= x + 3 && mx <= x + pw - 3 && my >= ry && my < ry + ROW - 2) return m;
                ry += ROW;
            }
        }
        return null;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        Module m = moduleAt(mx, my);
        if (m != null && m.settingName != null) {
            m.adjust(vertical > 0 ? 1 : -1);
            Config.save();
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        int pw = panelW();
        int x0 = x0();

        if (button == 2) {
            Module mm = moduleAt(mx, my);
            if (mm != null && mm.settings.size() > 1) {
                mm.nextSetting();
                return true;
            }
        }

        if (button == 0 && mx >= x0 && mx <= x0 + textRenderer.getWidth("azbclient") && my >= 8 && my <= 22) {
            Colors.themeIndex = (Colors.themeIndex + 1) % Colors.COUNT;
            Config.save();
            return true;
        }

        if (button == 0 || button == 1) {
            Module.Category[] cats = Module.Category.values();
            for (int ci = 0; ci < cats.length; ci++) {
                int x = x0 + ci * (pw + GAP);
                int ry = Y0 + HEAD + 3;
                for (Module m : ModuleManager.MODULES) {
                    if (m.category != cats[ci]) continue;
                    if (mx >= x + 3 && mx <= x + pw - 3 && my >= ry && my < ry + ROW - 2) {
                        if (button == 0) {
                            m.toggle();
                        } else if (m.hasColor) {
                            m.colorIndex = (m.colorIndex + 1) % Colors.COUNT;
                        }
                        Config.save();
                        return true;
                    }
                    ry += ROW;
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
