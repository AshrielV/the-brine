package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Holds whatever is on top of it as a sub-level of Sable, and turns that so that the prism on it points at something. A Flicker in its cage does that, with rods that reach out like the teeth of a cogwheel while there is a strong signal.
 * Fluids go right through it, also if nobody is in there.
 */
public class BlazeTether extends KineticBlock implements IBE<TetherEntity>, ICogWheel, IWrenchable, BlockSubLevelCollisionShape {
    public static final MapCodec<BlazeTether> CODEC = simpleCodec(BlazeTether::new);
    /** Whether there is a Flicker in it, and whether its rods are out. */
    public static final BooleanProperty OCCUPIED = BlockStateProperties.OCCUPIED, ACTIVE = BooleanProperty.create("active");
    /** The two sides with a plaque are along this axis. */
    public static final EnumProperty<Direction.Axis> PANELS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final int LIGHT = 7;
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 4, 16), box(3, 4, 3, 13, 12, 13), box(0, 12, 0, 16, 16, 16));
    /** What the block above it turns around has its corners down here at times. */
    private static final VoxelShape BELOW = Shapes.or(box(0, 0, 0, 16, 4, 16), box(3, 4, 3, 13, 10, 13));

    public BlazeTether(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(OCCUPIED, false).setValue(ACTIVE, false).setValue(PANELS, Direction.Axis.Z));
    }

    @Override
    protected MapCodec<? extends BlazeTether> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OCCUPIED, ACTIVE, PANELS);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(PANELS, context.getHorizontalDirection().getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90 ? state.cycle(PANELS) : state;
    }

    // Its shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Levers and the like stick to it as if it was a whole block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter level, BlockState state) {
        return BELOW;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // The cogwheel

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return Direction.Axis.Y;
    }

    /** Only while its rods are out. See the mixin with the name of this block for how the cogs next to it hear of that. */
    @Override
    protected boolean areStatesKineticallyEquivalent(BlockState before, BlockState after) {
        return super.areStatesKineticallyEquivalent(before, after) && before.getValue(ACTIVE) == after.getValue(ACTIVE);
    }

    /** Whether no cogwheel can turn this. */
    public static boolean isIdle(BlockState state) {
        return state.getBlock() instanceof BlazeTether && !state.getValue(ACTIVE);
    }

    // What happens to it

    /** An empty hand makes it take what is on top of it, like a bearing, or aims with that once it is up and waits for somebody. Whoever crouches puts it back. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty() || !(level.getBlockEntity(pos) instanceof TetherEntity tether)) return InteractionResult.PASS;
        boolean back = player.isSecondaryUseActive();
        if (!back && tether.isOffered()) {
            if (player instanceof ServerPlayer server) tether.steer(server);
        } else if (!player.mayBuild() || !tether.click(back)) return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** If it does not only go somewhere else together with all around it, what it holds is free. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !next.is(this) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof TetherEntity tether) tether.setFree(server);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public Class<TetherEntity> getBlockEntityClass() {
        return TetherEntity.class;
    }

    @Override
    public BlockEntityType<? extends TetherEntity> getBlockEntityType() {
        return TetherParts.TETHER_ENTITY.get();
    }
}
