package io.github.ashrielv.thebrine.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

/** A Soul Sparkling Foolglass. What its panel says, and which part of that redstone leaves of it, is {@code the_brine:foolglass_velocity}, see {@link Tunable}. */
public interface SpeedGlass {
    /** How fast the shots are that it aims for right now, in blocks per second, or 0 if it points right at its target. */
    double velocity();

    /** From now on it is exactly this, no matter what its panel and redstone say, until somebody calls {@link #releaseVelocity} or it is loaded anew. Only on servers. */
    void setVelocity(double blocksPerSecond);

    /** Its panel and redstone decide again. */
    void releaseVelocity();

    @Nullable
    static SpeedGlass at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof SpeedGlass glass ? glass : null;
    }
}
