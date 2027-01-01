package io.github.ashrielv.thebrine.hood;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

/** Caged pipes lead into its four sides, and a single one leads out of its top. Blazes of the same kind leave it as one that is that much stronger, see {@link CombineratorEntity}. */
public class BlazeCombinerator extends BaseEntityBlock {
    public static final MapCodec<BlazeCombinerator> CODEC = simpleCodec(BlazeCombinerator::new);
    /** Where its output is. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Whether there is a blaze in there on its way to the prism. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int LIGHT = 7;

    public BlazeCombinerator(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(LIT, false));
    }

    public static Direction top(BlockState state) {
        return state.getValue(FACING);
    }

    /** Whether a pipe that goes this way gets into it there. */
    public static boolean isInput(BlockState state, Direction way) {
        return way.getAxis() != top(state).getAxis();
    }

    /** Its output goes to the side that somebody has clicked on with a wrench, or to the other side if it is there already. */
    static void turn(ServerLevel level, BlockPos pos, BlockState state, Direction side) {
        level.setBlockAndUpdate(pos, state.setValue(FACING, side == top(state) ? side.getOpposite() : side));
    }

    /** It stands upright. Only a wrench turns it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof CombineratorEntity combinerator) combinerator.settle(server);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (!level.isClientSide && (!before.is(this) || top(before) != top(state))) Pipes.changed();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel server) {
            Pipes.changed();
            if (!moving && level.getBlockEntity(pos) instanceof CombineratorEntity combinerator) combinerator.leave(server);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    // The block

    @Override
    protected MapCodec<? extends BlazeCombinerator> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return CreateMod.isLoaded() ? CreateMod.newCombinerator(pos, state) : new CombineratorEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Content.COMBINERATOR_ENTITY.get(), (at, pos, now, combinerator) -> combinerator.tick((ServerLevel) at));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
