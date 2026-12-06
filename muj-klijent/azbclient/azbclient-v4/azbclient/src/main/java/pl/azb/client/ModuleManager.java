package pl.azb.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Items;
import net.minecraft.fluid.Fluids;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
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
    private static final Module.Category COMBAT = Module.Category.COMBAT;

    // ostatnio uderzony cel (ustawiane w AzbClient)
    public static Entity target;
    public static long targetTime;

    private static final String[] HEART = {
        ".XX.XX.",
        "XXXXXXX",
        "XXXXXXX",
        ".XXXXX.",
        "..XXX..",
        "...X..."
    };

    private static void heart(DrawContext ctx, int x, int y, float fill, int color) {
        for (int r = 0; r < HEART.length; r++) {
            for (int c = 0; c < 7; c++) {
                if (HEART[r].charAt(c) != 'X') continue;
                boolean lit = fill >= 0.75f || (fill >= 0.25f && c < 4);
                ctx.fill(x + c, y + r, x + c + 1, y + r + 1, lit ? (0xFF000000 | color) : 0xFF2A1A1A);
            }
        }
    }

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
        new Module("Nether Coords", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null || mc.world == null) return;
                boolean nether = mc.world.getRegistryKey() == World.NETHER;
                double f = nether ? 8.0 : 1.0 / 8.0;
                Hud.line(ctx, mc, String.format("%s: %.0f %.0f", nether ? "Overworld" : "Nether",
                    mc.player.getX() * f, mc.player.getZ() * f), 0xFFFFAB91);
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
        new Module("Day Counter", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.world == null) return;
                Hud.line(ctx, mc, "Day " + (mc.world.getTimeOfDay() / 24000L), WHITE);
            }
        },
        new Module("Health", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                Hud.line(ctx, mc, String.format("HP %.0f  Food %d", mc.player.getHealth(),
                    mc.player.getHungerManager().getFoodLevel()), 0xFFFF8A80);
            }
        },
        new Module("Items", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                int totems = 0, gaps = 0;
                var inv = mc.player.getInventory();
                for (int i = 0; i < inv.size(); i++) {
                    ItemStack st = inv.getStack(i);
                    if (st.isOf(Items.TOTEM_OF_UNDYING)) totems += st.getCount();
                    else if (st.isOf(Items.ENCHANTED_GOLDEN_APPLE)) gaps += st.getCount();
                }
                Hud.line(ctx, mc, "Totems " + totems + "  Gapples " + gaps, 0xFFFFE082);
            }
        },
        new Module("Target HUD", HUD) {
            { enabled = true; hasColor = true; colorIndex = 1; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                Entity t = ModuleManager.target;
                if (t == null || mc.player == null) return;
                if (System.currentTimeMillis() - ModuleManager.targetTime > 4000L) return;
                if (t.isRemoved() || !(t instanceof LivingEntity le) || le.isDead()) return;
                if (mc.player.distanceTo(t) > 24) return;

                int w = mc.getWindow().getScaledWidth();
                int h = mc.getWindow().getScaledHeight();
                int bx = w / 2 - 50, by = h / 2 + 22;
                ctx.fill(bx - 1, by - 1, bx + 101, by + 31, 0xFF4A148C);
                ctx.fill(bx, by, bx + 100, by + 30, 0xDD0B0014);
                ctx.drawText(mc.textRenderer, t.getName().getString(), bx + 4, by + 4, 0xFFFFFFFF, true);

                float hp = le.getHealth(), max = Math.max(1f, le.getMaxHealth());
                int count = Math.min(10, (int) Math.ceil(max / 2f));
                float per = max / count;
                for (int i = 0; i < count; i++) {
                    float fill = Math.max(0f, Math.min(1f, (hp - i * per) / per));
                    heart(ctx, bx + 4 + i * 9, by + 16, fill, color(i * 0.05f));
                }
                ctx.drawText(mc.textRenderer, String.format("%.1f", hp / 2f), bx + 4 + count * 9 + 2, by + 17, 0xFFFFFFFF, false);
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
        new Module("Mob ESP", RENDER) {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.world == null) return;
                for (Entity e : mc.world.getEntities()) {
                    if (e instanceof HostileEntity) e.setGlowing(true);
                }
            }
            @Override protected void onDisable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.world == null) return;
                for (Entity e : mc.world.getEntities()) {
                    if (e instanceof HostileEntity) e.setGlowing(false);
                }
            }
        },
        new Module("Item ESP", RENDER) {
            @Override public void onTick(MinecraftClient mc) {
                if (mc.world == null) return;
                for (Entity e : mc.world.getEntities()) {
                    if (e instanceof ItemEntity) e.setGlowing(true);
                }
            }
            @Override protected void onDisable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.world == null) return;
                for (Entity e : mc.world.getEntities()) {
                    if (e instanceof ItemEntity) e.setGlowing(false);
                }
            }
        },
        new Module("China Hat", RENDER) {
            private int t = 0;
            { hasColor = true; }
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null || mc.world == null) return;
                t++;
                if (t % 2 != 0) return;
                if (mc.options.getPerspective().isFirstPerson()) return;
                double px = mc.player.getX(), pz = mc.player.getZ();
                double top = mc.player.getY() + mc.player.getHeight() + 0.05;
                double[] radius = { 0.70, 0.52, 0.34, 0.16 };
                double[] up = { 0.00, 0.12, 0.24, 0.36 };
                for (int r = 0; r < radius.length; r++) {
                    int points = 12 - r * 2;
                    DustParticleEffect fx = new DustParticleEffect(color(r * 0.08f), 0.7f);
                    for (int k = 0; k < points; k++) {
                        double a = Math.PI * 2 * k / points + t * 0.07;
                        mc.world.addParticle(fx, px + Math.cos(a) * radius[r], top + up[r], pz + Math.sin(a) * radius[r], 0, 0, 0);
                    }
                }
            }
        },
        new Module("Trail", RENDER) {
            { hasColor = true; colorIndex = 9; }
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null || mc.world == null) return;
                Vec3d v = mc.player.getVelocity();
                if (v.x * v.x + v.z * v.z < 0.0004) return;
                for (int i = 0; i < 4; i++) {
                    DustParticleEffect fx = new DustParticleEffect(color(i * 0.06f), 1.0f);
                    mc.world.addParticle(fx,
                        mc.player.getX() + (Math.random() - 0.5) * 0.4,
                        mc.player.getY() + 0.1 + Math.random() * 0.3,
                        mc.player.getZ() + (Math.random() - 0.5) * 0.4, 0, 0, 0);
                }
            }
        },
        new Module("Runes", RENDER) {
            private int t = 0;
            { hasColor = true; colorIndex = 0; }
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null || mc.world == null) return;
                t++;
                double px = mc.player.getX(), py = mc.player.getY(), pz = mc.player.getZ();
                for (int k = 0; k < 3; k++) {
                    double a = t * 0.18 + k * (Math.PI * 2 / 3);
                    double y = py + 0.9 + Math.sin(t * 0.08 + k) * 0.8;
                    DustParticleEffect fx = new DustParticleEffect(color(k * 0.1f), 0.9f);
                    mc.world.addParticle(fx, px + Math.cos(a) * 0.9, y, pz + Math.sin(a) * 0.9, 0, 0, 0);
                }
                if (t % 3 == 0) {
                    double a = Math.random() * Math.PI * 2;
                    mc.world.addParticle(ParticleTypes.ENCHANT, px, py + 1.2, pz, Math.cos(a) * 1.2, 0.6, Math.sin(a) * 1.2);
                }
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
        },
        new Module("Anti AFK", MISC) {
            private int t = 0;
            { persist = false; }
            @Override public void onTick(MinecraftClient mc) {
                t++;
                if (t % 1200 == 0) mc.options.jumpKey.setPressed(true);
                else if (t % 1200 == 1) mc.options.jumpKey.setPressed(false);
            }
            @Override protected void onDisable() {
                MinecraftClient.getInstance().options.jumpKey.setPressed(false);
            }
        },

        // ---------- COMBAT ----------
        // Gdy gracz obok spada, a pod nim jest woda (MLG clutch), zbiera ja wiadrem.
        new Module("Anti Clutch", COMBAT) {
            private int cooldown = 0;

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) return;
                if (cooldown > 0) { cooldown--; return; }

                int slot = -1;
                for (int i = 0; i < 9; i++) {
                    if (me.getInventory().getStack(i).isOf(Items.BUCKET)) { slot = i; break; }
                }
                if (slot == -1) return;

                Vec3d eye = me.getEyePos();
                for (var p : mc.world.getPlayers()) {
                    if (p == me || me.distanceTo(p) > 14) continue;
                    if (p.getVelocity().y > -0.2) continue; // tylko spadajacy gracze
                    BlockPos base = p.getBlockPos();
                    for (int dy = 1; dy >= -6; dy--) {
                        for (int dx = -1; dx <= 1; dx++) {
                            for (int dz = -1; dz <= 1; dz++) {
                                BlockPos pos = base.add(dx, dy, dz);
                                FluidState fs = mc.world.getFluidState(pos);
                                if (fs.getFluid() != Fluids.WATER) continue;
                                Vec3d c = Vec3d.ofCenter(pos);
                                if (eye.distanceTo(c) > 4.3) continue;
                                pickUp(mc, me, slot, c);
                                cooldown = 3;
                                return;
                            }
                        }
                    }
                }
            }

            private void pickUp(MinecraftClient mc, ClientPlayerEntity me, int slot, Vec3d target) {
                Vec3d eye = me.getEyePos();
                double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
                double horiz = Math.sqrt(dx * dx + dz * dz);
                me.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
                me.setPitch((float) -Math.toDegrees(Math.atan2(dy, horiz)));
                int old = me.getInventory().selectedSlot;
                me.getInventory().selectedSlot = slot;
                mc.interactionManager.interactItem(me, Hand.MAIN_HAND);
                me.getInventory().selectedSlot = old;
            }
        }
    );
}
