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
    public void onHud(DrawContext ctx, MinecraftClient mc) {}
    public void onHit(MinecraftClient mc, Entity target) {}
}
