package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.ai.flicker.LavaNavigation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Lives in a cube of force and pushes others around with that: into walls, off cliffs, or from above straight into the ground. It flies, and
 * only ever along the axes of the world.
 */
public class ConstantanFlicker extends MetalFlicker {
    /** What its shield can take, and how large it is. */
    public static final float SHIELD = 20;
    public static final double SIZE = 1.9;
    /** The push: ticks until it rushes off, and from when on nothing changes its direction any more. */
    public static final int WINDUP = 16, SET = 10, BRAKE = 10;
    /** Without its shield: how long it lies there, how long it takes to get up, to shake its head, and to squeeze itself until there is a new one. */
    public static final int LIES = 40, RISES = 28, SHAKES = 28, SQUEEZES = 18;
    /** Blocks per tick while it rushes. */
    private static final double RUSH = 0.42;
    /** The same at the end of a fall, and for how far it can step aside in a tick before that. */
    private static final double PLUNGE = 0.85, AIM = 0.17;
    /** How far it pushes somebody, and from how far away it does that. */
    private static final double PUSH = 9, RANGE = 9;
    /** From where it would like to begin, or if there is no room for that, from how close: behind somebody, and above their head. */
    private static final double[] DISTANCES = {3.6, 2.4}, HEIGHTS = {3.4, 1.6};
    /** Blocks per tick on its way back from a wall, or up from the ground, and those of whom it has let go of. */
    private static final double RETREAT = 0.2, LIFT = 0.3, ESCAPE = 0.14;
    /** How much it likes to bury somebody. Any wall or cliff around is better, so this is for places in the open. */
    private static final double BURIAL = 0.35;
    /** For how long it presses somebody into a wall at most. */
    private static final int PRESS = 60, REST = 45;
    /** As deep as this counts as a cliff. */
    private static final int CLIFF = 4;
    /** How many ticks it takes at most to get to the right side of somebody. */
    private static final int PATIENCE = 90;
    private static final EntityDataAccessor<Direction> HEADING = SynchedEntityData.defineId(ConstantanFlicker.class, EntityDataSerializers.DIRECTION);
    @Nullable
    private ForceField shield;
    private double left;
    /** The way that it would like to push next. */
    @Nullable
    private Direction plan;
    private int planned, waited, free;
    private boolean retreats;
    /** Those that it has pushed into a wall, or into the ground. */
    private List<LivingEntity> stuck = List.of();

    public ConstantanFlicker(EntityType<? extends ConstantanFlicker> type, Level level) {
        super(type, level, Metal.CONSTANTAN);
        this.moveControl = new AxisControl(this);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(HEADING, Direction.NORTH);
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new AxisNavigation(this, level);
    }

    private AxisControl line() {
        return (AxisControl) this.moveControl;
    }

    // Its shield

    @Nullable
    public ForceField shield() {
        return this.shield != null && this.shield.stands() ? this.shield : null;
    }

    /** Its shield is gone, and with it all of its strength. */
    void onShattered() {
        this.shield = null;
        if (!this.isAlive() || this.isDoused()) return;
        this.getNavigation().stop();
        this.stuck.forEach(this::unearth);
        this.stuck = List.of();
        this.setDeltaMovement(0, Math.min(this.getDeltaMovement().y, 0), 0);
        this.moves.start(Move.DAZE);
        this.playSound(Content.CONSTANTAN_FAINT.get(), 1, 1);
    }

    /** Whether it has no fire at the moment. */
    public boolean isOut() {
        return this.moves.is(Move.DAZE) && this.moves.phase() < 3;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Whatever comes from somewhere has to get through that first, and so does lightning.
        ForceField shield = this.level().isClientSide ? null : this.shield();
        if (shield != null && (source.getSourcePosition() != null || source.is(Content.CANNOT_HURT_FORCE_FIELDS)) && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return shield.hurt(source, amount);
        return super.hurt(source, amount);
    }

    @Override
    public void setDoused(boolean doused) {
        super.setDoused(doused);
        if (doused && this.shield != null) this.shield.fade();
        // Then it has to walk like everybody else.
        if (doused == this.navigation instanceof AxisNavigation) this.navigation = doused ? new LavaNavigation(this, this.level()) : new AxisNavigation(this, this.level());
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!this.level().isClientSide) this.stuck.forEach(this::unearth);
        super.remove(reason);
    }

