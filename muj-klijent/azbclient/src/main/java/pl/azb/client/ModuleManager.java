package pl.azb.client;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.ButtonBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.input.Input;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.fluid.FluidState;
import net.minecraft.item.Items;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.fluid.Fluids;
import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.World;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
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

    /** Miejsce, w ktorym gracz sie wylogowal (Logout Spots). */
    public static class Spot {
        public java.util.UUID uuid;
        public String name;
        public double x, y, z;
        public long time;
    }

    /** Zapisany uklad paska skrótów: klucz przedmiotu na slocie 0-8 (pusty tekst = pusty slot). */
    public static final String[] HOTBAR = { "", "", "", "", "", "", "", "", "" };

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

    private static int bucketSlot(ClientPlayerEntity me) {
        for (int i = 0; i < 9; i++) {
            if (me.getInventory().getStack(i).isOf(Items.BUCKET)) return i;
        }
        return -1;
    }

    private static void pickUpWater(MinecraftClient mc, ClientPlayerEntity me, int slot, Vec3d target) {
        Vec3d eye = me.getEyePos();
        double dx = target.x - eye.x, dy = target.y - eye.y, dz = target.z - eye.z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float oldYaw = me.getYaw();
        float oldPitch = me.getPitch();
        me.setYaw((float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
        me.setPitch((float) -Math.toDegrees(Math.atan2(dy, horiz)));
        int old = me.getInventory().selectedSlot;
        me.getInventory().selectedSlot = slot;
        mc.interactionManager.interactItem(me, Hand.MAIN_HAND);
        me.getInventory().selectedSlot = old;
        me.setYaw(oldYaw);
        me.setPitch(oldPitch);
    }

    private static boolean inWindow(BlockPos pos, BlockPos base) {
        int dx = pos.getX() - base.getX(), dy = pos.getY() - base.getY(), dz = pos.getZ() - base.getZ();
        return dx >= -5 && dx <= 5 && dy >= -4 && dy <= 5 && dz >= -5 && dz <= 5;
    }

    private static int slotOf(ClientPlayerEntity me, net.minecraft.item.Item item) {
        for (int i = 0; i < 9; i++) {
            if (me.getInventory().getStack(i).isOf(item)) return i;
        }
        return -1;
    }

    /** Odleglosc od stop do pierwszego twardego bloku pod soba (99 = brak albo to woda). */
    private static double groundDistance(MinecraftClient mc, ClientPlayerEntity me) {
        for (int i = 0; i <= 8; i++) {
            BlockPos pos = BlockPos.ofFloored(me.getX(), me.getY() - i - 0.01, me.getZ());
            if (!mc.world.getFluidState(pos).isEmpty()) return 99.0;
            if (!mc.world.getBlockState(pos).isAir()) return me.getY() - (pos.getY() + 1.0);
        }
        return 99.0;
    }

    /** Uzywa przedmiotu ze wskazanego slotu patrzac prosto w dol. */
    private static void useDown(MinecraftClient mc, ClientPlayerEntity me, int slot) {
        float oldPitch = me.getPitch();
        me.setPitch(90.0f);
        int old = me.getInventory().selectedSlot;
        me.getInventory().selectedSlot = slot;
        mc.interactionManager.interactItem(me, Hand.MAIN_HAND);
        me.getInventory().selectedSlot = old;
        me.setPitch(oldPitch);
    }

    /** Ustawia byt (kamere) w miejscu i zeruje "poprzednie" wartosci, zeby kamera nie interpolowala od starej pozycji/obrotu. */
    private static void place(Entity e, double x, double y, double z, float yaw, float pitch) {
        e.refreshPositionAndAngles(x, y, z, yaw, pitch);
        e.prevYaw = yaw;
        e.prevPitch = pitch;
        e.prevX = x;
        e.prevY = y;
        e.prevZ = z;
        e.lastRenderX = x;
        e.lastRenderY = y;
        e.lastRenderZ = z;
    }

    private static final int PURPLE = 0xFFB388FF;
    private static final int WHITE = 0xFFFFFFFF;

    public static final List<Module> MODULES = List.of(

        // ---------- HUD ----------
        new Module("Watermark", HUD) {
            { enabled = true; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                String name = "azbclient";
                int w = mc.textRenderer.getWidth(name) + 14;
                Draw.shadow(ctx, 4, Hud.y, w, 15, 4);
                Draw.rect(ctx, 4, Hud.y, w, 15, 4, 0xCC0B0016);
                Draw.hbar(ctx, 7, Hud.y + 12, w - 6, 1, Colors.accent(0f), Colors.accent(0.3f));
                Draw.gradientText(ctx, mc.textRenderer, name, 11, Hud.y + 3, 0f);
                Hud.y += 20;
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
        new Module("Session Timer", HUD) {
            private final long start = System.currentTimeMillis();
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                long sec = (System.currentTimeMillis() - start) / 1000L;
                Hud.line(ctx, mc, String.format("Sesja: %02d:%02d:%02d", sec / 3600, (sec / 60) % 60, sec % 60), WHITE);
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
        // Target HUD: ladny panel, ktory wyskakuje, gdy celujesz w gracza/moba (albo chwile po uderzeniu):
        // glowa (skin), nick, dystans, pasek zycia (animowany), HP, zbroja (4 czesci) + przedmioty w rekach, licznik setu.
        new Module("Target HUD", HUD) {
            private Entity shown;
            private float vis = 0f;
            private float shownHp = 0f;
            private float trailHp = 0f;
            {
                enabled = true;
                hasColor = true;
                colorIndex = 0;
                setting("Czas po uderzeniu (s)", 3f, 0f, 10f, 1f);
                setting("Pozycja X", 0f, -200f, 200f, 5f);
                setting("Pozycja Y", 0f, -120f, 200f, 5f);
            }

            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                Entity want = null;
                if (mc.crosshairTarget instanceof EntityHitResult ehr && ehr.getEntity() instanceof LivingEntity) {
                    want = ehr.getEntity();
                }
                if (want == null && ModuleManager.target instanceof LivingEntity
                    && System.currentTimeMillis() - ModuleManager.targetTime < (long) (settings.get(0).value * 1000f)) {
                    want = ModuleManager.target;
                }
                if (want != null && (want.isRemoved() || want == mc.player || ((LivingEntity) want).isDead())) want = null;
                if (want != null) {
                    if (want != shown) { shownHp = ((LivingEntity) want).getHealth(); trailHp = shownHp; }
                    shown = want;
                    vis = Math.min(1f, vis + 0.14f);
                } else {
                    vis = Math.max(0f, vis - 0.10f);
                }
                if (vis <= 0f || !(shown instanceof LivingEntity le)) return;

                float ease = 1f - (1f - vis) * (1f - vis);
                var tr = mc.textRenderer;
                int W = 184, H = 60;
                int bx = mc.getWindow().getScaledWidth() / 2 - W / 2 + Math.round(settings.get(1).value);
                int by = mc.getWindow().getScaledHeight() / 2 + 28 + Math.round(settings.get(2).value) + (int) ((1f - ease) * 12f);
                int accent = 0xFF000000 | color();
                int accent2 = 0xFF000000 | color(0.3f);

                // szklany panel: cien, polprzezroczyste tlo, polysk u gory, jasna ramka
                Draw.shadow(ctx, bx, by, W, H, 8);
                Draw.rect(ctx, bx, by, W, H, 8, Draw.alpha(0xB40C0716, ease));
                Draw.rect(ctx, bx + 1, by + 1, W - 2, H / 2, 7, Draw.alpha(0x16FFFFFF, ease));
                ctx.fill(bx + 8, by, bx + W - 8, by + 1, Draw.alpha(0x55FFFFFF, ease));
                ctx.fill(bx + 8, by + H - 1, bx + W - 8, by + H, Draw.alpha(0x22FFFFFF, ease));
                ctx.fill(bx, by + 8, bx + 1, by + H - 8, Draw.alpha(0x30FFFFFF, ease));
                ctx.fill(bx + W - 1, by + 8, bx + W, by + H - 8, Draw.alpha(0x30FFFFFF, ease));
                Draw.hbar(ctx, bx + 8, by + 1, W - 16, 1, Draw.alpha(accent, ease), Draw.alpha(accent2, ease));

                // glowa w ramce z poswiata
                int hx = bx + 7, hy = by + 8;
                Draw.rect(ctx, hx - 3, hy - 3, 38, 38, 6, Draw.alpha(accent, ease * 0.18f));
                Draw.rect(ctx, hx - 1, hy - 1, 34, 34, 5, Draw.alpha(accent, ease * 0.85f));
                if (le instanceof AbstractClientPlayerEntity pl) {
                    PlayerSkinDrawer.draw(ctx, pl.getSkinTextures(), hx, hy, 32);
                } else {
                    Draw.rect(ctx, hx, hy, 32, 32, 4, Draw.alpha(0xFF1D1330, ease));
                    String q = le.getName().getString().substring(0, 1).toUpperCase();
                    ctx.drawText(tr, q, hx + 16 - tr.getWidth(q) / 2, hy + 12, Draw.alpha(0xFFFFFFFF, ease), true);
                }

                // nick + dystans
                int tx = bx + 46;
                ctx.drawText(tr, le.getName().getString(), tx, by + 7, Draw.alpha(0xFFFFFFFF, ease), true);
                String info = Math.round(mc.player.distanceTo(le)) + "m";
                int iw = tr.getWidth(info) + 8;
                Draw.rect(ctx, bx + W - iw - 6, by + 5, iw, 12, 5, Draw.alpha(0x40FFFFFF, ease * 0.6f));
                ctx.drawText(tr, info, bx + W - iw - 2, by + 7, Draw.alpha(0xFFD7D1E8, ease), false);

                // pasek zycia: tlo, "smuga" po obrazeniach, wlasciwy pasek z gradientem
                float hp = le.getHealth();
                float max = Math.max(1f, le.getMaxHealth());
                shownHp += (hp - shownHp) * 0.22f;
                trailHp += (hp - trailHp) * 0.05f;
                float ratio = Math.max(0f, Math.min(1f, shownHp / max));
                float trailRatio = Math.max(ratio, Math.min(1f, trailHp / max));
                int barX = tx, barY = by + 20, barW = W - 54, barH = 10;
                Draw.rect(ctx, barX, barY, barW, barH, 4, Draw.alpha(0xFF160F22, ease));
                int tw = Math.max(4, Math.round(barW * trailRatio));
                if (tw > 4) Draw.rect(ctx, barX, barY, tw, barH, 4, Draw.alpha(0xFFFFD27A, ease * 0.55f));
                int fw = Math.max(4, Math.round(barW * ratio));
                int lo = Draw.lerp(0xFFFF4B4B, 0xFFFFB84B, Math.min(1f, ratio * 1.6f));
                int hi = Draw.lerp(lo, 0xFF4BFF7A, ratio);
                for (int i = 0; i < fw; i++) {
                    float f = i / (float) Math.max(1, fw - 1);
                    int col = Draw.lerp(lo, hi, f);
                    ctx.fill(barX + i, barY + 1, barX + i + 1, barY + barH - 1, Draw.alpha(col, ease));
                }
                Draw.rect(ctx, barX, barY, fw, 3, 2, Draw.alpha(0x30FFFFFF, ease));
                float abs = le.getAbsorptionAmount();
                if (abs > 0f) {
                    int aw = Math.max(3, Math.round(barW * Math.min(1f, abs / max)));
                    Draw.rect(ctx, barX, barY + barH - 3, aw, 3, 1, Draw.alpha(0xFFFFD84B, ease));
                }
                String hpText = String.format("%.1f / %.0f", hp, max) + (abs > 0f ? "  +" + Math.round(abs) : "");
                ctx.drawText(tr, hpText, barX + barW / 2 - tr.getWidth(hpText) / 2, barY + 1, Draw.alpha(0xFFFFFFFF, ease), true);

                // zbroja i przedmioty w rekach + pasek wytrzymalosci
                EquipmentSlot[] sl = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
                int ix = tx, iy = by + 34, pieces = 0;
                for (int i = 0; i < 4; i++) {
                    ItemStack st = le.getEquippedStack(sl[i]);
                    int sx = ix + i * 20;
                    Draw.rect(ctx, sx, iy, 18, 18, 4, Draw.alpha(0x701D1330, ease));
                    if (!st.isEmpty()) {
                        pieces++;
                        ctx.drawItem(st, sx + 1, iy + 1);
                        if (st.isDamageable()) {
                            float d = 1f - st.getDamage() / (float) Math.max(1, st.getMaxDamage());
                            Draw.rect(ctx, sx + 2, iy + 16, 14, 2, 1, Draw.alpha(0xFF000000, ease * 0.6f));
                            Draw.rect(ctx, sx + 2, iy + 16, Math.max(1, Math.round(14 * d)), 2, 1,
                                Draw.alpha(Draw.lerp(0xFFFF4B4B, 0xFF4BFF7A, d), ease));
                        }
                    }
                }
                int hx2 = ix + 4 * 20 + 6;
                ItemStack[] hands = { le.getMainHandStack(), le.getOffHandStack() };
                for (int i = 0; i < 2; i++) {
                    Draw.rect(ctx, hx2 + i * 20, iy, 18, 18, 4, Draw.alpha(0x702A1F45, ease));
                    if (!hands[i].isEmpty()) {
                        ctx.drawItem(hands[i], hx2 + i * 20 + 1, iy + 1);
                        ctx.drawStackOverlay(tr, hands[i], hx2 + i * 20 + 1, iy + 1);
                    }
                }
                ctx.drawText(tr, "Set " + pieces + "/4", bx + 8, by + 46,
                    Draw.alpha(pieces < 3 ? 0xFFFF8A80 : 0xFF9A93AD, ease), false);
            }
        },
        new Module("Hit Marker", RENDER) {
            private long last = 0L;
            { enabled = true; hasColor = true; colorIndex = 8; }
            @Override public void onHit(MinecraftClient mc, Entity e) { last = System.currentTimeMillis(); }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                long age = System.currentTimeMillis() - last;
                if (age > 350L) return;
                float a = 1f - age / 350f;
                int cx = mc.getWindow().getScaledWidth() / 2;
                int cy = mc.getWindow().getScaledHeight() / 2;
                int col = Draw.alpha(0xFF000000 | color(), a);
                int gap = 3 + (int) (age / 60L);
                for (int t = gap; t < gap + 5; t++) {
                    for (int sx = -1; sx <= 1; sx += 2) {
                        for (int sy = -1; sy <= 1; sy += 2) {
                            ctx.fill(cx + sx * t - 1, cy + sy * t - 1, cx + sx * t + 1, cy + sy * t + 1, col);
                        }
                    }
                }
            }
        },
        new Module("Combo", HUD) {
            private int combo = 0;
            private long lastHit = 0L;
            { enabled = true; hasColor = true; colorIndex = 3; }
            @Override public void onHit(MinecraftClient mc, Entity e) {
                long now = System.currentTimeMillis();
                combo = (now - lastHit < 2000L) ? combo + 1 : 1;
                lastHit = now;
            }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                long age = System.currentTimeMillis() - lastHit;
                if (combo <= 0 || age >= 2000L) { combo = 0; return; }
                String t = "Combo x" + combo;
                int tw = mc.textRenderer.getWidth(t);
                int cx = mc.getWindow().getScaledWidth() / 2;
                int y = mc.getWindow().getScaledHeight() / 2 - 46;
                int col = 0xFF000000 | color();
                Draw.rect(ctx, cx - tw / 2 - 8, y - 4, tw + 16, 20, 5, 0xCC0B0016);
                ctx.drawText(mc.textRenderer, t, cx - tw / 2, y, col, true);
                int bw = Math.round((tw + 8) * (1f - age / 2000f));
                Draw.rect(ctx, cx - (tw + 8) / 2, y + 10, Math.max(2, bw), 2, 1, col);
            }
        },
        new Module("CPS", HUD) {
            private final java.util.ArrayDeque<Long> left = new java.util.ArrayDeque<>();
            private final java.util.ArrayDeque<Long> right = new java.util.ArrayDeque<>();
            private boolean lp = false, rp = false;
            @Override public void onFrame(MinecraftClient mc, float delta) {
                long now = System.currentTimeMillis();
                boolean l = mc.options.attackKey.isPressed();
                boolean r = mc.options.useKey.isPressed();
                if (l && !lp) left.add(now);
                if (r && !rp) right.add(now);
                lp = l;
                rp = r;
                while (!left.isEmpty() && now - left.peekFirst() > 1000L) left.pollFirst();
                while (!right.isEmpty() && now - right.peekFirst() > 1000L) right.pollFirst();
            }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                Hud.line(ctx, mc, "CPS: " + left.size() + " | " + right.size(), 0xFFFFFFFF);
            }
        },
        new Module("Compass", HUD) {
            { hasColor = true; colorIndex = 0; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                int w = mc.getWindow().getScaledWidth();
                int cw = 220, ch = 18, x = w / 2 - cw / 2, y = 6;
                Draw.shadow(ctx, x, y, cw, ch, 5);
                Draw.rect(ctx, x, y, cw, ch, 5, 0xCC0B0016);
                float heading = ((mc.player.getYaw() + 180f) % 360f + 360f) % 360f;
                String[] names = { "N", "NE", "E", "SE", "S", "SW", "W", "NW" };
                for (int deg = 0; deg < 360; deg += 15) {
                    float diff = ((deg - heading + 540f) % 360f) - 180f;
                    int px = w / 2 + Math.round(diff * 1.8f);
                    if (px < x + 8 || px > x + cw - 8) continue;
                    if (deg % 45 == 0) {
                        String n = names[deg / 45];
                        ctx.drawText(mc.textRenderer, n, px - mc.textRenderer.getWidth(n) / 2, y + 5,
                            deg % 90 == 0 ? (0xFF000000 | color()) : 0xFFFFFFFF, true);
                    } else {
                        ctx.fill(px, y + 8, px + 1, y + 12, 0xFF6A6280);
                    }
                }
                ctx.fill(w / 2 - 1, y + ch - 3, w / 2 + 2, y + ch, 0xFF000000 | color());
            }
        },
        new Module("FPS Graph", HUD) {
            private final float[] ms = new float[60];
            private int idx = 0;
            private long lastNano = 0L;
            @Override public void onFrame(MinecraftClient mc, float delta) {
                long n = System.nanoTime();
                if (lastNano != 0L) {
                    ms[idx] = (n - lastNano) / 1_000_000f;
                    idx = (idx + 1) % ms.length;
                }
                lastNano = n;
            }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                int gw = 124, gh = 30, x = 3, y = Hud.y;
                Draw.rect(ctx, x, y, gw, gh, 4, 0xAA0B0016);
                for (int i = 0; i < ms.length; i++) {
                    float v = ms[(idx + i) % ms.length];
                    int bh = Math.min(gh - 4, Math.round(v * 0.8f));
                    int col = v < 8f ? 0xFF69F0AE : (v < 16.7f ? 0xFFFFEB3B : 0xFFFF5252);
                    ctx.fill(x + 2 + i * 2, y + gh - 2 - bh, x + 4 + i * 2, y + gh - 2, col);
                }
                Hud.y += gh + 4;
            }
        },
        new Module("Crosshair", RENDER) {
            {
                hasColor = true;
                colorIndex = 8;
                setting("Rozmiar", 5f, 1f, 12f, 1f);
                setting("Odstep", 3f, 0f, 10f, 1f);
                setting("Grubosc", 1f, 1f, 4f, 1f);
            }
            private void arms(DrawContext ctx, int cx, int cy, int size, int gap, int th, int col, int grow) {
                int half = th / 2;
                ctx.fill(cx - gap - size - grow, cy - half - grow, cx - gap + grow, cy - half + th + grow, col);
                ctx.fill(cx + gap - grow, cy - half - grow, cx + gap + size + grow, cy - half + th + grow, col);
                ctx.fill(cx - half - grow, cy - gap - size - grow, cx - half + th + grow, cy - gap + grow, col);
                ctx.fill(cx - half - grow, cy + gap - grow, cx - half + th + grow, cy + gap + size + grow, col);
            }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.currentScreen != null) return;
                int cx = mc.getWindow().getScaledWidth() / 2;
                int cy = mc.getWindow().getScaledHeight() / 2;
                int size = Math.round(settings.get(0).value);
                int gap = Math.round(settings.get(1).value);
                int th = Math.round(settings.get(2).value);
                arms(ctx, cx, cy, size, gap, th, 0xAA000000, 1);
                arms(ctx, cx, cy, size, gap, th, 0xFF000000 | color(), 0);
            }
        },
        new Module("Low HP Vignette", RENDER) {
            { enabled = true; setting("Prog HP %", 40f, 10f, 100f, 5f); }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                float ratio = mc.player.getHealth() / Math.max(1f, mc.player.getMaxHealth());
                float thr = settings.get(0).value / 100f;
                if (ratio >= thr || mc.player.isDead()) return;
                float severity = 1f - ratio / thr;
                double pulse = 0.6 + 0.4 * Math.sin(System.currentTimeMillis() / 180.0);
                float a = (float) Math.min(0.75, severity * 0.9 * pulse);
                int w = mc.getWindow().getScaledWidth();
                int h = mc.getWindow().getScaledHeight();
                int edge = 48;
                ctx.fillGradient(0, 0, w, edge, Draw.alpha(0xFFFF0000, a), 0x00FF0000);
                ctx.fillGradient(0, h - edge, w, h, 0x00FF0000, Draw.alpha(0xFFFF0000, a));
                for (int i = 0; i < edge; i++) {
                    int col = Draw.alpha(0xFFFF0000, a * (1f - i / (float) edge));
                    ctx.fill(i, 0, i + 1, h, col);
                    ctx.fill(w - i - 1, 0, w - i, h, col);
                }
            }
        },
        new Module("Notifications", HUD) {
            { enabled = true; }
        },
        new Module("Potions", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                int w = mc.getWindow().getScaledWidth();
                int y = mc.getWindow().getScaledHeight() / 2 - 30;
                for (StatusEffectInstance e : mc.player.getStatusEffects()) {
                    String name = Text.translatable(e.getTranslationKey()).getString();
                    int sec = e.getDuration() / 20;
                    String time = e.isInfinite() ? "inf" : (sec / 60) + ":" + String.format("%02d", sec % 60);
                    String line = name + " " + (e.getAmplifier() + 1) + "  " + time;
                    ctx.drawText(mc.textRenderer, line, w - mc.textRenderer.getWidth(line) - 4, y, PURPLE, true);
                    y += 11;
                }
            }
        },
        new Module("Inventory HUD", HUD) {
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                int x0 = mc.getWindow().getScaledWidth() - 9 * 18 - 6;
                int y0 = mc.getWindow().getScaledHeight() - 3 * 18 - 40;
                Draw.shadow(ctx, x0 - 3, y0 - 3, 9 * 18 + 6, 3 * 18 + 6, 5);
                Draw.rect(ctx, x0 - 3, y0 - 3, 9 * 18 + 6, 3 * 18 + 6, 5, 0xCC0B0016);
                var inv = mc.player.getInventory();
                for (int i = 0; i < 27; i++) {
                    ItemStack st = inv.getStack(9 + i);
                    if (st.isEmpty()) continue;
                    int x = x0 + (i % 9) * 18;
                    int y = y0 + (i / 9) * 18;
                    ctx.drawItem(st, x, y);
                    ctx.drawStackOverlay(mc.textRenderer, st, x, y);
                }
            }
        },
        // Armor Warning: pokazuje ile czesci setu masz Ty (x/4) i ile ma cel (ten, w ktorego celujesz albo ostatnio uderzony).
        // Alarm = ostrzezenie, gdy masz mniej czesci niz ta liczba. Wytrzymalosc % = ostrzezenie, gdy jakas czesc jest bliska zniszczenia.
        new Module("Armor Warning", HUD) {
            private final EquipmentSlot[] slots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };
            { enabled = true; setting("Alarm (szt.)", 3f, 1f, 4f, 1f); setting("Wytrzymalosc %", 20f, 0f, 60f, 5f); }

            private int count(LivingEntity e) {
                int n = 0;
                for (EquipmentSlot sl : slots) if (!e.getEquippedStack(sl).isEmpty()) n++;
                return n;
            }

            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                int alarm = Math.round(settings.get(0).value);
                int durLimit = Math.round(settings.get(1).value);
                int mine = count(mc.player);

                Entity t = null;
                if (mc.crosshairTarget instanceof EntityHitResult ehr) t = ehr.getEntity();
                if (t == null && ModuleManager.target != null && System.currentTimeMillis() - ModuleManager.targetTime < 8000L) {
                    t = ModuleManager.target;
                }
                String line = "Set: " + mine + "/4";
                if (t instanceof LivingEntity le && !le.isDead() && le != mc.player) {
                    line += "   Cel: " + count(le) + "/4";
                }
                Hud.line(ctx, mc, line, mine < alarm ? 0xFFFF5252 : 0xFFFFFFFF);

                int minDur = 100;
                for (EquipmentSlot sl : slots) {
                    ItemStack st = mc.player.getEquippedStack(sl);
                    if (!st.isEmpty() && st.getMaxDamage() > 0) {
                        int pct = (int) (100f * (st.getMaxDamage() - st.getDamage()) / st.getMaxDamage());
                        minDur = Math.min(minDur, pct);
                    }
                }
                boolean fewPieces = mine < alarm;
                boolean lowDur = minDur <= durLimit && mine > 0;
                if ((fewPieces || lowDur) && (System.currentTimeMillis() / 400L) % 2 == 0) {
                    String msg = fewPieces ? "UWAGA: MALO ARMORA  " + mine + "/4" : "UWAGA: ARMOR PRAWIE ZNISZCZONY  " + minDur + "%";
                    int w = mc.getWindow().getScaledWidth();
                    int h = mc.getWindow().getScaledHeight();
                    int tw = mc.textRenderer.getWidth(msg);
                    Draw.shadow(ctx, w / 2 - tw / 2 - 8, h / 4 - 4, tw + 16, 18, 5);
                    Draw.rect(ctx, w / 2 - tw / 2 - 8, h / 4 - 4, tw + 16, 18, 5, 0xE6330008);
                    Draw.hbar(ctx, w / 2 - tw / 2 - 5, h / 4 + 12, tw + 10, 1, 0xFFFF5252, 0xFFFF8A80);
                    ctx.drawText(mc.textRenderer, msg, w / 2 - tw / 2, h / 4 + 1, 0xFFFF5252, true);
                }
            }
        },
        // Now Playing (tylko Windows): pokazuje, jaki utwor gra w Spotify (czyta tytul okna aplikacji Spotify).
        // Dziala, gdy aplikacja Spotify jest otwarta (nie zamknieta do zasobnika). Tekstu piosenki nie pobiera.
        new Module("Now Playing", HUD) {
            private volatile String title = "";
            private volatile boolean polling = false;
            private long lastPoll = 0L;

            @Override public void onTick(MinecraftClient mc) {
                long now = System.currentTimeMillis();
                if (polling || now - lastPoll < 3000L) return;
                lastPoll = now;
                polling = true;
                Thread t = new Thread(() -> {
                    try {
                        title = readTitle();
                    } finally {
                        polling = false;
                    }
                }, "azbclient-nowplaying");
                t.setDaemon(true);
                t.start();
            }

            private String readTitle() {
                try {
                    if (!System.getProperty("os.name", "").toLowerCase().contains("win")) return "";
                    Process pr = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command",
                        "[Console]::OutputEncoding=[System.Text.Encoding]::UTF8; "
                        + "(Get-Process Spotify -ErrorAction SilentlyContinue | Where-Object { $_.MainWindowTitle } "
                        + "| Select-Object -First 1).MainWindowTitle")
                        .redirectErrorStream(true).start();
                    String out = new String(pr.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8).trim();
                    pr.waitFor(3, java.util.concurrent.TimeUnit.SECONDS);
                    return out;
                } catch (Exception e) {
                    return "";
                }
            }

            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                String t = title;
                if (t == null || t.isEmpty() || !t.contains(" - ")) return; // brak muzyki albo pauza (tytul = "Spotify")
                Hud.line(ctx, mc, "Gra: " + t, 0xFF69F0AE);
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
                Draw.rect(ctx, x, y, 18, 18, 4, on ? Colors.accent(0f) : 0xAA0B0016);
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
                int idx = 0;
                for (String n : names) {
                    int tw = mc.textRenderer.getWidth(n);
                    int col = Colors.accent(idx * 0.08f);
                    Draw.rect(ctx, w - tw - 13, y - 1, tw + 11, 13, 3, 0xAA0B0016);
                    Draw.rect(ctx, w - 4, y - 1, 2, 13, 1, col);
                    ctx.drawText(mc.textRenderer, n, w - tw - 8, y + 2, col, true);
                    y += 15;
                    idx++;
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
            {
                hasColor = true;
                colorIndex = 9;
                setting("Rozmiar", 1.0f, 0.5f, 2.0f, 0.1f);
                setting("Gestosc", 3f, 1f, 5f, 1f);
                setting("Predkosc", 1.0f, 0f, 3f, 0.5f);
                setting("W pierwszej osobie", 0f, 0f, 1f, 1f);
            }
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null || mc.world == null) return;
                t++;
                if (mc.options.getPerspective().isFirstPerson() && settings.get(3).value < 1f) return;
                float size = settings.get(0).value;
                int dens = Math.round(settings.get(1).value);
                float spin = settings.get(2).value;
                double px = mc.player.getX(), pz = mc.player.getZ();
                double top = mc.player.getY() + mc.player.getHeight() + (mc.player.isSneaking() ? -0.15 : 0.05);
                // stozek: pierscienie od podstawy do czubka + wyrazny obrys podstawy
                int rings = 6;
                for (int r = 0; r < rings; r++) {
                    float k = r / (float) (rings - 1);
                    double radius = (0.78 - 0.70 * k) * size;
                    double up = (0.02 + 0.40 * k) * size;
                    int points = Math.max(6, 6 + dens * 3 - r * 2);
                    DustParticleEffect fx = new DustParticleEffect(color(k * 0.25f), 0.55f);
                    for (int i = 0; i < points; i++) {
                        double a = Math.PI * 2 * i / points + t * 0.06 * spin + r * 0.4;
                        mc.world.addParticle(fx, px + Math.cos(a) * radius, top + up, pz + Math.sin(a) * radius, 0, 0, 0);
                    }
                }
                // obrys podstawy (gesciej, zeby krawedz kapelusza byla ladnie widoczna)
                DustParticleEffect rim = new DustParticleEffect(color(0f), 0.8f);
                int rimPts = 10 + dens * 4;
                for (int i = 0; i < rimPts; i++) {
                    double a = Math.PI * 2 * i / rimPts + t * 0.06 * spin;
                    mc.world.addParticle(rim, px + Math.cos(a) * 0.8 * size, top + 0.02 * size, pz + Math.sin(a) * 0.8 * size, 0, 0, 0);
                }
                // czubek
                mc.world.addParticle(new DustParticleEffect(0xFFFFFF, 0.9f), px, top + 0.46 * size, pz, 0, 0, 0);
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
        new Module("Target Square", RENDER) {
            { hasColor = true; colorIndex = 1; }
            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null || mc.currentScreen != null) return;
                Vec3d eye = me.getEyePos();
                Vec3d look = me.getRotationVec(1.0f);
                Entity best = null;
                double bestT = 80.0;
                for (var p : mc.world.getPlayers()) {
                    if (p == me) continue;
                    Vec3d center = p.getPos().add(0.0, p.getHeight() / 2.0, 0.0);
                    Vec3d dir = center.subtract(eye);
                    double t = dir.dotProduct(look);
                    if (t < 0.0 || t > bestT) continue;
                    double perp = dir.subtract(look.multiply(t)).length();
                    if (perp < 0.7) { best = p; bestT = t; }
                }
                if (best == null) return;

                int cx = mc.getWindow().getScaledWidth() / 2;
                int cy = mc.getWindow().getScaledHeight() / 2;
                int c = 0xFF000000 | color();
                double ang = (System.currentTimeMillis() % 2000L) / 2000.0 * Math.PI * 2.0;
                double r = 13.0 * 1.4142;
                double[][] corner = new double[4][2];
                for (int i = 0; i < 4; i++) {
                    double a = ang + Math.PI / 4.0 + i * Math.PI / 2.0;
                    corner[i][0] = cx + Math.cos(a) * r;
                    corner[i][1] = cy + Math.sin(a) * r;
                }
                for (int i = 0; i < 4; i++) {
                    double[] a = corner[i];
                    double[] b = corner[(i + 1) % 4];
                    for (int s = 0; s <= 14; s++) {
                        double f = s / 14.0;
                        int x = (int) Math.round(a[0] + (b[0] - a[0]) * f);
                        int y = (int) Math.round(a[1] + (b[1] - a[1]) * f);
                        ctx.fill(x - 1, y - 1, x + 1, y + 1, c);
                    }
                }
                String label = best.getName().getString() + " " + Math.round(me.distanceTo(best)) + "m";
                ctx.drawText(mc.textRenderer, label, cx - mc.textRenderer.getWidth(label) / 2, cy + 24, c, true);
            }
        },
        new Module("Hit Particles", RENDER) {
            { hasColor = true; colorIndex = 0; }
            @Override public void onHit(MinecraftClient mc, Entity e) {
                if (mc.world == null) return;
                double cx = e.getX(), cy = e.getY() + e.getHeight() / 2.0, cz = e.getZ();
                for (int i = 0; i < 30; i++) {
                    double a = Math.random() * Math.PI * 2.0;
                    double sp = 0.12 + Math.random() * 0.22;
                    double up = (Math.random() - 0.3) * 0.4;
                    mc.world.addParticle(new DustParticleEffect(color(i * 0.03f), 1.0f), cx, cy, cz,
                        Math.cos(a) * sp, up, Math.sin(a) * sp);
                }
            }
        },
        new Module("Hit Ring", RENDER) {
            { hasColor = true; colorIndex = 6; }
            @Override public void onHit(MinecraftClient mc, Entity e) {
                if (mc.world == null) return;
                double cx = e.getX(), cy = e.getY() + e.getHeight() * 0.6, cz = e.getZ();
                for (int i = 0; i < 28; i++) {
                    double a = Math.PI * 2.0 * i / 28.0;
                    mc.world.addParticle(new DustParticleEffect(color(i / 28f), 0.9f), cx, cy, cz,
                        Math.cos(a) * 0.22, 0.0, Math.sin(a) * 0.22);
                }
            }
        },
        new Module("Kill Effect", RENDER) {
            private Entity done;
            { hasColor = true; colorIndex = 9; }
            @Override public void onTick(MinecraftClient mc) {
                Entity t = ModuleManager.target;
                if (t == null || t == done || mc.world == null) return;
                if (System.currentTimeMillis() - ModuleManager.targetTime > 5000L) return;
                if (t instanceof LivingEntity le && le.isDead()) {
                    done = t;
                    double cx = t.getX(), cy = t.getY(), cz = t.getZ();
                    for (int i = 0; i < 60; i++) {
                        double a = Math.random() * Math.PI * 2.0;
                        double sp = 0.05 + Math.random() * 0.12;
                        mc.world.addParticle(new DustParticleEffect(color(i * 0.02f), 1.2f),
                            cx, cy + Math.random() * t.getHeight(), cz,
                            Math.cos(a) * sp, 0.12 + Math.random() * 0.2, Math.sin(a) * sp);
                    }
                    for (int i = 0; i < 12; i++) {
                        double a = Math.random() * Math.PI * 2.0;
                        mc.world.addParticle(ParticleTypes.ENCHANT, cx, cy + 1.0, cz, Math.cos(a) * 1.2, 0.8, Math.sin(a) * 1.2);
                    }
                }
            }
        },
        // Freecam: kamera odlacza sie od postaci. WASD / Spacja / Shift = lot (Ctrl = x3), postac stoi w miejscu.
        // Speed = bloki na tick (1.5 = ok. 30 blokow/s). Prawy przycisk myszy na module w menu otwiera suwak.
        new Module("Freecam", RENDER) {
            private Input savedInput;
            private OtherClientPlayerEntity cam;
            private ClientPlayerEntity owner;
            { persist = false; setting("Speed", 1.5f, 0.1f, 10.0f, 0.1f); }

            @Override protected void onEnable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (mc.player == null || mc.world == null) { enabled = false; return; }
                owner = mc.player;
                cam = new OtherClientPlayerEntity(mc.world, mc.player.getGameProfile());
                place(cam, mc.player.getX(), mc.player.getY(), mc.player.getZ(), mc.player.getYaw(), mc.player.getPitch());
                savedInput = mc.player.input;
                mc.player.input = new Input();
                mc.setCameraEntity(cam);
            }

            @Override protected void onDisable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                if (owner != null && savedInput != null) owner.input = savedInput;
                if (mc.player != null) mc.setCameraEntity(mc.player);
                cam = null;
                savedInput = null;
                owner = null;
            }

            @Override public void onFrame(MinecraftClient mc, float delta) {
                if (cam == null) return;
                if (mc.player == null || mc.world == null || mc.player != owner || cam.getWorld() != mc.world) {
                    setEnabled(false);
                    return;
                }
                float yaw = mc.player.getYaw(), pitch = mc.player.getPitch();
                Vec3d move = Vec3d.ZERO;
                if (mc.currentScreen == null) {
                    long h = mc.getWindow().getHandle();
                    Vec3d look = Vec3d.fromPolar(pitch, yaw);
                    Vec3d flat = Vec3d.fromPolar(0f, yaw);
                    Vec3d right = new Vec3d(-flat.z, 0.0, flat.x);
                    if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_W)) move = move.add(look);
                    if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_S)) move = move.subtract(look);
                    if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_D)) move = move.add(right);
                    if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_A)) move = move.subtract(right);
                    if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_SPACE)) move = move.add(0.0, 1.0, 0.0);
                    if (InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_LEFT_SHIFT)) move = move.add(0.0, -1.0, 0.0);
                    if (move.lengthSquared() > 0.0) {
                        double boost = InputUtil.isKeyPressed(h, GLFW.GLFW_KEY_LEFT_CONTROL) ? 3.0 : 1.0;
                        double dt = mc.getRenderTickCounter().getLastFrameDuration();
                        move = move.normalize().multiply(value * boost * dt);
                    }
                }
                place(cam, cam.getX() + move.x, cam.getY() + move.y, cam.getZ() + move.z, yaw, pitch);
            }
        },
        // Stretched Res: rozciagniecie obrazu jak w 4:3 (kolkiem zmieniasz format: 1.33 = 4:3, 1.25 = 5:4).
        new Module("Stretched Res", RENDER) {
            { setting("Ratio", 1.33f, 0.5f, 2.0f, 0.05f); }
        },
        // Logout Spots: zapamietuje, gdzie gracz zniknal po wylogowaniu. Kolorowy slup czastek + lista na HUD.
        new Module("Logout Spots", RENDER) {
            private final java.util.Map<java.util.UUID, Spot> last = new java.util.HashMap<>();
            private final java.util.List<Spot> spots = new java.util.ArrayList<>();
            private Object world = null;
            private int t = 0;
            { enabled = false; hasColor = true; colorIndex = 1; }

            @Override public void onTick(MinecraftClient mc) {
                if (mc.world == null || mc.player == null || mc.getNetworkHandler() == null) {
                    last.clear();
                    spots.clear();
                    world = null;
                    return;
                }
                if (world != mc.world) {
                    last.clear();
                    spots.clear();
                    world = mc.world;
                }
                long now = System.currentTimeMillis();
                java.util.Set<java.util.UUID> inWorld = new java.util.HashSet<>();
                for (var p : mc.world.getPlayers()) {
                    if (p == mc.player) continue;
                    java.util.UUID id = p.getUuid();
                    inWorld.add(id);
                    Spot s = last.get(id);
                    if (s == null) {
                        s = new Spot();
                        s.uuid = id;
                        last.put(id, s);
                    }
                    s.name = p.getName().getString();
                    s.x = p.getX();
                    s.y = p.getY();
                    s.z = p.getZ();
                    s.time = now;
                    spots.removeIf(o -> o.uuid.equals(id));
                }
                java.util.Iterator<java.util.Map.Entry<java.util.UUID, Spot>> it = last.entrySet().iterator();
                while (it.hasNext()) {
                    java.util.Map.Entry<java.util.UUID, Spot> e = it.next();
                    if (inWorld.contains(e.getKey())) continue;
                    Spot s = e.getValue();
                    boolean online = mc.getNetworkHandler().getPlayerListEntry(e.getKey()) != null;
                    if (!online) {
                        if (now - s.time < 3000L) {
                            s.time = now;
                            spots.add(s);
                            if (spots.size() > 10) spots.remove(0);
                        }
                        it.remove();
                    } else if (now - s.time > 60000L) {
                        it.remove();
                    }
                }
                spots.removeIf(o -> now - o.time > 600000L);

                if (++t % 6 == 0) {
                    for (Spot o : spots) {
                        for (int i = 0; i < 8; i++) {
                            mc.world.addParticle(new DustParticleEffect(color(i * 0.05f), 1.2f),
                                o.x, o.y + i * 0.4, o.z, 0, 0, 0);
                        }
                    }
                }
            }

            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                if (mc.player == null) return;
                long now = System.currentTimeMillis();
                for (Spot o : spots) {
                    long sec = (now - o.time) / 1000L;
                    long dist = Math.round(mc.player.getPos().distanceTo(new Vec3d(o.x, o.y, o.z)));
                    Hud.line(ctx, mc, "Logout: " + o.name + "  " + Math.round(o.x) + " " + Math.round(o.y) + " "
                        + Math.round(o.z) + "  (" + dist + "m, " + sec + "s)", 0xFF000000 | color());
                }
            }
        },
        // Freelook (kamera 360): TRZYMAJ klawisz Freelook (domyslnie Lewy Alt), kreccisz kamera dookola postaci, a postac patrzy dalej tam samo.
        new Module("Freelook", RENDER) {
            private OtherClientPlayerEntity cam;
            private boolean active = false;
            private float lockYaw, lockPitch, camYaw, camPitch;
            private Perspective oldPersp;
            { enabled = true; }

            @Override public void onFrame(MinecraftClient mc, float delta) {
                ClientPlayerEntity me = mc.player;
                boolean want = me != null && mc.world != null && mc.currentScreen == null
                    && AzbClient.FREELOOK != null && AzbClient.FREELOOK.isPressed();
                if (want && !active) start(mc, me);
                else if (!want && active) stop(mc);
                if (!active || me == null) return;
                if (cam == null || cam.getWorld() != mc.world) { stop(mc); return; }
                camYaw += me.getYaw() - lockYaw;
                camPitch = Math.max(-90f, Math.min(90f, camPitch + (me.getPitch() - lockPitch)));
                me.setYaw(lockYaw);
                me.setPitch(lockPitch);
                Vec3d p = me.getLerpedPos(delta);
                place(cam, p.x, p.y, p.z, camYaw, camPitch);
            }

            private void start(MinecraftClient mc, ClientPlayerEntity me) {
                cam = new OtherClientPlayerEntity(mc.world, me.getGameProfile());
                lockYaw = me.getYaw();
                lockPitch = me.getPitch();
                camYaw = lockYaw;
                camPitch = lockPitch;
                place(cam, me.getX(), me.getY(), me.getZ(), camYaw, camPitch);
                oldPersp = mc.options.getPerspective();
                mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
                mc.setCameraEntity(cam);
                active = true;
            }

            private void stop(MinecraftClient mc) {
                if (mc.player != null) mc.setCameraEntity(mc.player);
                if (oldPersp != null) mc.options.setPerspective(oldPersp);
                cam = null;
                active = false;
            }

            @Override protected void onDisable() {
                if (active) stop(MinecraftClient.getInstance());
            }
        },
        // Viewmodel: rozmiar i pozycja przedmiotu/reki w pierwszej osobie. Scale < 1 = male itemy.
        // Kolkiem zmieniasz wartosc, srodkowym przyciskiem myszy przechodzisz do nastepnego ustawienia (Scale, X, Y, Z).
        new Module("Viewmodel", RENDER) {
            {
                setting("Scale", 0.7f, 0.2f, 1.5f, 0.05f);
                setting("X (bok)", 0.0f, -1.0f, 1.0f, 0.05f);
                setting("Y (gora/dol)", 0.0f, -1.0f, 1.0f, 0.05f);
                setting("Z (przod/tyl)", 0.0f, -1.0f, 1.0f, 0.05f);
            }
        },
        // Wings: kolorowe skrzydla z czasteczek za plecami (widac w trzeciej osobie, F5). Machaja.
        new Module("Wings", RENDER) {
            private int t = 0;
            private final double[][] wing = {
                {0.15, 1.20, 0.20}, {0.40, 1.35, 0.25}, {0.70, 1.50, 0.30}, {1.00, 1.60, 0.30}, {1.30, 1.60, 0.30},
                {1.35, 1.35, 0.30}, {1.30, 1.10, 0.30}, {1.10, 0.95, 0.30}, {0.85, 0.85, 0.28}, {0.60, 0.80, 0.25},
                {0.40, 0.85, 0.22}, {0.25, 1.00, 0.20}, {0.90, 1.30, 0.30}, {0.70, 1.15, 0.28}, {1.10, 1.35, 0.30}
            };
            { hasColor = true; colorIndex = 9; setting("Rozmiar", 1.0f, 0.5f, 2.0f, 0.1f); setting("Machanie", 4f, 1f, 10f, 1f); }

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null) return;
                t++;
                if (t % 3 != 0) return;
                if (mc.options.getPerspective().isFirstPerson()) return;
                double yaw = Math.toRadians(me.bodyYaw);
                double fx = -Math.sin(yaw), fz = Math.cos(yaw);
                double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
                double size = settings.get(0).value;
                double flap = 0.75 + 0.25 * Math.sin(t * 0.05 * settings.get(1).value);
                for (int k = 0; k < 2; k++) {
                    double sign = k == 0 ? 1.0 : -1.0;
                    for (int i = 0; i < wing.length; i++) {
                        double side = wing[i][0] * size * flap * sign;
                        double up = wing[i][1] * size * 0.9;
                        double back = wing[i][2] * size;
                        mc.world.addParticle(new DustParticleEffect(color(i * 0.04f), 0.8f),
                            me.getX() + rx * side - fx * back,
                            me.getY() + up,
                            me.getZ() + rz * side - fz * back, 0, 0, 0);
                    }
                }
            }
        },
        // Halo: obracajaca sie obrecz nad glowa.
        new Module("Halo", RENDER) {
            private int t = 0;
            { hasColor = true; colorIndex = 3; }
            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null) return;
                t++;
                if (t % 2 != 0 || mc.options.getPerspective().isFirstPerson()) return;
                double top = me.getY() + me.getHeight() + 0.35;
                for (int k = 0; k < 14; k++) {
                    double a = Math.PI * 2 * k / 14 + t * 0.09;
                    mc.world.addParticle(new DustParticleEffect(color(k * 0.05f), 0.8f),
                        me.getX() + Math.cos(a) * 0.38, top, me.getZ() + Math.sin(a) * 0.38, 0, 0, 0);
                }
            }
        },
        // Jump Circles: rozszerzajacy sie kolorowy krag pod nogami przy skoku.
        new Module("Jump Circles", RENDER) {
            private boolean wasGround = true;
            { hasColor = true; colorIndex = 6; }
            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null) return;
                boolean ground = me.isOnGround();
                if (wasGround && !ground && me.getVelocity().y > 0.1) {
                    for (int k = 0; k < 28; k++) {
                        double a = Math.PI * 2 * k / 28.0;
                        mc.world.addParticle(new DustParticleEffect(color(k / 28f), 1.0f),
                            me.getX(), me.getY() + 0.05, me.getZ(), Math.cos(a) * 0.16, 0.0, Math.sin(a) * 0.16);
                    }
                }
                wasGround = ground;
            }
        },
        // Hit Bubbles: kolorowa banka rozchodzaca sie z miejsca trafienia.
        new Module("Hit Bubbles", RENDER) {
            { enabled = true; hasColor = true; colorIndex = 7; }
            @Override public void onHit(MinecraftClient mc, Entity e) {
                if (mc.world == null) return;
                double cx = e.getX(), cy = e.getY() + e.getHeight() * 0.6, cz = e.getZ();
                int n = 30;
                for (int i = 0; i < n; i++) {
                    double y = 1.0 - 2.0 * (i + 0.5) / n;
                    double r = Math.sqrt(Math.max(0.0, 1.0 - y * y));
                    double a = i * 2.399963;
                    mc.world.addParticle(new DustParticleEffect(color(i * 0.03f), 1.5f), cx, cy, cz,
                        Math.cos(a) * r * 0.09, y * 0.09, Math.sin(a) * r * 0.09);
                }
            }
        },
        // Damage Popups: przy trafieniu nad celownikiem wyskakuje wartosc obrazen (np. -4.0) i unosi sie w gore.
        new Module("Damage Popups", HUD) {
            private final java.util.ArrayList<String> texts = new java.util.ArrayList<>();
            private final java.util.ArrayList<Long> times = new java.util.ArrayList<>();
            private final java.util.ArrayList<Integer> offs = new java.util.ArrayList<>();
            private Entity lastEnt;
            private float lastHp = -1f;
            { enabled = true; hasColor = true; colorIndex = 1; }

            @Override public void onTick(MinecraftClient mc) {
                Entity t = ModuleManager.target;
                if (!(t instanceof LivingEntity le) || t.isRemoved()
                    || System.currentTimeMillis() - ModuleManager.targetTime > 5000L) {
                    lastEnt = null;
                    return;
                }
                float hp = le.getHealth();
                if (t == lastEnt && lastHp > hp + 0.01f) {
                    texts.add(String.format("-%.1f", lastHp - hp));
                    times.add(System.currentTimeMillis());
                    offs.add((int) (Math.random() * 40) - 20);
                    if (texts.size() > 8) { texts.remove(0); times.remove(0); offs.remove(0); }
                }
                lastEnt = t;
                lastHp = hp;
            }

            @Override public void onHud(DrawContext ctx, MinecraftClient mc) {
                long now = System.currentTimeMillis();
                int cx = mc.getWindow().getScaledWidth() / 2;
                int cy = mc.getWindow().getScaledHeight() / 2;
                for (int i = texts.size() - 1; i >= 0; i--) {
                    long age = now - times.get(i);
                    if (age > 900L) { texts.remove(i); times.remove(i); offs.remove(i); continue; }
                    float a = 1f - age / 900f;
                    int y = cy - 22 - (int) (age / 900f * 38f);
                    ctx.drawText(mc.textRenderer, texts.get(i), cx + offs.get(i) - mc.textRenderer.getWidth(texts.get(i)) / 2, y,
                        Draw.alpha(0xFF000000 | color(), a), true);
                }
            }
        },
        // Glass Menu: menu ze "szklanym" efektem - rozmyte tlo gry i polprzezroczyste panele.
        new Module("Glass Menu", MISC) {
            { enabled = true; }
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
            { persist = false; setting("FOV", 30f, 10f, 60f, 5f); }
            @Override protected void onEnable() {
                MinecraftClient mc = MinecraftClient.getInstance();
                old = mc.options.getFov().getValue();
                mc.options.getFov().setValue((int) value);
            }
            @Override protected void onDisable() {
                MinecraftClient.getInstance().options.getFov().setValue(old);
            }
        },

        // ---------- MOVEMENT ----------
        // Masz wiadro z woda na pasku: spadasz -> woda sama sie stawia pod Toba, a po ladowaniu zbiera.
        new Module("Auto MLG", MOVEMENT) {
            private int state = 0;
            private int timer = 0;
            private int tries = 0;
            private int cooldown = 0;

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) {
                    state = 0;
                    return;
                }
                if (cooldown > 0) cooldown--;

                if (state == 1) { // czekamy az wyladujemy i zbieramy wode
                    timer++;
                    if (timer > 100) { state = 0; return; }
                    if (timer >= 5 && cooldown == 0 && (me.isOnGround() || me.isTouchingWater())) {
                        BlockPos feet = me.getBlockPos();
                        boolean water = mc.world.getFluidState(feet).getFluid() == Fluids.WATER
                            || mc.world.getFluidState(feet.down()).getFluid() == Fluids.WATER;
                        int b = slotOf(me, Items.BUCKET);
                        if (!water || b == -1 || tries >= 4) { state = 0; return; }
                        useDown(mc, me, b);
                        tries++;
                        cooldown = 4;
                    }
                    return;
                }

                if (me.isOnGround() || me.isTouchingWater() || me.getAbilities().flying || me.isGliding()) return;
                if (cooldown > 0 || me.getVelocity().y > -0.6) return;
                int ws = slotOf(me, Items.WATER_BUCKET);
                if (ws == -1) return;
                if (groundDistance(mc, me) > 2.8) return;
                useDown(mc, me, ws);
                state = 1;
                timer = 0;
                tries = 0;
                cooldown = 5;
            }
        },
        // No Push: inni gracze i moby nie odpychaja Cie (logika w mixinie EntityMixin).
        new Module("No Push", MOVEMENT) { },
        // Speed: szybsze chodzenie. Multiplier = ile razy szybciej niz zwykly sprint. Antycheaty to wykrywaja.
        new Module("Speed", MOVEMENT) {
            { setting("Multiplier", 1.5f, 1.0f, 5.0f, 0.1f); }
            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.currentScreen != null || me.getAbilities().flying || me.isGliding()
                    || me.isTouchingWater() || me.hasVehicle()) return;
                float f = me.input.movementForward;
                float sd = me.input.movementSideways;
                if (f == 0f && sd == 0f) return;
                double yaw = Math.toRadians(me.getYaw());
                double sin = Math.sin(yaw), cos = Math.cos(yaw);
                double mx = sd * cos - f * sin;
                double mz = f * cos + sd * sin;
                double len = Math.sqrt(mx * mx + mz * mz);
                if (len < 1.0E-4) return;
                double speed = 0.2806 * value;
                Vec3d v = me.getVelocity();
                me.setVelocity(mx / len * speed, v.y, mz / len * speed);
            }
        },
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
        // Fast Break: dodatkowe aktualizacje lamania bloku co tick. Speed = ile razy szybciej (1-6).
        // Uwaga: zwykly serwer zatwierdza zlamanie dopiero po ok. 70% normalnego czasu, wiec wartosci > 1.4 maja sens glownie na luznych serwerach.
        new Module("Fast Break", MISC) {
            { setting("Speed", 2f, 1f, 6f, 1f); }
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null || mc.interactionManager == null || mc.currentScreen != null) return;
                if (!mc.options.attackKey.isPressed()) return;
                if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
                int extra = Math.round(value) - 1;
                for (int i = 0; i < extra; i++) {
                    mc.interactionManager.updateBlockBreakingProgress(hit.getBlockPos(), hit.getSide());
                }
            }
        },
        // Mine Through: celownik ignoruje graczy/moby - kopiesz blok za nimi (gracza wtedy nie uderzysz).
        new Module("Mine Through", MISC) {
            @Override public void onPreTick(MinecraftClient mc) {
                if (mc.player == null || mc.currentScreen != null) return;
                HitResult t = mc.crosshairTarget;
                if (t == null || t.getType() != HitResult.Type.ENTITY) return;
                HitResult r = mc.player.raycast(4.5, 1.0f, false);
                if (r.getType() == HitResult.Type.BLOCK) mc.crosshairTarget = r;
            }
        },
        // Hotbar Restore: ustaw pasek jak chcesz i wcisnij H (zapisz). Gdy sie rozsypie, jeden klawisz G przywraca uklad.
        // Auto = 1 przywraca uklad sam, kiedy tylko cos sie zmieni (przedmioty musza byc w ekwipunku).
        new Module("Hotbar Restore", MISC) {
            private int cooldown = 0;
            { enabled = true; setting("Auto", 0f, 0f, 1f, 1f); }

            private String key(ItemStack st) {
                return st.isEmpty() ? "" : st.getItem().getTranslationKey();
            }

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.interactionManager == null) return;
                if (cooldown > 0) cooldown--;

                while (AzbClient.HOTBAR_SAVE != null && AzbClient.HOTBAR_SAVE.wasPressed()) {
                    for (int i = 0; i < 9; i++) HOTBAR[i] = key(me.getInventory().getStack(i));
                    Config.save();
                    me.sendMessage(Text.literal("azbclient: zapisano uklad paska"), true);
                }
                boolean manual = false;
                while (AzbClient.HOTBAR_RESTORE != null && AzbClient.HOTBAR_RESTORE.wasPressed()) manual = true;

                boolean auto = value >= 1f && cooldown == 0 && mc.currentScreen == null;
                if (!manual && !auto) return;
                int moved = restore(mc, me);
                if (manual) {
                    me.sendMessage(Text.literal(moved > 0 ? "azbclient: przywrocono pasek" : "azbclient: pasek juz pasuje do zapisu"), true);
                }
                if (moved > 0) cooldown = 10; else if (auto) cooldown = 20;
            }

            private int restore(MinecraftClient mc, ClientPlayerEntity me) {
                var inv = me.getInventory();
                int moved = 0;
                for (int slot = 0; slot < 9; slot++) {
                    String want = HOTBAR[slot];
                    if (want.isEmpty()) continue;
                    if (key(inv.getStack(slot)).equals(want)) continue;
                    int src = -1;
                    for (int i = 9; i < 36 && src == -1; i++) {
                        if (key(inv.getStack(i)).equals(want)) src = i;
                    }
                    for (int i = 0; i < 9 && src == -1; i++) {
                        if (i == slot) continue;
                        if (key(inv.getStack(i)).equals(want) && !key(inv.getStack(i)).equals(HOTBAR[i])) src = i;
                    }
                    if (src == -1) continue;
                    int slotId = src < 9 ? 36 + src : src;
                    mc.interactionManager.clickSlot(me.playerScreenHandler.syncId, slotId, slot, SlotActionType.SWAP, me);
                    moved++;
                }
                return moved;
            }
        },
        // Auto Armor: sam zaklada brakujace czesci zbroi z ekwipunku (pusty slot na zbroje -> bierze pasujaca czesc).
        new Module("Auto Armor", MISC) {
            private int cooldown = 0;
            private final String[] suffix = { "_helmet", "_chestplate", "_leggings", "_boots" };
            private final EquipmentSlot[] armorSlots = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.interactionManager == null || mc.currentScreen != null) return;
                if (cooldown > 0) { cooldown--; return; }
                var inv = me.getInventory();
                for (int k = 0; k < 4; k++) {
                    if (!me.getEquippedStack(armorSlots[k]).isEmpty()) continue;
                    for (int i = 0; i < 36; i++) {
                        ItemStack st = inv.getStack(i);
                        if (st.isEmpty() || !st.getItem().getTranslationKey().endsWith(suffix[k])) continue;
                        int slotId = i < 9 ? 36 + i : i;
                        mc.interactionManager.clickSlot(me.playerScreenHandler.syncId, slotId, 0, SlotActionType.QUICK_MOVE, me);
                        cooldown = 8;
                        return;
                    }
                }
            }
        },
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
        },
        // Auto Clicker: trzymasz LPM na graczu/mobie, a mod klika w ustawionym tempie (CPS).
        // Stale tempo, bez losowania. Zbyt szybkie klikanie obniza obrazenia (cooldown ataku) i na wielu serwerach daje bana.
        new Module("Auto Clicker", COMBAT) {
            private float acc = 0f;
            { setting("CPS", 8f, 1f, 20f, 1f); }
            @Override public void onTick(MinecraftClient mc) {
                if (mc.player == null || mc.currentScreen != null || !mc.options.attackKey.isPressed()) { acc = 0f; return; }
                if (mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.ENTITY) { acc = 0f; return; }
                acc += value / 20f;
                while (acc >= 1f) {
                    acc -= 1f;
                    KeyBinding.onKeyPressed(InputUtil.fromTranslationKey(mc.options.attackKey.getBoundKeyTranslationKey()));
                }
            }
        },
        // Gdy ktos postawi wode obok Ciebie (nowe zrodlo wody w zasiegu reki) - zbiera ja Twoim wiadrem.
        // Trzymasz pajeczyne i klikasz dzwignie/przycisk: mod sam leje wode (niszczy dzwignie), stawia pajeczyne i zbiera wode.
        new Module("Web Lever", COMBAT) {
            private int state = 0;
            private int timer = 0;
            private int cooldown = 0;
            private boolean lastUse = false;
            private BlockPos lever;

            private boolean isLever(MinecraftClient mc, BlockPos pos) {
                BlockState bs = mc.world.getBlockState(pos);
                return bs.isOf(Blocks.LEVER) || bs.getBlock() instanceof ButtonBlock;
            }

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null || mc.interactionManager == null) {
                    state = 0;
                    return;
                }
                boolean use = mc.options.useKey.isPressed();
                boolean fresh = use && !lastUse;
                lastUse = use;
                if (cooldown > 0) cooldown--;

                if (state == 0) {
                    if (!fresh || mc.currentScreen != null) return;
                    if (!me.getMainHandStack().isOf(Items.COBWEB)) return;
                    if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
                    if (!isLever(mc, hit.getBlockPos())) return;
                    if (slotOf(me, Items.WATER_BUCKET) == -1) return;
                    lever = hit.getBlockPos();
                    state = 1;
                    timer = 0;
                    return;
                }

                timer++;
                if (timer > 100) { state = 0; return; }

                if (state == 1) { // lej wode przy dzwigni
                    int ws = slotOf(me, Items.WATER_BUCKET);
                    if (ws == -1) { state = 0; return; }
                    pickUpWater(mc, me, ws, Vec3d.ofCenter(lever));
                    state = 2;
                    cooldown = 2;
                    return;
                }

                if (state == 2) { // czekaj az woda zniszczy dzwignie, potem stawiaj pajeczyne
                    if (cooldown > 0 || isLever(mc, lever)) return;
                    int cs = slotOf(me, Items.COBWEB);
                    if (cs != -1) {
                        for (Direction d : Direction.values()) {
                            BlockPos nb = lever.offset(d);
                            if (!mc.world.getBlockState(nb).isSolidBlock(mc.world, nb)) continue;
                            Direction face = d.getOpposite();
                            Vec3d hitPos = Vec3d.ofCenter(nb).add(face.getOffsetX() * 0.5, face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
                            if (me.getEyePos().distanceTo(hitPos) > 4.5) continue;
                            int old = me.getInventory().selectedSlot;
                            me.getInventory().selectedSlot = cs;
                            mc.interactionManager.interactBlock(me, Hand.MAIN_HAND, new BlockHitResult(hitPos, face, nb, false));
                            me.getInventory().selectedSlot = old;
                            break;
                        }
                    }
                    state = 3;
                    timer = 0;
                    cooldown = 3;
                    return;
                }

                if (state == 3) { // zbierz woda wiadrem
                    if (cooldown > 0) return;
                    int bs = slotOf(me, Items.BUCKET);
                    if (bs == -1) { state = 0; return; }
                    Vec3d eye = me.getEyePos();
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dy = -2; dy <= 2; dy++) {
                            for (int dz = -2; dz <= 2; dz++) {
                                BlockPos pos = lever.add(dx, dy, dz);
                                if (mc.world.getFluidState(pos).getFluid() != Fluids.WATER) continue;
                                if (eye.distanceTo(Vec3d.ofCenter(pos)) > 4.3) continue;
                                pickUpWater(mc, me, bs, Vec3d.ofCenter(pos));
                                cooldown = 3;
                                return;
                            }
                        }
                    }
                    state = 0;
                }
            }
        },
        new Module("Water Pickup", COMBAT) {
            private final java.util.Set<BlockPos> prev = new java.util.HashSet<>();
            private BlockPos prevBase = null;
            private int cooldown = 0;
            private int ignore = 0;

            @Override public void onTick(MinecraftClient mc) {
                ClientPlayerEntity me = mc.player;
                if (me == null || mc.world == null || mc.interactionManager == null) {
                    prev.clear();
                    prevBase = null;
                    return;
                }
                if (mc.options.useKey.isPressed()) ignore = 12; // Twoja wlasna woda - nie ruszaj
                if (ignore > 0) ignore--;
                if (cooldown > 0) cooldown--;

                BlockPos base = me.getBlockPos();
                java.util.Set<BlockPos> cur = new java.util.HashSet<>();
                for (int dx = -5; dx <= 5; dx++) {
                    for (int dy = -4; dy <= 5; dy++) {
                        for (int dz = -5; dz <= 5; dz++) {
                            BlockPos pos = base.add(dx, dy, dz);
                            if (mc.world.getFluidState(pos).getFluid() == Fluids.WATER) cur.add(pos);
                        }
                    }
                }

                BlockPos fresh = null;
                if (prevBase != null) {
                    Vec3d eye = me.getEyePos();
                    for (BlockPos pos : cur) {
                        if (prev.contains(pos)) continue;
                        if (!inWindow(pos, prevBase)) continue; // wszedl do okna tylko dlatego, ze sie ruszasz
                        if (eye.distanceTo(Vec3d.ofCenter(pos)) > 4.3) continue;
                        fresh = pos;
                        break;
                    }
                }
                prev.clear();
                prev.addAll(cur);
                prevBase = base;

                if (fresh == null || ignore > 0 || cooldown > 0 || mc.currentScreen != null) return;
                int slot = bucketSlot(me);
                if (slot == -1) return;
                pickUpWater(mc, me, slot, Vec3d.ofCenter(fresh));
                cooldown = 4;
            }
        }

    );

    public static final Module NO_PUSH = find("No Push");
    public static final Module STRETCH = find("Stretched Res");
    public static final Module VIEWMODEL = find("Viewmodel");
    public static final Module CROSSHAIR = find("Crosshair");
    public static final Module NOTIFICATIONS = find("Notifications");
    public static final Module GLASS = find("Glass Menu");

    private static Module find(String n) {
        for (Module m : MODULES) if (m.name.equals(n)) return m;
        return null;
    }
}
