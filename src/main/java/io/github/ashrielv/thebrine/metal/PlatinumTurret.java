package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Its head comes up out of the cage as long as there is somebody to shoot at. It slams the rods below it together for a flash of light like a Flicker.
 * If it is fueled, its rods come along, and it burns a line through everything like it does when it is free.
 */
public final class PlatinumTurret extends Turret {
    public static final double RANGE = 15;
    /** Ticks that its head takes to come up, and how long it stays there after it has seen the last one. */
    public static final int RISE = 14;
    private static final int LINGER = 40;
    private static final int REST = 40;
    /** Where its head is then, if the pylon stands on the ground. */
    private static final Vec3 HEAD = new Vec3(0.5, 1.5, 0.5);
    /** When the beam is over, and when its rods are back. */
    private static final int DONE = PlatinumBlaze.FIRE + PlatinumBlaze.SHINE, FOLDED = DONE + PlatinumBlaze.FOLD;

    private boolean up, strong;
    private int height, heightO;
    /** Where it looks or where its light ends, seen from its head. */
    private Vec3 aim = new Vec3(0, 0, -1), aimO = this.aim, told = this.aim;
    // Only on servers.
    private int rest, unseen;
    private Vec3 direction = Vec3.ZERO;

    public PlatinumTurret(Pylon pylon) {
        super(pylon);
    }

    @Override
    public boolean work(ServerLevel level, boolean fueled) {
        Vec3 head = this.outside(level, this.head());
        PlatinumBlaze self = this.self(level, PlatinumBlaze.class, head);
        if (self == null) return false;
        this.look(level, head, RANGE);
        LivingEntity target = this.target();
        this.unseen = target != null ? 0 : this.unseen + 1;
        boolean up = target != null || this.ticks >= 0 || this.up && this.unseen < LINGER;
        if (up != this.up) {
            this.up = up;
            this.spread();
            play(level, head, up ? SoundEvents.BLAZE_AMBIENT : SoundEvents.BLAZE_BURN, 0.8F, up ? 1.3F : 0.8F);
        }
        this.height = Mth.clamp(this.height + (up ? 1 : -1), 0, RISE);
        if (target != null) this.point(level, Combat.center(target).subtract(head));
        if (this.rest > 0) this.rest--;
        if (this.ticks >= 0) {
            this.ticks++;
            if (this.strong) this.shine(level, self, head, target);
            else this.flash(level, self, head, target);
        } else if (target != null && this.height == RISE && this.rest <= 0) {
            this.ticks = 0;
            this.strong = fueled;
            this.direction = Combat.center(target).subtract(head).normalize();
            this.spread();
        }
        return up || this.height > 0;
    }

    /** What a Flicker does. */
    private void flash(ServerLevel level, PlatinumBlaze self, Vec3 head, @Nullable LivingEntity target) {
        if (this.ticks <= PlatinumFlicker.AIMED && target != null) this.direction = Combat.center(target).subtract(head).normalize();
        if (this.ticks == PlatinumFlicker.SLAM) play(level, head, Content.PLATINUM_SLAM.get(), 1.2F, 1);
        if (this.ticks == PlatinumFlicker.FIRE) {
            play(level, head, Content.PLATINUM_FLASH.get(), 2, 1);
            this.burn(level, self, head, PlatinumFlicker.DAMAGE);
        }
        if (this.ticks >= PlatinumFlicker.END) this.stop(PlatinumFlicker.REST);
    }

    /** What it does when it is free. */
    private void shine(ServerLevel level, PlatinumBlaze self, Vec3 head, @Nullable LivingEntity target) {
        Vec3 wanted = target == null ? this.direction : Combat.center(target).subtract(head).normalize();
        if (this.ticks == 2) play(level, head, Content.PLATINUM_UNFOLD.get(), 1.3F, 1);
        if (this.ticks == PlatinumBlaze.SNAP) play(level, head, Content.PLATINUM_SLAM.get(), 1.5F, 0.8F);
        if (this.ticks == PlatinumBlaze.FIRE) play(level, head, Content.PLATINUM_FLASH.get(), 2, 0.7F);
        if (this.ticks <= PlatinumBlaze.FIRE) this.direction = wanted;
        if (this.ticks >= PlatinumBlaze.FIRE && this.ticks < DONE) {
            this.direction = Combat.turn(this.direction, wanted, PlatinumBlaze.TURN);
            this.burn(level, self, head, PlatinumBlaze.DAMAGE);
            if ((this.ticks - PlatinumBlaze.FIRE) % 8 == 0) play(level, head, Content.PLATINUM_SHINE.get(), 1.4F, 1);
        }
        if (this.ticks >= FOLDED) this.stop(REST);
    }

