package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

public abstract class Module {
    public final String name;
    public boolean enabled;
    public Module(String name) { this.name = name; }
    public void toggle() { enabled = !enabled; }
    public void onTick(MinecraftClient mc) {}
    public void onHud(DrawContext ctx, MinecraftClient mc) {}
}
