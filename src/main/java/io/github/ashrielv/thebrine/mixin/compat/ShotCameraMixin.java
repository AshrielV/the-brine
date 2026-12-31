package io.github.ashrielv.thebrine.mixin.compat;

import io.github.ashrielv.thebrine.client.metal.ShotCamera;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The camera goes along with a shot. This comes after everything that has to do with the player, or with the ship that they are on. */
@Mixin(value = Camera.class, priority = 1500)
abstract class ShotCameraMixin {
    @Shadow
    @Final
    private static Vector3f FORWARDS;
    @Shadow
    @Final
    private static Vector3f UP;
    @Shadow
    @Final
    private static Vector3f LEFT;
    @Shadow
    @Final
    private Vector3f forwards;
    @Shadow
    @Final
    private Vector3f up;
    @Shadow
    @Final
    private Vector3f left;
    @Shadow
    @Final
    private Quaternionf rotation;
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    private float roll;
    @Shadow
    private boolean detached;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract float getMaxZoom(float most);

    @Inject(method = "setup", at = @At("TAIL"))
    private void theBrine$follow(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTick, CallbackInfo info) {
        if (!ShotCamera.isActive()) return;
        this.detached = true;
        this.yRot = ShotCamera.yaw();
        this.xRot = ShotCamera.pitch();
        this.roll = 0;
        this.rotation.rotationYXZ((float) Math.PI - this.yRot * Mth.DEG_TO_RAD, -this.xRot * Mth.DEG_TO_RAD, 0);
        FORWARDS.rotate(this.rotation, this.forwards);
        UP.rotate(this.rotation, this.up);
        LEFT.rotate(this.rotation, this.left);
        Vec3 at = ShotCamera.at(partialTick);
        this.setPosition(at);
        float far = Math.min(this.getMaxZoom(ShotCamera.distance()), ShotCamera.distance());
        this.setPosition(at.subtract(new Vec3(this.forwards).scale(far)));
    }
}