    private void burn(ServerLevel level, PlatinumBlaze self, Vec3 head, float damage) {
        HitResult hit = Combat.ray(self, head, this.direction, RANGE + 1);
        boolean someone = hit instanceof EntityHitResult;
        Vec3 end = someone ? head.add(this.direction.scale(Combat.center(((EntityHitResult) hit).getEntity()).distanceTo(head))) : hit.getLocation();
        this.aim = this.inside(level, end).subtract(this.head());
        this.spread();
        if (someone && ((EntityHitResult) hit).getEntity() instanceof LivingEntity entity) entity.hurt(self.damageSources().source(Content.LIGHT, self), damage);
    }

    private void stop(int rest) {
        this.ticks = -1;
        this.rest = rest;
        this.spread();
    }

    /** Lets clients know where it looks, but not about every little change. */
    private void point(ServerLevel level, Vec3 way) {
        if (this.isShining()) return;
        this.aim = this.turnInside(level, way);
        if ((level.getGameTime() & 1) != 0 || this.aim.distanceToSqr(this.told) < 0.01) return;
        this.told = this.aim;
        this.spread();
    }

    private boolean isShining() {
        return this.strong ? this.ticks >= PlatinumBlaze.FIRE && this.ticks < DONE + 5 : this.ticks >= PlatinumFlicker.FIRE && this.ticks <= PlatinumFlicker.DARK;
    }

    @Override
    public boolean pause(ServerLevel level, boolean free) {
        if (this.up || this.ticks >= 0) {
            this.lookAway();
            this.up = false;
            this.stop(REST);
        }
        this.height = free ? Math.max(this.height - 1, 0) : 0;
        return this.height > 0;
    }

    // What clients see

    @Override
    public void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeBoolean(this.up);
        buffer.writeBoolean(this.strong);
        this.writeTicks(buffer);
        buffer.writeVector3f(this.aim.toVector3f());
    }

    @Override
    public void read(RegistryFriendlyByteBuf buffer) {
        this.up = buffer.readBoolean();
        this.strong = buffer.readBoolean();
        boolean shone = this.isShining();
        this.readTicks(buffer);
        this.told = new Vec3(buffer.readVector3f());
        // Light does not have to travel there first.
        if (this.isShining() && !shone) this.aim = this.aimO = this.told;
    }

    @Override
    public void watch(boolean fueled) {
        super.watch(fueled);
        this.heightO = this.height;
        this.height = Mth.clamp(this.height + (this.up ? 1 : -1), 0, RISE);
        if (this.ticks >= 0) this.ticks++;
        this.aimO = this.aim;
        this.aim = this.isShining() ? this.told : this.aim.lerp(this.told, 0.4);
        Level level = this.pylonLevel();
        if (level == null || this.beamPower(0) < 0.5F) return;
        Vec3 at = Vec3.atLowerCornerOf(this.pos()).add(this.head()).add(this.aim), back = this.aim.normalize().scale(-0.12);
        for (int i = 0; i < 4; i++) level.addParticle(Glint.glow(Metal.PLATINUM, 0.8F), at.x, at.y, at.z, back.x + level.random.nextGaussian() * 0.09, back.y + level.random.nextGaussian() * 0.09, back.z + level.random.nextGaussian() * 0.09);
    }

    /** Where its head is when it has come out, seen from the corner of the block. */
    public Vec3 head() {
        return this.place(HEAD);
    }

    /** How far its head has come up, from 0 to 1. */
    public float height(float partialTick) {
        return Mth.lerp(partialTick, this.heightO, this.height) / RISE;
    }

    /** Whether its attack is the one with all of its rods up there. */
    public boolean isStrong() {
        return this.strong;
    }

    /** Where it looks or where its light ends, seen from its head. */
    public Vec3 aim(float partialTick) {
        return this.aimO.lerp(this.aim, partialTick);
    }

    /** How bright its light is, from 0 to 1. */
    public float beamPower(float partialTick) {
        float ticks = this.ticks(partialTick);
        if (this.strong) return ticks < PlatinumBlaze.FIRE ? 0 : ticks < DONE ? Math.min((ticks - PlatinumBlaze.FIRE + 1) / 5, 1) : Math.max(0, 1 - (ticks - DONE) / 5);
        if (ticks < PlatinumFlicker.FIRE || ticks > PlatinumFlicker.DARK) return 0;
        float left = 1 - (ticks - PlatinumFlicker.FIRE) / (PlatinumFlicker.DARK - PlatinumFlicker.FIRE);
        return Math.min((ticks - PlatinumFlicker.FIRE + 0.5F) * 1.5F, 1) * left * (2 - left);
    }

    @Override
    public AABB extent() {
        AABB box = this.mount().box(new AABB(-1, 0, -1, 2, 3, 2));
        return this.beamPower(0) > 0 ? box.expandTowards(this.aim) : box;
    }
}
