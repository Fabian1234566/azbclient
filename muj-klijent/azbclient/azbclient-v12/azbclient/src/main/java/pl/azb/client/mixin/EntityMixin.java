package pl.azb.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.azb.client.Module;
import pl.azb.client.ModuleManager;

@Mixin(Entity.class)
public class EntityMixin {
    // No Push: Twoj gracz nie jest odpychany przez inne byty.
    @Inject(method = "pushAwayFrom", at = @At("HEAD"), cancellable = true, require = 0)
    private void azb$noPush(Entity other, CallbackInfo ci) {
        Module m = ModuleManager.NO_PUSH;
        if (m == null || !m.enabled) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && ((Object) this == mc.player || other == mc.player)) {
            ci.cancel();
        }
    }
}
