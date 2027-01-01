package io.github.ashrielv.thebrine.hood;

import io.github.ashrielv.thebrine.prism.PrismEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.Nullable;

/** Something that somebody can put a casing of Create around. Only its block entity knows which one that is. */
public interface Cased {
    /** Null as long as there is none. */
    @Nullable
    Block casing();

    /** The one around this block, or null. Both halves of a prism share theirs. */
    @Nullable
    static Block at(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof Cased cased ? cased.casing() : PrismEntity.at(level, pos) instanceof PrismEntity prism ? prism.casing() : null;
    }
}
