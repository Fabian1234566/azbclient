package pl.azb.client.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import pl.azb.client.Module;
import pl.azb.client.ModuleManager;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
    // Stretched Res: rozciaga obraz tak, jakby gra byla w innym formacie (np. 4:3).
    @Inject(method = "getBasicProjectionMatrix", at = @At("RETURN"), cancellable = true, require = 0)
    private void azb$stretch(float fov, CallbackInfoReturnable<Matrix4f> cir) {
        Module m = ModuleManager.STRETCH;
        if (m == null || !m.enabled) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        int w = mc.getWindow().getFramebufferWidth();
        int h = mc.getWindow().getFramebufferHeight();
        if (w <= 0 || h <= 0) return;
        float aspect = (float) w / (float) h;
        float factor = aspect / Math.max(0.3f, m.value);
        cir.setReturnValue(cir.getReturnValue().scale(factor, 1.0f, 1.0f));
    }
}
