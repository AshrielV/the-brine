package io.github.ashrielv.thebrine.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.mojang.blaze3d.vertex.PoseStack;
import io.github.ashrielv.thebrine.entity.BlazeCooling;
import io.github.ashrielv.thebrine.metal.ZincBlaze;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class LivingEntityRendererMixin {
    /** Makes cold blazes and Flickers shiver the way piglins do. */
    @ModifyReturnValue(method = "isShaking", at = @At("RETURN"))
    private boolean theBrine$shiver(boolean shaking, LivingEntity entity) {
        return shaking || BlazeCooling.isShivering(entity);
    }

    /** Whoever is in the cage of a zinc blaze swings with it. */
    @Inject(method = "setupRotations", at = @At("HEAD"))
    private void theBrine$swing(LivingEntity entity, PoseStack poseStack, float bob, float bodyYaw, float partialTick, float scale, CallbackInfo info) {
        if (!(entity.getVehicle() instanceof ZincBlaze blaze)) return;
        Vec3 lean = blaze.lean(partialTick);
        float angle = (float) lean.length();
        if (angle > 0.001F) poseStack.rotateAround(new Quaternionf().rotationAxis(angle, new Vector3f((float) -lean.z, 0, (float) lean.x).normalize()), 0, entity.getBbHeight() / scale / 2, 0);
    }
}
