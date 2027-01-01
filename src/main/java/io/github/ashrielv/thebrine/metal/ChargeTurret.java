package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.phys.Vec3;

/** An ordinary blaze. It lets a fire charge grow above its cage and shoots it at somebody. If it is fueled, there are three of them side by side. */
public final class ChargeTurret extends Volley {
    /** Where the charges are if the pylon stands on the ground: the only one, or the one in the middle, and the others. All of them are in the block that has to be free anyway. */
    private static final Vec3 MIDDLE = new Vec3(0.5, 1.62, 0.5);
    private static final double SIDE = 0.42, LOWER = 0.2;

    public ChargeTurret(Pylon pylon) {
        super(pylon);
    }

    /** Fire does nothing to some of them. */
    @Override
    protected boolean canHurt(LivingEntity one) {
        return !one.fireImmune() && !one.hasEffect(MobEffects.FIRE_RESISTANCE);
    }

    @Override
    protected int load(ServerLevel level, boolean fueled) {
        return fueled ? 3 : 1;
    }

    @Override
    protected Vec3 middle() {
        return MIDDLE;
    }

    /** They stand side by side as seen from their target. */
    @Override
    public Vec3 spot(int charge, Vec3 aim) {
        Vec3 middle = this.place(MIDDLE);
        if (this.count() == 1) return middle;
        Vec3 up = Vec3.atLowerCornerOf(this.mount().top().getNormal()), side = aim.cross(up);
        side = side.lengthSqr() < 0.01 ? this.mount().way(new Vec3(1, 0, 0)) : side.normalize();
        return middle.add(side.scale((charge - 1) * SIDE)).add(up.scale(charge == 1 ? 0.06 : -LOWER));
    }

    @Override
    protected void appear(ServerLevel level, Vec3 at, int charge) {
        play(level, at, SoundEvents.FIRECHARGE_USE, 0.45F, 1.35F + charge * STAGGER * 0.03F);
    }

    @Override
    protected void launch(ServerLevel level, Blaze self, LivingEntity target, Vec3 from, int charge) {
        level.addFreshEntity(new PylonCharge(self, from, this.ahead(level, from, target, PylonCharge::flight).subtract(from).normalize(), 1));
        play(level, from, SoundEvents.BLAZE_SHOOT, 1.6F, 0.9F + level.random.nextFloat() * 0.2F);
    }

    @Override
    protected void sparkle(int charge) {
        this.puff(charge, ParticleTypes.SMALL_FLAME, 3, 0);
    }

    @Override
    protected void burst(int charge) {
        this.puff(charge, ParticleTypes.SMALL_FLAME, 7, 0.04);
        this.puff(charge, ParticleTypes.SMOKE, 3, 0.03);
    }

    @Override
    protected void vanish(int charge) {
        this.puff(charge, ParticleTypes.SMOKE, 5, 0);
    }
}
