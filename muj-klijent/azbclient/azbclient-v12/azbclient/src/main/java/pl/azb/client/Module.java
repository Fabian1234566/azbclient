package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;

public abstract class Module {
    public enum Category { HUD, RENDER, MOVEMENT, MISC, COMBAT }

    public final String name;
    public final Category category;
    public boolean enabled;
    public boolean persist = true;
    public boolean hasColor = false;

    // opcjonalne ustawienie liczbowe (zmieniasz kolkiem myszy w menu)
    public String settingName = null;
    public float value, min, max, step;

    protected void setting(String name, float v, float mn, float mx, float st) {
        settingName = name; value = v; min = mn; max = mx; step = st;
    }

    public void adjust(int dir) {
        if (settingName == null) return;
        float v = Math.round((value + dir * step) * 100f) / 100f;
        value = Math.max(min, Math.min(max, v));
    }

    public String valueText() {
        if (settingName == null) return "";
        return value == Math.rint(value) ? Integer.toString((int) value) : String.format("%.2f", value);
    }
    public float anim = 0f;
    public int colorIndex = 0;

    public int color() { return Colors.get(colorIndex); }
    public int color(float offset) { return Colors.get(colorIndex, offset); }

    public Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    public void toggle() { setEnabled(!enabled); }

    public void setEnabled(boolean value) {
        if (value == enabled) return;
        enabled = value;
        if (value) onEnable(); else onDisable();
    }

    protected void onEnable() {}
    protected void onDisable() {}
    public void onTick(MinecraftClient mc) {}
    public void onPreTick(MinecraftClient mc) {}
    public void onHud(DrawContext ctx, MinecraftClient mc) {}
    public void onHit(MinecraftClient mc, Entity target) {}
}
