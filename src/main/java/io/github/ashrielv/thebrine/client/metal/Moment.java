package io.github.ashrielv.thebrine.client.metal;

import io.github.ashrielv.thebrine.metal.MetalMob;
import io.github.ashrielv.thebrine.metal.Move;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Everything that an animation needs to know about a frame. */
final class Moment {
    final Pose pose;
    final Motion motion;
    final Move move;
    final int phase;
    /** Ticks since it spawned, since the phase began and since the move began, and how far the rods have turned. */
    final float age, ticks, total, spin;
    final float partialTick;
    /** All of these in radians. */
    final float bodyYaw, headYaw, headPitch;
    /** From 1 to 0 after a blow. */
    final float jolt;
    /** Turns what is ahead of the body to where the head looks. */
    final Quaternionf aim;
    /** Which way the rods trail behind when it moves, in pixels. */
    final float lagX, lagZ;
    /** Ticks it takes to get from what it did before into this. */
    float blend = 6;

    Moment(LivingEntity mob, Pose pose, float age, float headYaw, float headPitch) {
        MetalMob metal = (MetalMob) mob;
        this.pose = pose;
        this.age = age;
        this.partialTick = age - mob.tickCount;
        this.motion = Motion.of(mob, pose.rods, age);
        this.move = metal.moves().current();
        this.phase = metal.moves().phase();
        this.ticks = metal.moves().ticks(this.partialTick);
        this.total = metal.moves().total(this.partialTick);
        this.spin = metal.getSpin(this.partialTick);
        this.jolt = metal.jolt(this.partialTick);
        this.bodyYaw = Mth.rotLerp(this.partialTick, mob.yBodyRotO, mob.yBodyRot) * Mth.DEG_TO_RAD;
        this.headYaw = headYaw * Mth.DEG_TO_RAD;
        this.headPitch = headPitch * Mth.DEG_TO_RAD;
        this.aim = new Quaternionf().rotationYXZ(this.headYaw, this.headPitch, 0);
        double x = mob.getX() - mob.xo, z = mob.getZ() - mob.zo;
        float sin = Mth.sin(this.bodyYaw), cos = Mth.cos(this.bodyYaw);
        this.lagX = this.motion.follow(0, Mth.clamp((float) -(x * cos + z * sin) * 16, -5, 5), 0.3F);
        this.lagZ = this.motion.follow(1, Mth.clamp((float) -(x * sin - z * cos) * 16, -5, 5), 0.3F);
    }

    /** A direction or an offset seen from the head, in the coordinates of the model. */
    Vector3f aimed(float x, float y, float z) {
        return this.aim.transform(new Vector3f(x, y, z));
    }

    /** The angle in the model that points in this direction of the world, counted like atan2(z, x) in both. */
    float inWorld(float angle) {
        return this.bodyYaw - angle;
    }

    /** Moves everything a little, at random. */
    void shake(float strength) {
        for (int i = 0; i < this.pose.parts.length; i++) {
            float seed = this.age * 2.7F + i * 1.9F;
            this.pose.parts[i].move(Mth.sin(seed) * strength, Mth.sin(seed * 1.31F) * strength * 0.6F, Mth.cos(seed * 1.13F) * strength);
        }
    }

    /** The feet of a mob are this far below the origin of its model, in pixels. */
    static final float FEET = 24.016F;

    /** Turns a direction in the world, in blocks, into one in the model. A size of 1 is that of a blaze. */
    Vector3f local(Vec3 way, float size) {
        return new Quaternionf().rotationY(Mth.PI - this.bodyYaw).rotateZ(Mth.PI).conjugate().transform(way.toVector3f()).mul(16 / size);
    }

    void look(float headX, float headY, float headZ) {
        this.pose.head().at(headX, headY, headZ).turn.set(this.aim);
    }
}
