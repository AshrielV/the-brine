package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.KineticBlock;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.api.block.BlockSubLevelCollisionShape;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Holds whatever is on top of it as a sub-level of Sable, and turns that so that the prism on it points at something. A Flicker in its cage does that, with rods that reach out like the teeth of a cogwheel while there is a strong signal.
 * Fluids go right through it, also if nobody is in there.
 */
public class BlazeTether extends KineticBlock implements IBE<HolderEntity>, ICogWheel, IWrenchable, BlockSubLevelCollisionShape {
    public static final MapCodec<BlazeTether> CODEC = simpleCodec(BlazeTether::new);
    /** Whether there is a Flicker in it, and whether its rods are out. */
    public static final BooleanProperty OCCUPIED = BlockStateProperties.OCCUPIED, ACTIVE = BooleanProperty.create("active");
    /** Where that is what it holds. */
    public static final DirectionProperty TOP = BlockStateProperties.FACING;
    /** The two sides with a plaque are along this axis while it stands upright. On a wall, those along Z are the upper and the lower one. */
    public static final EnumProperty<Direction.Axis> PANELS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final int LIGHT = 7;
    private static final Map<Direction, VoxelShape> SHAPES = turned(box(0, 0, 0, 16, 4, 16), box(3, 4, 3, 13, 12, 13), box(0, 12, 0, 16, 16, 16));
    /** What the block above it turns around has its corners down here at times. */
    private static final Map<Direction, VoxelShape> BELOW = turned(box(0, 0, 0, 16, 4, 16), box(3, 4, 3, 13, 10, 13));

    public BlazeTether(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(OCCUPIED, false).setValue(ACTIVE, false).setValue(TOP, Direction.UP).setValue(PANELS, Direction.Axis.Z));
    }

    @Override
    protected MapCodec<? extends BlazeTether> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(OCCUPIED, ACTIVE, TOP, PANELS);
    }

    // Which way it points. All that it does, it does as if it was upright, and this says how that is in the world.

    private static Mount mount(Direction top) {
        return top.getAxis().isHorizontal() ? Mount.of(AttachFace.WALL, top) : Mount.of(top == Direction.UP ? AttachFace.FLOOR : AttachFace.CEILING, Direction.NORTH);
    }

    /** If it is gone, it has been an upright one. */
    static Mount mount(BlockState state) {
        return mount(state.getOptionalValue(TOP).orElse(Direction.UP));
    }

    /** Where that is what it holds, or could take. */
    static BlockPos above(BlockGetter level, BlockPos tether) {
        return tether.relative(mount(level.getBlockState(tether)).top());
    }

    /** Its base is on whatever has been clicked, unless that was grass or the like, which is gone then. One of its panels is where somebody sees it. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction top = context.replacingClickedOnBlock() ? Direction.UP : context.getClickedFace();
        Direction.Axis panels = context.getHorizontalDirection().getAxis();
        if (top.getAxis().isHorizontal()) for (Direction look : context.getNearestLookingDirections()) if (look.getAxis() != top.getAxis()) {
            panels = mount(top).wayBack(look).getAxis();
            break;
        }
        return this.defaultBlockState().setValue(TOP, top).setValue(PANELS, panels);
    }

    /** Turned in any way, also onto its side. */
    private static BlockState turn(BlockState state, UnaryOperator<Direction> turned) {
        Mount mount = mount(state);
        Direction top = turned.apply(mount.top()), panel = turned.apply(mount.way(Direction.fromAxisAndDirection(state.getValue(PANELS), Direction.AxisDirection.POSITIVE)));
        return state.setValue(TOP, top).setValue(PANELS, mount(top).wayBack(panel).getAxis());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turn(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turn(state, mirror::mirror);
    }

    /** A wrench turns it around the axis of the side that it hits. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return turn(state, one -> one.getAxis() == side.getAxis() ? one : one.getClockWise(side.getAxis()));
    }

    /** It does not tip over while it holds something. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        if (context.getClickedFace().getAxis() != state.getValue(TOP).getAxis() && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof HolderEntity tether && tether.isHolding()) return InteractionResult.PASS;
        return super.onWrenched(state, context);
    }

    // Its shape

    private static Map<Direction, VoxelShape> turned(VoxelShape... parts) {
        Map<Direction, VoxelShape> all = new EnumMap<>(Direction.class);
        for (Direction top : Direction.values()) all.put(top, Arrays.stream(parts).map(part -> Shapes.create(mount(top).box(part.bounds()))).reduce(Shapes.empty(), Shapes::or));
        return all;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(TOP));
    }

    /** Levers and the like stick to it as if it was a whole block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    public VoxelShape getSubLevelCollisionShape(BlockGetter level, BlockState state) {
        return BELOW.get(state.getValue(TOP));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // The cogwheel

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return state.getValue(TOP).getAxis();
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
        if (!player.getItemInHand(InteractionHand.MAIN_HAND).isEmpty() || !(level.getBlockEntity(pos) instanceof HolderEntity tether)) return InteractionResult.PASS;
        boolean back = player.isSecondaryUseActive();
        if (!back && tether instanceof TetherEntity turret && turret.isOffered()) {
            if (player instanceof ServerPlayer server) turret.steer(server);
        } else if (!player.mayBuild() || !tether.click(back)) return InteractionResult.PASS;
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** If it does not only go somewhere else together with all around it, what it holds is free. */
    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !next.is(this) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof HolderEntity tether) tether.setFree(server);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public Class<HolderEntity> getBlockEntityClass() {
        return HolderEntity.class;
    }

    @Override
    public BlockEntityType<? extends HolderEntity> getBlockEntityType() {
        return TetherParts.TETHER_ENTITY.get();
    }
}
