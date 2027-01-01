package io.github.ashrielv.thebrine.mixin;

import io.github.ashrielv.thebrine.kindle.Sparkling;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.SoulFireBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** The blue ones come alive as well. Soul fire never spreads and never goes out, so the game gives it no turns of its own, and it has to take random ones. */
@Mixin(SoulFireBlock.class)
abstract class SoulFireBlockMixin extends BaseFireBlock {
    private SoulFireBlockMixin(Properties properties, float damage) {
        super(properties, damage);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Sparkling.tryToSpawnBlue(level, pos, random);
    }
}
