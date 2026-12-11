package pl.azb.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class ClickGui extends Screen {
    private static final int ROW = 16, HEAD = 18, GAP = 6, Y0 = 36;
    private final long openTime = System.currentTimeMillis();

    /** Jedno klikalne pole: modul (0), suwak ustawienia (1) albo wybor koloru (2). */
    private static class Cell {
        int kind;
        Module m;
        int idx, x, y, w, h, ci;
    }

    private final List<Cell> cells = new ArrayList<>();
    private final int[] panelBottom = new int[Module.Category.values().length];
    private Cell dragging = null;
    private String query = "";

    private boolean matches(Module m) {
        if (query.isEmpty()) return true;
        String q = query.toLowerCase();
        if (m.name.toLowerCase().contains(q)) return true;
        if (m.category.name().toLowerCase().contains(q)) return true;
        for (Setting st : m.settings) {
            if (st.name.toLowerCase().contains(q)) return true;
        }
        return false;
    }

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

    private Cell cell(int kind, Module m, int idx, int x, int y, int w, int h, int ci) {
        Cell c = new Cell();
        c.kind = kind; c.m = m; c.idx = idx; c.x = x; c.y = y; c.w = w; c.h = h; c.ci = ci;
        return c;
    }

    private void layout() {
        cells.clear();
        int pw = panelW();
        int x0 = x0();
        Module.Category[] cats = Module.Category.values();
        for (int ci = 0; ci < cats.length; ci++) {
            int x = x0 + ci * (pw + GAP);
            int y = Y0 + HEAD + 3;
            for (Module m : ModuleManager.MODULES) {
                if (m.category != cats[ci] || !matches(m)) continue;
                cells.add(cell(0, m, 0, x + 3, y, pw - 6, ROW - 2, ci));
                y += ROW;
                if (m.expanded) {
                    for (int i = 0; i < m.settings.size(); i++) {
                        cells.add(cell(1, m, i, x + 7, y, pw - 14, ROW - 2, ci));
                        y += ROW;
                    }
                    if (m.hasColor) {
                        cells.add(cell(2, m, 0, x + 7, y, pw - 14, ROW - 2, ci));
                        y += ROW;
                    }
                }
            }
            panelBottom[ci] = y + 3;
        }
    }

    private Cell cellAt(double mx, double my) {
        for (Cell c : cells) {
            if (mx >= c.x && mx <= c.x + c.w && my >= c.y && my < c.y + c.h) return c;
        }
        return null;
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        layout();
        boolean glass = ModuleManager.GLASS != null && ModuleManager.GLASS.enabled;
        if (glass) renderBackground(ctx, mx, my, delta);
        float open = Math.min(1f, (System.currentTimeMillis() - openTime) / 240f);
        float ease = 1f - (1f - open) * (1f - open);
        int slide = (int) ((1f - ease) * 16f);

        ctx.fillGradient(0, 0, width, height,
            Draw.alpha(0xFF14062A, (glass ? 0.30f : 0.82f) * ease), Draw.alpha(0xFF000000, (glass ? 0.50f : 0.93f) * ease));

        int pw = panelW();
        int x0 = x0();

        Draw.gradientText(ctx, textRenderer, "azbclient", x0, 12 + slide, 0f);
        int hx = x0 + textRenderer.getWidth("azbclient") + 12;
        ctx.drawText(textRenderer, "LPM: wlacz   PPM: ustawienia   Logo: motyw", hx, 12 + slide,
            Draw.alpha(0xFF8F88A5, ease), false);

        // pole wyszukiwania (pisz na klawiaturze, Backspace kasuje, Esc czyści)
        int total = Module.Category.values().length * pw + (Module.Category.values().length - 1) * GAP;
        int sw = 150, sx = x0 + total - sw, sy = 6 + slide;
        Draw.shadow(ctx, sx, sy, sw, 18, 5);
        Draw.rect(ctx, sx, sy, sw, 18, 5, Draw.alpha(0xF0150F22, ease));
        Draw.hbar(ctx, sx + 5, sy + 16, sw - 10, 1, Draw.alpha(Colors.accent(0f), ease), Draw.alpha(Colors.accent(0.3f), ease));
        boolean blink = (System.currentTimeMillis() / 500L) % 2 == 0;
        if (query.isEmpty()) {
            ctx.drawText(textRenderer, "Szukaj... " + (blink ? "|" : ""), sx + 6, sy + 5, Draw.alpha(0xFF6F6885, ease), false);
        } else {
            ctx.drawText(textRenderer, query + (blink ? "|" : ""), sx + 6, sy + 5, Draw.alpha(0xFFFFFFFF, ease), false);
            if (cells.isEmpty()) {
                ctx.drawText(textRenderer, "brak wynikow", sx + sw - textRenderer.getWidth("brak wynikow") - 6, sy + 5,
                    Draw.alpha(0xFFFF8A80, ease), false);
            }
        }
        Draw.hbar(ctx, x0, 24 + slide, textRenderer.getWidth("azbclient"), 1,
            Draw.alpha(Colors.accent(0f), ease), Draw.alpha(Colors.accent(0.3f), ease));

        Module.Category[] cats = Module.Category.values();
        for (int ci = 0; ci < cats.length; ci++) {
            int x = x0 + ci * (pw + GAP);
            int y = Y0 + slide;
            int ph = panelBottom[ci] - Y0;
            Draw.shadow(ctx, x, y, pw, ph, 6);
            Draw.rect(ctx, x, y, pw, ph, 6, Draw.alpha(glass ? 0xA5110C1A : 0xF2110C1A, ease));
            Draw.rect(ctx, x, y, pw, HEAD, 6, Draw.alpha(glass ? 0xC01D1330 : 0xFF1D1330, ease));
            if (glass) {
                ctx.fillGradient(x + 1, y + HEAD, x + pw - 1, y + ph / 2, Draw.alpha(0x1CFFFFFF, ease), Draw.alpha(0x00FFFFFF, ease));
                ctx.fillGradient(x + 1, y + ph / 2, x + pw - 1, y + ph - 1, Draw.alpha(0x00FFFFFF, ease), Draw.alpha(0x10B388FF, ease));
                int edge = Draw.alpha(0x40FFFFFF, ease);
                ctx.fill(x + 6, y, x + pw - 6, y + 1, edge);
                ctx.fill(x + 6, y + ph - 1, x + pw - 6, y + ph, Draw.alpha(0x20FFFFFF, ease));
                ctx.fill(x, y + 6, x + 1, y + ph - 6, Draw.alpha(0x28FFFFFF, ease));
                ctx.fill(x + pw - 1, y + 6, x + pw, y + ph - 6, Draw.alpha(0x28FFFFFF, ease));
            }
            String cn = pretty(cats[ci].name());
            ctx.drawText(textRenderer, cn, x + (pw - textRenderer.getWidth(cn)) / 2, y + 5,
                Draw.alpha(0xFFFFFFFF, ease), true);
            Draw.hbar(ctx, x + 6, y + HEAD - 2, pw - 12, 1,
                Draw.alpha(Colors.accent(ci * 0.12f), ease), Draw.alpha(Colors.accent(ci * 0.12f + 0.2f), ease));
        }

        for (Cell c : cells) drawCell(ctx, c, mx, my, ease, slide);
    }

    private void drawCell(DrawContext ctx, Cell c, int mx, int my, float ease, int slide) {
        int x = c.x, y = c.y + slide, w = c.w, h = c.h;
        boolean hover = mx >= x && mx <= x + w && my >= y && my < y + h;
        int ty = y + (h - 8) / 2;
        Module m = c.m;

        if (c.kind == 0) {
            m.anim += ((m.enabled ? 1f : 0f) - m.anim) * 0.22f;
            int bg = Draw.lerp(hover ? 0xFF251C37 : 0xFF181222, 0xFF2D2050, m.anim);
            Draw.rect(ctx, x, y, w, h, 4, Draw.alpha(bg, ease));
            if (m.anim > 0.03f) {
                Draw.rect(ctx, x, y + 3, 2, h - 6, 1, Draw.alpha(Colors.accent(c.ci * 0.12f), m.anim * ease));
            }
            int tc = Draw.lerp(0xFF9A93AD, 0xFFFFFFFF, m.anim);
            if (!query.isEmpty()) tc = Colors.accent(0f);
            ctx.drawText(textRenderer, m.name, x + 6, ty, Draw.alpha(tc, ease), false);
            int tx = x + w - 21;
            Draw.toggle(ctx, tx, ty, m.anim, Colors.accent(c.ci * 0.12f), ease);
            if (!m.settings.isEmpty() || m.hasColor) {
                ctx.drawText(textRenderer, m.expanded ? "v" : ">", tx - 9, ty, Draw.alpha(0xFF8F88A5, ease), false);
            }
        } else if (c.kind == 1) {
            Setting st = m.settings.get(c.idx);
            Draw.rect(ctx, x, y, w, h, 3, Draw.alpha(0xFF14101D, ease));
            float r = (st.value - st.min) / Math.max(0.0001f, st.max - st.min);
            int fw = Math.max(4, Math.round(w * Math.max(0f, Math.min(1f, r))));
            Draw.rect(ctx, x, y, fw, h, 3, Draw.alpha(Colors.accent(c.ci * 0.12f), 0.55f * ease));
            ctx.drawText(textRenderer, st.name, x + 4, ty, Draw.alpha(0xFFFFFFFF, ease), false);
            String vt = st.text();
            ctx.drawText(textRenderer, vt, x + w - textRenderer.getWidth(vt) - 4, ty, Draw.alpha(0xFFFFFFFF, ease), false);
        } else {
            Draw.rect(ctx, x, y, w, h, 3, Draw.alpha(hover ? 0xFF251C37 : 0xFF14101D, ease));
            ctx.drawText(textRenderer, "Kolor: " + Colors.NAMES[m.colorIndex], x + 4, ty, Draw.alpha(0xFFFFFFFF, ease), false);
            Draw.rect(ctx, x + w - 12, ty, 8, 8, 3, Draw.alpha(0xFF000000 | m.color(), ease));
        }
    }

    private void setFromMouse(Cell c, double mx) {
        Setting st = c.m.settings.get(c.idx);
        double ratio = Math.max(0.0, Math.min(1.0, (mx - c.x) / (double) c.w));
        float raw = st.min + (float) ratio * (st.max - st.min);
        float snapped = Math.round(raw / st.step) * st.step;
        snapped = Math.round(snapped * 100f) / 100f;
        st.value = Math.max(st.min, Math.min(st.max, snapped));
        c.m.syncPrimary();
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        layout();
        int x0 = x0();
        if (button == 0 && mx >= x0 && mx <= x0 + textRenderer.getWidth("azbclient") && my >= 8 && my <= 22) {
            Colors.themeIndex = (Colors.themeIndex + 1) % Colors.COUNT;
            Config.save();
            return true;
        }

        Cell c = cellAt(mx, my);
        if (c != null) {
            if (c.kind == 0) {
                if (button == 0) {
                    c.m.toggle();
                    Config.save();
                    return true;
                }
                if (button == 1 && (!c.m.settings.isEmpty() || c.m.hasColor)) {
                    c.m.expanded = !c.m.expanded;
                    return true;
                }
            } else if (c.kind == 1 && button == 0) {
                dragging = c;
                setFromMouse(c, mx);
                return true;
            } else if (c.kind == 2 && (button == 0 || button == 1)) {
                c.m.colorIndex = (c.m.colorIndex + 1) % Colors.COUNT;
                Config.save();
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null && button == 0) {
            setFromMouse(dragging, mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != null) {
            dragging = null;
            Config.save();
            return true;
        }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double horizontal, double vertical) {
        Cell c = cellAt(mx, my);
        if (c != null && c.kind == 1) {
            c.m.settings.get(c.idx).adjust(vertical > 0 ? 1 : -1);
            c.m.syncPrimary();
            Config.save();
            return true;
        }
        if (c != null && c.kind == 0 && !c.m.settings.isEmpty()) {
            c.m.adjust(vertical > 0 ? 1 : -1);
            Config.save();
            return true;
        }
        return super.mouseScrolled(mx, my, horizontal, vertical);
    }

    @Override
    public boolean charTyped(char chr, int modifiers) {
        if (chr >= 32 && chr != 127 && query.length() < 24) {
            query += chr;
            return true;
        }
        return super.charTyped(chr, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 259 && !query.isEmpty()) { // Backspace
            query = query.substring(0, query.length() - 1);
            return true;
        }
        if (keyCode == 256 && !query.isEmpty()) { // Esc czysci wyszukiwanie
            query = "";
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void close() {
        Config.save();
        super.close();
    }

    @Override public boolean shouldPause() { return false; }
}
