package io.github.ashrielv.thebrine.metal;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Takes the place of a block that is missing, for as long as an invar blaze watches over that. Everybody passes through it, and whatever somebody puts there replaces it. Sable
 * takes it for a part of the ship, so nothing comes apart until the real one is back. All that there is to see is the red rune of the {@link Mason}, if it needs a new one.
 */
public class StandIn extends Block {
    public static final MapCodec<StandIn> CODEC = simpleCodec(StandIn::new);
    private static final VoxelShape OUTLINE = Block.box(2, 2, 2, 14, 14, 14);
    /** Ticks after which it looks whether anybody still needs it. */
    private static final int LOOK = 40;

    public StandIn(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<StandIn> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        level.scheduleTick(pos, this, LOOK);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (Mason.claimant(level, pos) == null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        else level.scheduleTick(pos, this, LOOK);
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return ItemStack.EMPTY;
    }
}
