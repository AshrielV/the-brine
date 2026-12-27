package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.data.Game;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Unfolds its rods into three wheels around its head, snaps the inner ones to its temples, sets its head spinning and
 * burns a line through everything with a steady beam that slowly follows its target.
 */
public class PlatinumBlaze extends MetalBlaze implements Beamer {
    private static final EntityDataAccessor<Vector3f> BEAM_END = SynchedEntityData.defineId(PlatinumBlaze.class, EntityDataSerializers.VECTOR3);
    /** Ticks until the wheels stand, until the inner rods strike the head, and until the beam starts. */
    public static final int UNFOLDED = 24, SNAP = 38, FIRE = 54;
    /** How long the beam lasts, and how long the rods take to get back. */
    public static final int SHINE = 90, FOLD = 18;
    public static final double RANGE = 26;
    /** How far the beam can turn in a tick, in radians. Someone who runs around it at a distance gets away. */
    private static final double TURN = 0.022;
    private static final float DAMAGE = 2.5F;
    private static final int REST = 90;

    private final Beam beam = new Beam(this, BEAM_END);
    private Vec3 direction = Vec3.ZERO;
    /** Whether there was a beam at all. If it was interrupted before, there is none that could fade. */
    private boolean shone;

    public PlatinumBlaze(EntityType<? extends PlatinumBlaze> type, Level level) {
        super(type, level, Metal.PLATINUM);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BEAM_END, new Vector3f());
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        this.hover().setAltitude(Math.max(target.getY() + 0.8, this.getY() - 0.5));
        if (this.moves.is(Move.BEAM)) {
            this.getNavigation().stop();
            if (this.moves.phase() == 0) this.watch(target);
            return;
        }
        this.watch(target);
        if (sees && distance < RANGE - 6 && this.isReady()) this.moves.start(Move.BEAM);
        else Footwork.hold(this, target, distance, sees, 9, RANGE - 8, 0.8, 0.3 * ((this.tickCount / 90 & 1) * 2 - 1));
    }

    @Override
    public void standDown() {
        if (this.moves.is(Move.BEAM) && this.moves.phase() < 2) {
            while (this.moves.phase() < 2) this.moves.nextPhase();
        }
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity target = this.getTarget();
        Vec3 wanted = target != null ? Combat.center(target).subtract(this.getEyePosition()).normalize() : this.getLookAngle();
        switch (this.moves.phase()) {
            case 0 -> {
                this.direction = wanted;
                if (ticks == 2) this.playSound(Content.PLATINUM_UNFOLD.get(), 1.3F, 1);
                if (ticks == SNAP) this.playSound(Content.PLATINUM_SLAM.get(), 1.5F, 0.8F);
                if (ticks >= FIRE) {
                    this.playSound(Content.PLATINUM_FLASH.get(), 2, 0.7F);
                    this.shine(0);
                    this.moves.nextPhase();
                }
            }
            case 1 -> {
                this.direction = Combat.turn(this.direction, wanted, TURN);
                this.shine(ticks);
                if (ticks >= SHINE) this.moves.nextPhase();
            }
            default -> {
                if (ticks >= FOLD) this.rest(REST);
            }
        }
    }

    private void shine(int ticks) {
        // The head points where the beam goes, however fast the target is.
        float yaw = (float) (Mth.atan2(this.direction.z, this.direction.x) * Mth.RAD_TO_DEG) - 90;
        this.getLookControl().setLookAt(this.getEyePosition().add(this.direction.scale(10)));
        this.setYHeadRot(yaw);
        this.setYRot(yaw);
        this.yBodyRot = yaw;
        this.setXRot((float) -(Math.asin(this.direction.y) * Mth.RAD_TO_DEG));
        LivingEntity hit = this.beam.shine(this.direction, RANGE);
        if (hit != null) hit.hurt(Game.source(this.level(), Content.LIGHT, this), DAMAGE);
        if (ticks % 8 == 0) this.playSound(Content.PLATINUM_SHINE.get(), 1.4F, 1);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.moves.is(Move.BEAM) || this.moves.phase() == 0) this.shone = false;
        else if (this.moves.phase() == 1) this.shone = true;
        this.beam.tick(this.beamPower(0) > 0);
        if (this.level().isClientSide && this.beamPower(0) > 0.5F) PlatinumFlicker.sparkle(this, this.beam.end(1), 4);
    }

    @Override
    public float beamPower(float partialTick) {
        if (!this.moves.is(Move.BEAM) || this.moves.phase() == 0) return 0;
        float ticks = this.moves.ticks(partialTick);
        if (this.moves.phase() == 1) return Math.min((ticks + 1) / 5, 1);
        return this.shone ? Math.max(0, 1 - ticks / 5) : 0;
    }

    @Override
    public Vec3 beamEnd(float partialTick) {
        return this.beam.end(partialTick);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling().inflate(1);
        return this.beamPower(0) > 0 ? box.expandTowards(this.beamEnd(1)) : box;
    }
}
