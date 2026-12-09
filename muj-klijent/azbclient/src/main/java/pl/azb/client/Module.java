package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category { HUD, RENDER, MOVEMENT, MISC, COMBAT }

    public final String name;
    public final Category category;
    public boolean enabled;
    public boolean persist = true;
    public boolean hasColor = false;
    public int colorIndex = 0;
    public float anim = 0f;
    public boolean expanded = false;

    // ustawienia liczbowe (pierwsze jest "glowne" i jest tez w polu value)
    public final List<Setting> settings = new ArrayList<>();
    public int selected = 0;
    public String settingName = null;
    public float value;

    public Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    protected Setting setting(String sname, float v, float mn, float mx, float st) {
        Setting s = new Setting(sname, v, mn, mx, st);
        if (settings.isEmpty()) {
            settingName = sname;
            value = v;
        }
        settings.add(s);
        return s;
    }

    public void syncPrimary() {
        if (!settings.isEmpty()) value = settings.get(0).value;
    }

    public void adjust(int dir) {
        if (settings.isEmpty()) return;
        settings.get(Math.min(selected, settings.size() - 1)).adjust(dir);
        syncPrimary();
    }

    public void nextSetting() {
        if (settings.size() > 1) selected = (selected + 1) % settings.size();
    }

    public int color() { return Colors.get(colorIndex); }
    public int color(float offset) { return Colors.get(colorIndex, offset); }

    public void toggle() { setEnabled(!enabled); }

    public void setEnabled(boolean v) {
        if (v == enabled) return;
        enabled = v;
        if (v) onEnable(); else onDisable();
        Notifications.push(name + (v ? " wlaczony" : " wylaczony"), v);
    }

    protected void onEnable() {}
    protected void onDisable() {}
    public void onTick(MinecraftClient mc) {}
    public void onPreTick(MinecraftClient mc) {}
    public void onFrame(MinecraftClient mc, float delta) {}
    public void onHud(DrawContext ctx, MinecraftClient mc) {}
    public void onHit(MinecraftClient mc, Entity target) {}
}
