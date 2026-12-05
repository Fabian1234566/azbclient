package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Vec3d;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class ModuleManager {
    private static final Module.Category HUD = Module.Category.HUD;
    private static final Module.Category RENDER = Module.Category.RENDER;
    private static final Module.Category MOVEMENT = Module.Category.MOVEMENT;
    private static final Module.Category MISC = Module.Category.MISC;

    private static final int PURPLE = 0xFFB388FF;
    private static final int WHITE = 0xFFFFFFFF;

    public static final List<Module> MODULES = List.of(

        // ---------- HUD ----------
        new Module("Watermark", HUD) {
            { enabled = true; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                Hud.line(ctx, mc, "azbclient", PURPLE);
            }
        },
        new Module("FPS", HUD) {
            { enabled = true; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                Hud.line(ctx, mc, mc.getCurrentFps() + " FPS", WHITE);
            }
        },
        new Module("Coords", HUD) {
            { enabled = true; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                String s = String.format("XYZ %.1f %.1f %.1f (%s)",
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    mc.player.getHorizontalFacing().asString());
                Hud.line(ctx, mc, s, WHITE);
            }
        },
        new Module("Ping", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null || mc.getNetworkHandler() == null) return;
                PlayerListEntry e = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                Hud.line(ctx, mc, "Ping: " + (e == null ? "-" : e.getLatency() + " ms"), WHITE);
            }
        },
        new Module("Speed", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                Vec3d v = mc.player.getVelocity();
                double s = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
                Hud.line(ctx, mc, String.format("Speed: %.1f b/s", s), WHITE);
            }
        },
        new Module("Clock", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                Hud.line(ctx, mc, LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss")), WHITE);
            }
        },
        new Module("Players", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.world == null || mc.player == null) return;
                int shown = 0;
                for (var p : mc.world.getPlayers()) {
                    if (p == mc.player) continue;
                    if (shown++ >= 6) break;
                    PlayerListEntry e = mc.getNetworkHandler() == null ? null
                        : mc.getNetworkHandler().getPlayerListEntry(p.getUuid());
                    String ping = e == null ? "-" : e.getLatency() + "ms";
                    Hud.line(ctx, mc, p.getName().getString() + " "
                        + Math.round(mc.player.distanceTo(p)) + "m " + ping + " "
                        + Math.round(p.getHealth()) + "hp", 0xFFFF8A80);
                }
            }
        },
        new Module("Keystrokes", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                int x = 8;
                int y = mc.getWindow().getScaledHeight() - 62;
                key(ctx, mc, "W", x + 20, y, mc.options.forwardKey.isPressed());
                key(ctx, mc, "A", x, y + 20, mc.options.leftKey.isPressed());
                key(ctx, mc, "S", x + 20, y + 20, mc.options.backKey.isPressed());
                key(ctx, mc, "D", x + 40, y + 20, mc.options.rightKey.isPressed());
            }
            private void key(DrawContext ctx, MinecraftClient mc, String label, int x, int y, boolean on) {
                ctx.fill(x, y, x + 18, y + 18, on ? 0xCC7C4DFF : 0x88000000);
                ctx.drawText(mc.textRenderer, label, x + 6, y + 5, WHITE, false);
            }
        },
        new Module("Armor", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
                int x = 4;
                int y = mc.getWindow().getScaledHeight() / 2 - 32;
                for (EquipmentSlot s : slots) {
                    ItemStack st = mc.player.getEquippedStack(s);
                    if (!st.isEmpty()) {
                        ctx.drawItem(st, x, y);
                        ctx.drawStackOverlay(mc.textRenderer, st, x, y);
                    }
                    y += 18;
                }
            }
        },
        new Module("Module List", HUD) {
            { enabled = true; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                List<String> names = new ArrayList<>();
                for (Module m : ModuleManager.MODULES) {
                    if (m.enabled && m.category != Module.Category.HUD) names.add(m.name);
                }
                names.sort(Comparator.comparingInt((String s) -> -mc.textRenderer.getWidth(s)));
                int w = mc.getWindow().getScaledWidth();
                int y = 4;
                for (String n : names) {
                    int tw = mc.textRenderer.getWidth(n);
                    ctx.fill(w - tw - 8, y - 1, w, y + 10, 0x88000000);
                    ctx.drawText(mc.textRenderer, n, w - tw - 4, y, PURPLE, true);
                    y += 11;
                }
            }
        },

        // ---------- RENDER ----------
        new Module("ESP (Glow)", RENDER) {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.world == null) return;
                for (var p : mc.world.getPlayers()) {
                    if (p != mc.player) p.setGlowing(true);
                }
            }
            @Override protected void onDisable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.world == null) return;
                for (var p : mc.world.getPlayers()) p.setGlowing(false);
            }
        },
        new Module("Fullbright", RENDER) {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null) return;
                if (!mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                    mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, 32767, 0, false, false));
                }
            }
            @Override protected void onDisable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.player != null) mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            }
        },
        new Module("Zoom", RENDER) {
            private int old = 70;
            { persist = false; }
            @Override protected void onEnable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                old = mc.options.getFov().getValue();
                mc.options.getFov().setValue(30);
            }
            @Override protected void onDisable() {
                MinecraftClient.getInstance().options.getFov().setValue(old);
            }
        },

        // ---------- MOVEMENT ----------
        new Module("Toggle Sprint", MOVEMENT) {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player != null && mc.player.input.hasForwardMovement()) mc.player.setSprinting(true);
            }
        },
        new Module("Auto Walk", MOVEMENT) {
            { persist = false; }
            @Override public void onTick(MinecraftClient mc) {
                mc.options.forwardKey.setPressed(true);
            }
            @Override protected void onDisable() {
                MinecraftClient.getInstance().options.forwardKey.setPressed(false);
            }
        },
        new Module("Toggle Sneak", MOVEMENT) {
            { persist = false; }
            @Override public void onTick(MinecraftClient mc) {
                mc.options.sneakKey.setPressed(true);
            }
            @Override protected void onDisable() {
                MinecraftClient.getInstance().options.sneakKey.setPressed(false);
            }
        },

        // ---------- MISC ----------
        new Module("Auto Respawn", MISC) {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player != null && mc.player.isDead()) mc.player.requestRespawn();
            }
        }
    );
}
