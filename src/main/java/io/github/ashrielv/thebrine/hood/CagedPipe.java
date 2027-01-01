package io.github.ashrielv.thebrine.hood;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.compat.Tethers;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.property.Properties;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** A thin tube of brass in a cage. Blazes slip through it from their hoods to a prism, no matter how far that is. It bends towards whatever it fits, like the fluid pipes of Create. See {@link Pipes} for where it leads. */
public class CagedPipe extends Block implements SimpleWaterloggedBlock, EntityBlock {
    public static final MapCodec<CagedPipe> CODEC = simpleCodec(CagedPipe::new);
    public static final Map<Direction, EnumProperty<PipeEnd>> SIDES = new EnumMap<>(Direction.class);
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    /** In a casing it stays as it is, and nothing gets to it through the closed sides. */
    public static final BooleanProperty CASED = BooleanProperty.create("cased");
    private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
    private static final Map<Direction, VoxelShape> ARMS = new EnumMap<>(Direction.class), ENDS = new EnumMap<>(Direction.class);

    static {
        for (Direction side : Direction.values()) {
            SIDES.put(side, EnumProperty.create(side.getSerializedName(), PipeEnd.class));
            ARMS.put(side, arm(side, 4, 0));
            ENDS.put(side, Shapes.or(arm(side, 4, 0), arm(side, 3, 13)));
        }
    }

    public CagedPipe(Properties properties) {
        super(properties);
        BlockState state = this.stateDefinition.any().setValue(WATERLOGGED, false).setValue(CASED, false);
        for (Direction side : Direction.values()) state = state.setValue(SIDES.get(side), side.getAxis().isVertical() ? PipeEnd.END : PipeEnd.NONE);
        this.registerDefaultState(state);
    }

    /** From the core, or from a bit further out, to that side of the block. */
    private static VoxelShape arm(Direction side, double edge, double from) {
        double[] low = {edge, edge, edge}, high = {16 - edge, 16 - edge, 16 - edge};
        int axis = side.getAxis().ordinal();
        boolean up = side.getAxisDirection() == Direction.AxisDirection.POSITIVE;
        low[axis] = up ? Math.max(from, 12) : 0;
        high[axis] = up ? 16 : 16 - Math.max(from, 12);
        return Block.box(low[0], low[1], low[2], high[0], high[1], high[2]);
    }