    @Override
    protected void serverTick(ServerLevel level) {
        super.serverTick(level);
        // One that is new here, or has just been lit again, only has to squeeze.
        if (this.shield() == null && this.moves.idle() && !this.isDoused()) this.moves.start(Move.DAZE, 3);
    }

    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || this.moves.is(Move.DAZE);
    }

    @Override
    protected boolean floatsDown() {
        return !this.isOut();
    }

    // Getting around

    /** Whether it moves through the air. Without its fire it lies on the ground, or walks there. */
    boolean flies() {
        return !this.isDoused() && !this.isOut() && !this.isPassenger();
    }

    @Override
    protected double getDefaultGravity() {
        return this.flies() ? 0 : super.getDefaultGravity();
    }

    /** Whether an enemy is so close below that it would come down on them. */
    boolean wouldLandOn(double height) {
        AABB box = this.getBoundingBox().inflate((SIZE - this.getBbWidth()) / 2, 0, (SIZE - this.getBbWidth()) / 2).expandTowards(0, -Math.min(height, 6), 0);
        return !this.level().getEntitiesOfClass(LivingEntity.class, box, other -> other != this && BronzeFlicker.isEnemy(this, other)).isEmpty();
    }

    /** Whether it fits through there on a straight line. */
    private boolean isFree(Vec3 from, Vec3 to) {
        return this.level().noBlockCollision(this, this.getBoundingBox().move(from.subtract(this.position())).expandTowards(to.subtract(from)).deflate(0.05));
    }

    // Where to push somebody

    /** Which way it pushes, or is going to. */
    public Direction heading() {
        return this.entityData.get(HEADING);
    }

    private Vec3 way() {
        return Vec3.atLowerCornerOf(this.heading().getNormal());
    }

    private boolean isPressing(int from, int to) {
        return this.heading() == Direction.DOWN && this.moves.is(Move.RAM) && this.moves.phase() >= from && this.moves.phase() <= to;
    }

    /** Whether its shield takes whoever is below down into the ground. */
    boolean plunges() {
        return this.isPressing(1, 2);
    }

    /** Whether its shield takes them out of there again. */
    boolean pulls() {
        return this.isPressing(3, 3);
    }

    /** How badly it ends for somebody who is pushed this way, from 0 to about 1. */
    private double peril(LivingEntity target, Direction side) {
        Level level = this.level();
        if (side == Direction.DOWN) return isSoft(level, target) ? BURIAL : 0;
        Vec3 way = Vec3.atLowerCornerOf(side.getNormal());
        double y = target.getY();
        for (double far = 0.5; far <= PUSH - 2; far += 0.5) {
            Vec3 at = target.position().add(way.scale(far));
            BlockPos feet = BlockPos.containing(at.x, y + 0.1, at.z), eyes = BlockPos.containing(at.x, y + target.getEyeHeight(), at.z);
            BlockState wall = level.getBlockState(eyes);
            if (wall.isSuffocating(level, eyes)) return 1 - far * 0.07;
            if (!level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()) {
                if (!level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty()) return 0;
                y = feet.getY() + 1;
                continue;
            }
            int drop = 0;
            BlockPos below = feet;
            while (drop < CLIFF && level.getBlockState(below).getCollisionShape(level, below).isEmpty() && level.getBlockState(below.below()).getCollisionShape(level, below.below()).isEmpty() && level.getFluidState(below).isEmpty()) {
                below = below.below();
                drop++;
            }
            if (level.getFluidState(below).is(FluidTags.LAVA) && !target.fireImmune()) return 1.05 - far * 0.07;
            if (drop >= CLIFF) return 1.1 - far * 0.07;
            y -= drop;
        }
        return 0;
    }

    /** Whether there is enough ground below somebody to bury them in, and no hole below that. */
    private static boolean isSoft(Level level, LivingEntity target) {
        BlockPos ground = BlockPos.containing(target.getX(), target.getY() - 0.1, target.getZ());
        for (int i = 0; i < 2 && level.getBlockState(ground).getCollisionShape(level, ground).isEmpty(); i++) ground = ground.below();
        int deep = Mth.ceil(target.getBbHeight());
        for (int i = 0; i < deep; i++) if (!level.getBlockState(ground.below(i)).isSuffocating(level, ground.below(i))) return false;
        return ground.getY() - deep > level.getMinBuildHeight();
    }

    /** Where it has to be to push them that way, or null if there is no room. */
    @Nullable
    private Vec3 start(LivingEntity target, Direction side) {
        Vec3 way = Vec3.atLowerCornerOf(side.getNormal()), at = target.position();
        if (side == Direction.DOWN) {
            Vec3 top = at.add(0, target.getBbHeight() + 0.1, 0);
            for (double high : HEIGHTS) if (this.isFree(top, top.add(0, high, 0))) return top.add(0, high, 0);
            return null;
        }
        for (double far : DISTANCES) if (this.isFree(at.add(way.scale(-far)).add(0, 0.05, 0), at.add(0, 0.05, 0))) return at.subtract(way.scale(far));
        return null;
    }

    private void plan(LivingEntity target) {
        Vec3 direct = target.position().subtract(this.position()).multiply(1, 0, 1).normalize();
        this.plan = null;
        this.planned = this.tickCount;
        double best = -9;
        for (Direction side : Direction.values()) {
            if (side == Direction.UP || this.start(target, side) == null) continue;
            // It would rather not go all the way around somebody, and not do the same thing all the time.
            double effort = side == Direction.DOWN ? this.heading() == Direction.DOWN ? 0.5 : 0.1 : (1 - Vec3.atLowerCornerOf(side.getNormal()).dot(direct)) * 0.25;
            double worth = this.peril(target, side) - effort + this.random.nextDouble() * 0.15;
            if (worth <= best) continue;
            best = worth;
            this.plan = side;
        }
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (!this.moves.idle()) return;
        this.watch(target);
        if (this.shield() == null || distance > RANGE || !sees && distance > SIZE * 2) {
            this.plan = null;
            this.waited = 0;
            this.approach(target, 1.1);
            return;
        }
        if (this.plan == null || this.tickCount - this.planned > 50) this.plan(target);
        Vec3 start = this.plan == null ? null : this.start(target, this.plan);
        if (start == null) {
            this.plan = null;
            this.approach(target, 1.1);
            return;
        }
        if (this.isReady() && this.isInPlace(target)) {
            this.entityData.set(HEADING, this.plan);
            this.plan = null;
            this.waited = 0;
            this.getNavigation().stop();
            this.moves.start(Move.RAM);
            this.playSound(Content.CONSTANTAN_SQUEEZE.get(), 0.9F, 1.05F);
        } else if (++this.waited > PATIENCE) {
            this.plan = null;
            this.waited = 0;
        } else this.go(target, start);
    }

    /** Whether somebody is right in front of it, seen in the direction of its plan. */
    private boolean isInPlace(LivingEntity target) {
        Vec3 off = target.position().subtract(this.position());
        if (this.plan == Direction.DOWN) return Math.abs(off.x) < 0.6 && Math.abs(off.z) < 0.6 && off.y < -target.getBbHeight() - 0.8;
        double ahead = off.dot(Vec3.atLowerCornerOf(this.plan.getNormal())), beside = Math.abs(off.get(this.plan.getClockWise().getAxis()));
        return ahead > 1.6 && ahead < RANGE && beside < 0.6 && off.y > -1 && off.y < 1.2 && this.isFree(this.position().add(0, 0.05, 0), this.position().add(Vec3.atLowerCornerOf(this.plan.getNormal()).scale(ahead)).add(0, 0.05, 0));
    }

    /** To where it can begin. If somebody is in between, over them. */
    private void go(LivingEntity target, Vec3 start) {
        Vec3 at = this.position(), to = start;
        double top = target.getY() + target.getBbHeight() + 0.25, wide = (SIZE + target.getBbWidth()) / 2 + 0.1;
        AABB there = new AABB(at.x, 0, at.z, to.x, 1, to.z).inflate(wide, 0, wide);
        boolean past = there.contains(target.getX(), 0.5, target.getZ());
        if (past && Math.abs(at.x - to.x) + Math.abs(at.z - to.z) > 0.3) {
            // Up, across, and only then down again.
            if (at.y < top) to = new Vec3(at.x, top + 0.1, at.z);
            else to = new Vec3(to.x, Math.max(at.y, to.y), to.z);
        }
        boolean open = this.isFree(at.add(0, 0.05, 0), new Vec3(to.x, Math.max(at.y, to.y) + 0.05, to.z)) && !this.line().isStuck();
        if (open) this.line().head(to, this.plan == Direction.DOWN ? 1.7 : 1.5);
        else if (this.getNavigation().isDone() || this.tickCount % 10 == 0) this.getNavigation().moveTo(start.x, start.y, start.z, 1.5);
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.RAM)) this.stopRam();
        this.plan = null;
    }

    private void stopRam() {
        this.stuck.forEach(this::unearth);
        this.stuck = List.of();
        this.rest(REST);
    }

    /** Nobody stays below the ground for good. */
    private void unearth(LivingEntity other) {
        if (this.heading() != Direction.DOWN || !other.isAlive() || this.level().noBlockCollision(other, other.getBoundingBox().deflate(0.01))) return;
        for (double up = 0.25; up <= 4; up += 0.25) {
            if (!this.level().noBlockCollision(other, other.getBoundingBox().move(0, up, 0).deflate(0.01))) continue;
            other.teleportTo(other.getX(), other.getY() + up, other.getZ());
            return;
        }
    }

    private boolean isWallAhead() {
        return Cage.clip(this, this.position().add(0, 1.3, 0), this.way(), SIZE / 2 + RUSH * 0.6).getType() != HitResult.Type.MISS;
    }

    /** Whether there is a step in front of it that it can get over. */
    private boolean isStepAhead() {
        Vec3 ahead = this.way().scale(0.7), low = this.position().add(0, 0.05, 0);
        return !this.isFree(low, low.add(ahead)) && this.isFree(low.add(0, 1.05, 0), low.add(0, 1.05, 0).add(ahead)) && this.isFree(low, low.add(0, 1.05, 0));
    }

    private void face() {
        if (this.heading().getAxis().isVertical()) return;
        this.setYRot(Mth.approachDegrees(this.getYRot(), this.heading().toYRot(), 24));
        this.yBodyRot = this.yHeadRot = this.getYRot();
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        if (move == Move.DAZE) this.recover(level, ticks);
        else if (move == Move.RAM) this.ram(level, ticks);
    }

    private void ram(ServerLevel level, int ticks) {
        LivingEntity target = this.getTarget();
        if (this.shield() == null) {
            this.stopRam();
            return;
        }
        boolean down = this.heading() == Direction.DOWN;
        this.face();
        switch (this.moves.phase()) {
            case 0 -> {
                this.line().dash(target != null && ticks < SET ? this.aim(target) : Vec3.ZERO);
                if (ticks < WINDUP) return;
                this.left = PUSH + (target == null ? 0 : Math.min(this.distanceTo(target), RANGE));
                this.stuck = List.of();
                this.playSound(Content.CONSTANTAN_RUSH.get(), 1.2F, 0.95F + this.random.nextFloat() * 0.1F);
                this.moves.nextPhase();
            }
            case 1 -> {
                double pace = down ? Math.min(RUSH + ticks * 0.06, PLUNGE) : RUSH;
                this.line().dash(!down && this.isStepAhead() ? new Vec3(0, 0.35, 0) : this.way().scale(pace));
                this.left -= pace;
                Vec3 off = target == null ? Vec3.ZERO : target.position().subtract(this.position());
                boolean wall = down ? ticks > 1 && this.verticalCollisionBelow : this.isWallAhead();
                // Nobody left in front of it.
                boolean past = !down && (target == null || off.dot(this.way()) < -1 || off.y < -1.5);
                if (!wall && !past && this.left > 0) return;
                this.line().dash(Vec3.ZERO);
                this.setDeltaMovement(Vec3.ZERO);
                this.free = 0;
                this.retreats = wall;
                this.moves.nextPhase();
                if (!wall) this.moves.nextPhase();
                else this.playSound(Content.CONSTANTAN_HIT.get(), 1, down ? 0.7F : 0.85F);
                if (wall && down) this.dust(level);
            }
            case 2 -> {
                this.line().dash(down ? new Vec3(0, -0.05, 0) : Vec3.ZERO);
                // As long as somebody is in between.
                List<LivingEntity> held = level.getEntitiesOfClass(LivingEntity.class, this.shield.getBoundingBox().inflate(0.4), other -> other.isInWall() && this.shield.touches(other));
                if (!held.isEmpty()) this.stuck = held;
                this.free = held.isEmpty() ? this.free + 1 : 0;
                if (this.free > 8 || ticks >= PRESS) this.moves.nextPhase();
            }
            default -> {
                // Straight back, and whoever is in there gets out. Players get out of walls by themselves, but not out of the ground.
                this.line().dash(this.retreats ? this.way().scale(down ? -LIFT : -RETREAT) : Vec3.ZERO);
                if (this.retreats && !down) for (LivingEntity other : this.stuck) {
                    Vec3 movement = other.getDeltaMovement(), way = this.way();
                    if (!(other instanceof Player) && other.isInWall()) other.setDeltaMovement(-way.x * ESCAPE, movement.y, -way.z * ESCAPE);
                }
                if (ticks >= (down && !this.stuck.isEmpty() ? BRAKE + 4 : BRAKE)) this.stopRam();
            }
        }
    }

    /** One more step to the side while it winds up, so that they are right in front of it. */
    private Vec3 aim(LivingEntity target) {
        Vec3 off = target.position().subtract(this.position());
        Direction.Axis best = null;
        for (Direction.Axis axis : Direction.Axis.values()) {
            if (axis == this.heading().getAxis() || axis == Direction.Axis.Y && Math.abs(off.y) < 0.3) continue;
            if (best == null || Math.abs(off.get(axis)) > Math.abs(off.get(best))) best = axis;
        }
        double step = best == null ? 0 : Mth.clamp(off.get(best), -AIM, AIM);
        return best == null ? Vec3.ZERO : new Vec3(best == Direction.Axis.X ? step : 0, best == Direction.Axis.Y ? step : 0, best == Direction.Axis.Z ? step : 0);
    }

    private void dust(ServerLevel level) {
        BlockPos ground = BlockPos.containing(this.getX(), this.getY() - 0.2, this.getZ());
        BlockState state = level.getBlockState(ground);
        if (state.isAir()) return;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), this.getX(), this.getY() + 0.1, this.getZ(), 40, 0.7, 0.05, 0.7, 0.15);
        level.playSound(null, ground, state.getSoundType(level, ground, this).getBreakSound(), this.getSoundSource(), 1, 0.7F);
    }

    private void recover(ServerLevel level, int ticks) {
        switch (this.moves.phase()) {
            case 0 -> {
                if (ticks == 8) level.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 0.3, this.getZ(), 6, 0.2, 0.1, 0.2, 0.01);
                if (ticks >= LIES) this.moves.nextPhase();
            }
            case 1 -> {
                if (ticks >= RISES) this.moves.nextPhase();
            }
            case 2 -> {
                if (ticks == 4 || ticks == 12 || ticks == 20) this.playSound(Content.CONSTANTAN_RATTLE.get(), 0.6F, 0.9F + this.random.nextFloat() * 0.2F);
                if (ticks >= SHAKES) this.moves.nextPhase();
            }
            default -> {
                if (ticks == 1) this.playSound(Content.CONSTANTAN_SQUEEZE.get(), 1, 1);
                if (ticks < SQUEEZES) return;
                this.shield = ForceField.bubble(level, this, SIZE, SHIELD);
                this.jolt();
                level.sendParticles(this.flame(), this.getX(), this.getY(0.5), this.getZ(), 12, 0.2, 0.3, 0.2, 0.03);
                this.rest(12);
            }
        }
    }

    // Looks

    @Override
    protected void smoke() {
        if (!this.isOut()) {
            super.smoke();
            return;
        }
        if (this.random.nextInt(4) == 0) this.addParticle(ParticleTypes.SMOKE, 0.02);
    }

    @Override
    protected float spinSpeed() {
        return this.isOut() ? 0 : this.moves.is(Move.DAZE) ? 2 : this.moves.is(Move.RAM) ? this.moves.phase() == 1 ? 0.2F : 0.6F : super.spinSpeed();
    }
}
