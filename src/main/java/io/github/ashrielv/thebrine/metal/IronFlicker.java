package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Draws in its rods like any other Flicker, but it takes its time, and what comes out of it lasts for seconds. When nothing happens it helps invar blazes with their fire. */
public class IronFlicker extends MetalFlicker {
    /** Ticks until it starts to flash, until the fire comes, how long that lasts, and until the rods are back. */
    public static final int FLASH = 62, FIRE = 82, BREATH = 70, SETTLE = 14;
    /** Ticks until the bump lands, and until it is over. */
    public static final int BASH = 7, BASH_END = 16;
    static final double RANGE = 8.5, SPREAD = 0.3;
    private static final double TURN = 0.045;
    private static final float DAMAGE = 2;
    private static final int REST = 90;

    private Vec3 direction = Vec3.ZERO;

    public IronFlicker(EntityType<? extends IronFlicker> type, Level level) {
        super(type, level, Metal.IRON);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(0, new FanGoal<>(this));
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.watch(target);
        double reach = 1.1 + (this.getBbWidth() + target.getBbWidth()) / 2;
        switch (this.moves.current()) {
            // It creeps closer while it heats up.
            case BREATH -> {
                if (this.moves.phase() == 0 && distance > 4) this.approach(target, 0.6);
                else this.getNavigation().stop();
            }
            case BASH -> this.getNavigation().stop();
            default -> {
                if (sees && distance < RANGE - 1 && this.isReady()) this.moves.start(Move.BREATH);
                else if (sees && distance < reach && this.moves.idle() && !this.isDoused() && this.rest > 12) this.moves.start(Move.BASH);
                else this.approach(target, 1);
            }
        }
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.FAN) {
            Fan.perform(this, 1, ticks);
            return;
        }
        LivingEntity target = this.getTarget();
        if (move == Move.BASH) {
            if (ticks == BASH && target != null && this.distanceTo(target) < 2.4) {
                Vec3 way = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
                this.push(way.x * 0.25, 0.08, way.z * 0.25);
                if (this.doHurtTarget(target)) this.playSound(Content.IRON_BASH.get(), 0.9F, 1);
            }
            // Its fire still has to recover.
            if (ticks >= BASH_END) this.moves.end();
            return;
        }
        Vec3 wanted = target != null ? Combat.center(target).subtract(this.getEyePosition()).normalize() : this.getLookAngle();
        switch (this.moves.phase()) {
            case 0 -> {
                this.direction = wanted;
                if (ticks == 1) this.playSound(Content.IRON_CHARGE.get(), 1.3F, 0.6F);
                if (ticks >= FLASH && (ticks - FLASH) % 5 == 0) this.playSound(Content.IRON_FLASH.get(), 0.8F, 1 + (ticks - FLASH) * 0.04F);
                if (ticks >= FIRE) this.moves.nextPhase();
            }
            case 1 -> {
                this.direction = Combat.turn(this.direction, wanted, TURN);
                breathe(this, this.direction, ticks, RANGE, SPREAD, DAMAGE, 4);
                if (ticks >= BREATH) this.moves.nextPhase();
            }
            default -> {
                if (ticks >= SETTLE) this.rest(REST);
            }
        }
    }

    /** Fire hurts everyone in it twice per second. The mob faces where it goes. */
    static <T extends PathfinderMob & MetalMob> void breathe(T mob, Vec3 direction, int ticks, double range, double spread, float damage, int seconds) {
        float yaw = (float) (Mth.atan2(direction.z, direction.x) * Mth.RAD_TO_DEG) - 90;
        mob.getLookControl().setLookAt(mob.getEyePosition().add(direction.scale(10)));
        mob.setYHeadRot(yaw);
        mob.setYRot(yaw);
        mob.yBodyRot = yaw;
        mob.setXRot((float) -(Math.asin(direction.y) * Mth.RAD_TO_DEG));
        if (ticks % 5 == 0) mob.playSound(Content.IRON_BREATH.get(), 1.1F, 0.8F + mob.getRandom().nextFloat() * 0.2F);
        // The front of the fire needs a moment to get there.
        double front = Math.min(ticks * 0.8 + 1, range);
        if (ticks % 5 == 0) Combat.cone(mob, mob.getEyePosition(), direction, front, spread, entity -> Combat.scorch(entity, mob, mob, damage, seconds));
    }

    /** What the fire looks like, for clients. */
    static <T extends PathfinderMob & MetalMob> void blow(T mob, double range, double spread, int count) {
        Vec3 direction = mob.getLookAngle(), from = mob.getEyePosition().add(direction.scale(0.45)).add(0, -0.05, 0);
        for (int i = 0; i < count; i++) {
            Vec3 way = direction.add(mob.getRandom().nextGaussian() * spread * 0.42, mob.getRandom().nextGaussian() * spread * 0.42, mob.getRandom().nextGaussian() * spread * 0.42).normalize();
            double speed = range / 11 * (0.8 + mob.getRandom().nextDouble() * 0.4);
            Vec3 at = from.add(way.scale(mob.getRandom().nextDouble() * speed));
            mob.level().addParticle(new Glint(Content.FIRE_BREATH.get(), Metal.IRON.flame, 0xFFF6DC, (float) range / 8), at.x, at.y, at.z, way.x * speed, way.y * speed, way.z * speed);
        }
    }

    @Override
    protected void show() {
        Fan.show(this, 1);
        if (this.moves.is(Move.BREATH) && this.moves.phase() == 1) blow(this, RANGE, SPREAD, 26);
    }

    @Override
    protected float spinSpeed() {
        return super.spinSpeed() * 0.8F;
    }
}
