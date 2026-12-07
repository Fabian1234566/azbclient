package pl.azb.client.mixin;

import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import pl.azb.client.Module;
import pl.azb.client.ModuleManager;

@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {

    @Inject(method = "renderFirstPersonItem", at = @At("HEAD"), require = 0)
    private void azb$viewBefore(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                                float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                                VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        Module m = ModuleManager.VIEWMODEL;
        if (m == null || !m.enabled || m.settings.size() < 4) return;
        float sc = m.settings.get(0).value;
        double x = m.settings.get(1).value;
        double y = m.settings.get(2).value;
        double z = m.settings.get(3).value;
        matrices.push();
        matrices.translate(hand == Hand.MAIN_HAND ? x : -x, y, z);
        matrices.scale(sc, sc, sc);
    }

    @Inject(method = "renderFirstPersonItem", at = @At("RETURN"), require = 0)
    private void azb$viewAfter(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand,
                               float swingProgress, ItemStack item, float equipProgress, MatrixStack matrices,
                               VertexConsumerProvider vertexConsumers, int light, CallbackInfo ci) {
        Module m = ModuleManager.VIEWMODEL;
        if (m == null || !m.enabled || m.settings.size() < 4) return;
        matrices.pop();
    }
}
