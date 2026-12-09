package pl.azb.client.mixin;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.azb.client.Module;
import pl.azb.client.ModuleManager;

@Mixin(InGameHud.class)
public class InGameHudMixin {
    // Crosshair: gdy wlaczony wlasny celownik, chowamy domyslny.
    @Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true, require = 0)
    private void azb$hideVanillaCrosshair(DrawContext context, RenderTickCounter tickCounter, CallbackInfo ci) {
        Module m = ModuleManager.CROSSHAIR;
        if (m != null && m.enabled) ci.cancel();
    }
}
