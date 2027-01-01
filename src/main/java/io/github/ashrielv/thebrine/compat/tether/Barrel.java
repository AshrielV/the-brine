package io.github.ashrielv.thebrine.compat.tether;

import io.github.ashrielv.thebrine.deck.CageBlock;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.metal.PrismPower;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/**
 * What a turret points with: a prism, or a foolglass that pretends to be one.
 *
 * @param pos    where the block is that this is about
 * @param muzzle where it ends, if the block stood on the ground
 * @param pylon  below the prism, or null for a glass
 * @param arc    how far above its target it should point, in radians
 * @param speed  how fast the shots of the weapon next to a glass are, in blocks per tick, or 0 if that does not matter
 * @param owner  who has put it there
 */
record Barrel(BlockPos pos, Mount mount, Vec3 muzzle, @Nullable Pylon pylon, double arc, double speed, @Nullable UUID owner) {
    static Barrel of(Pylon pylon) {
        return new Barrel(pylon.pos(), pylon.mount(), PrismPower.MUZZLE, pylon, 0, 0, pylon.placer());
    }

    static Barrel of(GlassEntity glass) {
        return new Barrel(glass.getBlockPos(), CageBlock.mount(glass.getBlockState()), Foolglass.MUZZLE, null, Math.toRadians(Math.max(glass.arcOfBoth(), 0)), Math.max(glass.speedOfBoth(), 0) / 20, glass.captive().placer());
    }

    boolean isGlass() {
        return this.pylon == null;
    }

    /** What the prism does, or null. */
    @Nullable
    PrismPower power() {
        return this.pylon != null && this.pylon.power() instanceof PrismPower power ? power : null;
    }

    /** Whether there is anything to aim for. */
    boolean isReady() {
        return this.isGlass() || this.power() != null;
    }
}
