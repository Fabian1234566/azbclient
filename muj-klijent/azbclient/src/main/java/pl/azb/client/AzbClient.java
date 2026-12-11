package pl.azb.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class AzbClient implements ClientModInitializer {
    public static KeyBinding FREELOOK;
    public static KeyBinding HOTBAR_SAVE;
    public static KeyBinding HOTBAR_RESTORE;

    @Override
    public void onInitializeClient() {
        Config.load();

        KeyBinding gui = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.azbclient.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.azbclient"));

        FREELOOK = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.azbclient.freelook", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "category.azbclient"));

        HOTBAR_SAVE = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.azbclient.hotbar_save", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_DELETE, "category.azbclient"));
        HOTBAR_RESTORE = KeyBindingHelper.registerKeyBinding(
            new KeyBinding("key.azbclient.hotbar_restore", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT, "category.azbclient"));

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            for (Module m : ModuleManager.MODULES) if (m.enabled) m.onPreTick(mc);
        });

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (gui.wasPressed()) mc.setScreen(new ClickGui());
            for (Module m : ModuleManager.MODULES) if (m.enabled) m.onTick(mc);
        });

        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (player == client.player) {
                ModuleManager.target = entity;
                ModuleManager.targetTime = System.currentTimeMillis();
                for (Module m : ModuleManager.MODULES) if (m.enabled) m.onHit(client, entity);
            }
            return ActionResult.PASS;
        });

        HudRenderCallback.EVENT.register((ctx, tick) -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            Hud.reset();
            float frameDelta = tick.getTickDelta(true);
            for (Module m : ModuleManager.MODULES) if (m.enabled) m.onFrame(mc, frameDelta);
            for (Module m : ModuleManager.MODULES) if (m.enabled) m.onHud(ctx, mc);
            Notifications.render(ctx, mc);
        });
    }
}
