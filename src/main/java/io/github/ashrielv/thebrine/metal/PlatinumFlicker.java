package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.data.Game;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Slams its rods together beneath it and answers with a ray of white light, from as far away as it can. */
public class PlatinumFlicker extends MetalFlicker implements Beamer {
    private static final EntityDataAccessor<Vector3f> BEAM_END = SynchedEntityData.defineId(PlatinumFlicker.class, EntityDataSerializers.VECTOR3);
    /** Ticks until the rods meet, until it has made up its mind where to shoot, until it does, and until the light is gone. */
    public static final int SLAM = 13, AIMED = 24, FIRE = 27, DARK = 37, END = 46;
    public static final double RANGE = 30;
    private static final float DAMAGE = 4;
    private static final int REST = 55;

    private final Beam beam = new Beam(this, BEAM_END);
    private Vec3 aim = Vec3.ZERO;

    public PlatinumFlicker(EntityType<? extends PlatinumFlicker> type, Level level) {
        super(type, level, Metal.PLATINUM);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(BEAM_END, new Vector3f());
    }

    @Override
    public void fight(LivingEntity target, double distance, boolean sees) {
        if (this.moves.is(Move.BEAM)) {
            this.getNavigation().stop();
            if (this.moves.ticks() < AIMED) this.watch(target);
            return;
        }
        this.watch(target);
        if (sees && distance < RANGE - 3 && this.isReady()) this.moves.start(Move.BEAM);
        else Footwork.hold(this, target, distance, sees, 17, RANGE - 4, 0.75, 0.15 * ((this.tickCount / 100 & 1) * 2 - 1));
    }

    @Override
    protected void perform(ServerLevel level, Move move, int ticks) {
        LivingEntity target = this.getTarget();
        if (ticks == SLAM) this.playSound(Content.PLATINUM_SLAM.get(), 1.2F, 1);
        if (ticks <= AIMED) this.aim = target != null ? Combat.center(target).subtract(this.getEyePosition()).normalize() : this.getLookAngle();
        if (ticks == FIRE) {
            LivingEntity hit = this.beam.shine(this.aim, RANGE);
            this.playSound(Content.PLATINUM_FLASH.get(), 2, 1);
            if (hit != null) hit.hurt(Game.source(this.level(), Content.LIGHT, this), DAMAGE);
        }
        if (ticks >= END) this.rest(REST);
    }

    @Override
    public void tick() {
        super.tick();
        this.beam.tick(this.beamPower(0) > 0);
        if (this.level().isClientSide && this.beamPower(0) > 0.5F) sparkle(this, this.beam.end(1), 3);
    }

    /** Light splashes off where the beam ends. */
    static void sparkle(MetalMob mob, Vec3 end, int count) {
        LivingEntity entity = (LivingEntity) mob;
        Vec3 at = entity.position().add(end), back = entity.getEyePosition().subtract(at).normalize().scale(0.12);
        for (int i = 0; i < count; i++) {
            entity.level().addParticle(Glint.glow(mob.metal(), 0.8F), at.x, at.y, at.z,
                    back.x + entity.getRandom().nextGaussian() * 0.09, back.y + entity.getRandom().nextGaussian() * 0.09, back.z + entity.getRandom().nextGaussian() * 0.09);
        }
    }

    @Override
    public float beamPower(float partialTick) {
        float ticks = this.moves.ticks(partialTick);
        if (!this.moves.is(Move.BEAM) || ticks < FIRE || ticks > DARK) return 0;
        float left = 1 - (ticks - FIRE) / (DARK - FIRE);
        return Math.min((ticks - FIRE + 0.5F) * 1.5F, 1) * left * (2 - left);
    }

    @Override
    public Vec3 beamEnd(float partialTick) {
        return this.beam.end(partialTick);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB box = super.getBoundingBoxForCulling();
        return this.beamPower(0) > 0 ? box.expandTowards(this.beamEnd(1)) : box;
    }
}
