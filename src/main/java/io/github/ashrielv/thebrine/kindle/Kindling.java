package io.github.ashrielv.thebrine.kindle;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Flicker;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import javax.annotation.Nullable;
import java.util.Optional;

/** How a lump of coal becomes a kindle, and a kindle a Flicker, and what all of them can do in lava. */
public final class Kindling {
    private Kindling() {
    }

    /** One pixel that drifts up from a fire. */
    public static Glint spark() {
        return new Glint(Content.DRIFTING_SPARK.get(), 0xF0701A, 0xFFF0B0, 1);
    }

    /** The same from soul fire, or from any other one. */
    public static Glint spark(boolean blue) {
        return blue ? new Glint(Content.DRIFTING_SPARK.get(), Sparkling.BLUE, Sparkling.BLUE_CORE, 1) : spark();
    }

    /** A scorchling catches fire. It belongs to whoever lit it, or to nobody. */
    @Nullable
    public static Kindle light(ServerLevel level, Scorchling scorchling, @Nullable Player owner) {
        if (!EventHooks.canLivingConvert(scorchling, Content.KINDLE.get(), timer -> {
        })) return null;
        Kindle kindle = scorchling.convertTo(Content.KINDLE.get(), false);
        if (kindle == null) return null;
        kindle.setYRot(scorchling.getYRot());
        kindle.yBodyRot = kindle.yHeadRot = scorchling.yHeadRot;
        kindle.pop();
        if (owner != null) {
            Bond.set(kindle, new Bond(owner.getUUID(), Bond.Order.FOLLOW, kindle.blockPosition(), 0, Optional.empty()));
            burst(level, kindle, ParticleTypes.HEART, 5);
        }
        burst(level, kindle, ParticleTypes.FLAME, 14);
        burst(level, kindle, new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COAL_BLOCK.defaultBlockState()), 18);
        kindle.playSound(Content.KINDLE_CATCH.get(), 1, 1);
        EventHooks.onLivingConvert(scorchling, kindle);
        return kindle;
    }

    /** It has been in there for long enough. */
    static void grow(ServerLevel level, Kindle kindle, @Nullable Metal metal) {
        EntityType<? extends Flicker> type = metal == null ? Content.FLICKER.get() : Content.flicker(metal);
        if (!EventHooks.canLivingConvert(kindle, type, timer -> {
        })) return;
        Bond bond = Bond.of(kindle);
        LivingEntity target = kindle.getTarget();
        Flicker flicker = kindle.convertTo(type, false);
        if (flicker == null) return;
        flicker.setYRot(kindle.getYRot());
        flicker.yBodyRot = flicker.yHeadRot = kindle.yHeadRot;
        if (bond != null) Bond.set(flicker, bond);
        flicker.setTarget(target);
        burst(level, flicker, fire(metal), 40);
        burst(level, flicker, ParticleTypes.LAVA, 10);
        flicker.playSound(SoundEvents.FIRECHARGE_USE, 0.8F, 1.3F);
        flicker.playSound(Content.FLICKER_SHOOT.get(), 0.8F, 1.2F);
        EventHooks.onLivingConvert(kindle, flicker);
    }

    static ParticleOptions fire(@Nullable Metal metal) {
        return metal == null ? ParticleTypes.FLAME : Glint.flame(metal, 1);
    }

    static void burst(ServerLevel level, Mob mob, ParticleOptions particle, int count) {
        level.sendParticles(particle, mob.getX(), mob.getY(0.6), mob.getZ(), count, mob.getBbWidth() * 0.5, mob.getBbHeight() * 0.3, mob.getBbWidth() * 0.5, 0.03);
    }

    // In lava and molten metal

    /** How deep somebody is in lava or molten metal. */
    static double depth(Mob mob) {
        double lava = mob.getFluidHeight(FluidTags.LAVA);
        FluidState state = mob.level().getFluidState(mob.blockPosition());
        return state.is(Metal.MOLTEN) ? Math.max(lava, mob.getFluidTypeHeight(state.getFluidType())) : lava;
    }

    /** Swims at the surface with this much of it below. */
    static void swim(Mob mob, Vec3 input, double soaked) {
        mob.moveRelative(mob.getSpeed() * 0.4F, input);
        mob.move(MoverType.SELF, mob.getDeltaMovement());
        double lift = Mth.clamp((depth(mob) - soaked) * 0.1, -0.03, 0.05);
        Vec3 movement = mob.getDeltaMovement().multiply(0.7, 0.8, 0.7).add(0, lift, 0);
        boolean leaving = mob.horizontalCollision && mob.isFree(movement.x, 1, movement.z);
        mob.setDeltaMovement(movement.x, leaving ? 0.32 : movement.y, movement.z);
        mob.calculateEntityAnimation(false);
    }
}