    @Override
    protected MapCodec<? extends CagedPipe> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        SIDES.values().forEach(builder::add);
        builder.add(WATERLOGGED, CASED);
    }

    // Where it goes

    public static boolean isOpen(BlockState state, Direction side) {
        return state.getValue(SIDES.get(side)) != PipeEnd.NONE;
    }

    /** What it does on this side if nothing else matters. */
    private PipeEnd fit(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos near = pos.relative(side);
        BlockState there = level.getBlockState(near);
        if (there.is(this)) return there.getValue(CASED) && !isOpen(there, side.getOpposite()) ? PipeEnd.NONE : PipeEnd.PIPE;
        return this.fits(there, side) || this.climbs() && (Tethers.isEnd(there, side) || level instanceof ServerLevel server && Tethers.isAbove(server, pos, side)) ? PipeEnd.END : PipeEnd.NONE;
    }

    /** Whether one of them that goes this way fits onto that, which may be a hood, the output of a combinerator or a prism. Others of its kind are another matter. */
    public boolean fits(BlockState there, Direction way) {
        return there.getBlock() instanceof BlazeHood && BlazeHood.top(there) == way.getOpposite() || there.getBlock() instanceof BlazeCombinerator && BlazeCombinerator.top(there) == way.getOpposite() || BlazePrism.isBack(there, way);
    }

    /** Whether it goes on at the other end of a tether or a seeker. */
    public boolean climbs() {
        return true;
    }

    /** Whether it leads into the block on this side, whatever that is. */
    public static boolean leads(BlockState state, BlockState there, Direction side) {
        return state.getBlock() instanceof CagedPipe pipe && isOpen(state, side) && (there.is(pipe) ? isOpen(there, side.getOpposite()) : pipe.fits(there, side));
    }

    /** Bends it. One that only leads to a single thing has a loose end on the other side, and one that leads nowhere stays as it is. */
    BlockState bend(BlockState state, BlockGetter level, BlockPos pos, Direction usual) {
        BlockState next = state;
        if (state.getValue(CASED)) {
            for (Direction side : Direction.values()) if (isOpen(state, side)) next = next.setValue(SIDES.get(side), this.fit(level, pos, side) == PipeEnd.PIPE ? PipeEnd.PIPE : PipeEnd.END);
            return next;
        }
        Direction only = null;
        int before = 0, now = 0;
        for (Direction side : Direction.values()) {
            if (isOpen(state, side)) before++;
            PipeEnd end = this.fit(level, pos, side);
            next = next.setValue(SIDES.get(side), end);
            if (end == PipeEnd.NONE) continue;
            only = side;
            now++;
        }
        if (now > 1) return next;
        if (now == 1) return next.setValue(SIDES.get(only.getOpposite()), PipeEnd.END);
        for (Direction side : Direction.values()) {
            boolean open = before == 2 ? isOpen(state, side) : side.getAxis() == usual.getAxis();
            next = next.setValue(SIDES.get(side), open ? PipeEnd.END : PipeEnd.NONE);
        }
        return next;
    }

    /** Has another look at what is around it. */
    public static void look(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CagedPipe pipe)) return;
        BlockState next = pipe.bend(state, level, pos, Direction.UP);
        if (next != state) level.setBlockAndUpdate(pos, next);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = this.defaultBlockState().setValue(WATERLOGGED, context.getLevel().getFluidState(context.getClickedPos()).getType() == Fluids.WATER);
        for (Direction side : Direction.values()) state = state.setValue(SIDES.get(side), PipeEnd.NONE);
        return bend(state, context.getLevel(), context.getClickedPos(), context.getNearestLookingDirection());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos near) {
        if (state.getValue(WATERLOGGED)) level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        // Clients do not know what holds a sub-level.
        return level.isClientSide() ? state : bend(state, level, pos, side);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (!level.isClientSide) Pipes.changed();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!level.isClientSide) Pipes.changed();
    }

    private static BlockState turn(BlockState state, UnaryOperator<Direction> turned) {
        BlockState next = state;
        for (Direction side : Direction.values()) next = next.setValue(SIDES.get(turned.apply(side)), state.getValue(SIDES.get(side)));
        return next;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turn(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turn(state, mirror::mirror);
    }

    // Its casing

    /** Puts a casing around it, or takes it off again if that is null. As with the pipes of Create, nobody loses or gets one for that. */
    public static boolean encase(ServerLevel level, BlockPos pos, @Nullable Block casing) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof CagedPipe pipe) || Cased.at(level, pos) == casing) return false;
        if (casing == null) {
            level.removeBlockEntity(pos);
            level.setBlockAndUpdate(pos, pipe.bend(state.setValue(CASED, false), level, pos, Direction.UP));
            return true;
        }
        if (!state.getValue(CASED)) level.setBlockAndUpdate(pos, state.setValue(CASED, true).setValue(WATERLOGGED, false));
        if (level.getBlockEntity(pos) instanceof PipeEntity entity) entity.setCasing(casing);
        return true;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof BlockItem item) || !item.getBlock().builtInRegistryHolder().is(BlazePrism.CASINGS) || !player.mayBuild() || Cased.at(level, pos) == item.getBlock()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (level instanceof ServerLevel server) {
            encase(server, pos, item.getBlock());
            SoundType sound = item.getBlock().defaultBlockState().getSoundType(level, pos, player);
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Most of them have nothing to remember. */
    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(CASED) ? new PipeEntity(pos, state) : null;
    }

    /** It passes for its casing, so that the ones around it connect to it. */
    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState asks, @Nullable BlockPos from) {
        Block casing = state.getValue(CASED) ? Cased.at(level, pos) : null;
        return casing == null ? state : casing.defaultBlockState();
    }

    // The block

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(CASED)) return Shapes.block();
        VoxelShape shape = CORE;
        for (Direction side : Direction.values()) {
            PipeEnd end = state.getValue(SIDES.get(side));
            if (end != PipeEnd.NONE) shape = Shapes.or(shape, (end == PipeEnd.END ? ENDS : ARMS).get(side));
        }
        return shape;
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return !state.getValue(WATERLOGGED);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
