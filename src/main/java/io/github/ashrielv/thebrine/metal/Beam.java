package io.github.ashrielv.thebrine.metal;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/** Keeps track of where the beam of a mob ends, on both sides. */
final class Beam {
    private final Mob mob;
    private final EntityDataAccessor<Vector3f> data;
    private Vec3 end = Vec3.ZERO, endO = Vec3.ZERO;

    Beam(Mob mob, EntityDataAccessor<Vector3f> data) {
        this.mob = mob;
        this.data = data;
    }

    /** Follows what the server says. If the beam was off, it starts right there. */
    void tick(boolean on) {
        Vector3f now = this.mob.getEntityData().get(this.data);
        this.endO = on ? this.end : new Vec3(now);
        this.end = new Vec3(now);
    }

    Vec3 end(float partialTick) {
        return this.endO.lerp(this.end, partialTick);
    }

    /** Shines from its eyes in this direction. Returns whom it meets. */
    @Nullable
    LivingEntity shine(Vec3 direction, double range) {
        HitResult hit = Combat.ray(this.mob, this.mob.getEyePosition(), direction, range);
        Vec3 at = hit instanceof EntityHitResult entity ? Combat.center(entity.getEntity()) : hit.getLocation();
        if (hit instanceof EntityHitResult) at = this.mob.getEyePosition().add(direction.scale(at.distanceTo(this.mob.getEyePosition())));
        this.mob.getEntityData().set(this.data, at.subtract(this.mob.position()).toVector3f());
        return hit instanceof EntityHitResult entity && entity.getEntity() instanceof LivingEntity living ? living : null;
    }
}
