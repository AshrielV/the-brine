package io.github.ashrielv.thebrine.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import org.jetbrains.annotations.Nullable;

/** A Sparkling Foolglass without a soul sparkling, which would be a {@link SpeedGlass}. What its panel says, and which part of that redstone leaves of it, is {@code the_brine:foolglass_arc}, see {@link Tunable}. */
public interface ArcGlass {
    /** How far above its target it points right now, in degrees. */
    double arc();

    /** From now on it is exactly this, from 0 to 80, no matter what its panel and redstone say, until somebody calls {@link #releaseArc} or it is loaded anew. Only on servers. */
    void setArc(double degrees);

    /** Its panel and redstone decide again. */
    void releaseArc();

    @Nullable
    static ArcGlass at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof ArcGlass glass ? glass : null;
    }
}
