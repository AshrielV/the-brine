package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import io.github.ashrielv.thebrine.deck.Foolglass;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.property.Properties;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Belongs onto a prism that a tether holds. It says what that should be pointed at, and gives off a strong signal when it is, for the prism and for everything else around it. Its antenna smolders for as long as it knows its tether. */
public class TetherLink extends DirectionalBlock implements IBE<LinkEntity>, IWrenchable {
    public static final MapCodec<TetherLink> CODEC = simpleCodec(TetherLink::new);
    /** Whether it has found its tether, and whether it gives a signal. */
    public static final BooleanProperty LINKED = BooleanProperty.create("linked"), POWERED = BlockStateProperties.POWERED;
    /** Which way it lies: along x instead of z on a floor or a ceiling, and level instead of upright on a wall. On a prism it always lies the same way as that. */
    public static final BooleanProperty TURNED = BooleanProperty.create("turned");
    /** How strong its signal is. The ember on its antenna is as high up as that, and a wrench moves it. */
    public static final int STRONGEST = 15;
    public static final IntegerProperty STRENGTH = IntegerProperty.create("strength", 1, STRONGEST);
    /** How far down the ember is with the weakest signal, in pixels: on a floor or a ceiling, and on a wall, where the antenna is shorter. See art/blaze_tether.py. */
    private static final double LOWEST = 10, LOWEST_WALL = 8;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(Direction.UP, box(3, 0, 1, 13, 3, 15), Direction.DOWN, box(3, 13, 1, 13, 16, 15), Direction.NORTH, box(3, 1, 13, 13, 15, 16),
            Direction.SOUTH, box(3, 1, 0, 13, 15, 3), Direction.WEST, box(13, 1, 3, 16, 15, 13), Direction.EAST, box(0, 1, 3, 3, 15, 13)));
    private static final Map<Direction, VoxelShape> TURNED_SHAPES = new EnumMap<>(Map.of(Direction.UP, box(1, 0, 3, 15, 3, 13), Direction.DOWN, box(1, 13, 3, 15, 16, 13), Direction.NORTH, box(1, 3, 13, 15, 13, 16),
            Direction.SOUTH, box(1, 3, 0, 15, 13, 3), Direction.WEST, box(13, 3, 1, 16, 13, 15), Direction.EAST, box(0, 3, 1, 3, 13, 15)));

    public TetherLink(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(LINKED, false).setValue(POWERED, false).setValue(TURNED, false).setValue(STRENGTH, STRONGEST));
    }

    @Override
    protected MapCodec<? extends TetherLink> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LINKED, POWERED, TURNED, STRENGTH);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(TURNED) ? TURNED_SHAPES : SHAPES).get(state.getValue(FACING));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    // Where it is

    /** What it is fixed to. */
    static BlockPos behind(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING), -1);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return along(this.defaultBlockState().setValue(FACING, context.getClickedFace()), context.getLevel(), context.getClickedPos());
    }

    /** Lined up with the prism that it is on, if there is one. */
    static BlockState along(BlockState state, BlockGetter level, BlockPos pos) {
        BlockState prism = level.getBlockState(behind(pos, state));
        if (!(prism.getBlock() instanceof BlazePrism || prism.getBlock() instanceof Foolglass)) return state;
        Direction.Axis length = prism.getValue(prism.getBlock() instanceof Foolglass ? Foolglass.FACING : BlazePrism.FACING).getAxis(), out = state.getValue(FACING).getAxis();
        return length == out ? state : state.setValue(TURNED, out.isVertical() ? length == Direction.Axis.X : length.isHorizontal());
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return !level.getBlockState(behind(pos, state)).canBeReplaced();
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos near) {
        return side == state.getValue(FACING).getOpposite() && !this.canSurvive(state, level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, there, level, pos, near);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide) this.withBlockEntityDo(level, pos, link -> link.greet(placer));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!moving && !next.is(this) && level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof LinkEntity link) link.part(server);
        IBE.onRemove(state, level, pos, next);
        if (strength(state) != 0 && strength(next) == 0) this.tell(level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (strength(state) != 0 && strength(state) != strength(before)) this.tell(level, pos);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING))).setValue(TURNED, state.getValue(TURNED) != (quarter && state.getValue(FACING).getAxis().isVertical()));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING)));
    }

    /** It stays on the side that it is on. */
    @Override
    public BlockState getRotatedBlockState(BlockState state, Direction side) {
        return state;
    }

    /** Moves the ember a bit further down, or from the lower end back to the top. Create takes care of clicks on the panel. */
    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        int strength = state.getValue(STRENGTH);
        level.setBlockAndUpdate(context.getClickedPos(), state.setValue(STRENGTH, strength > 1 ? strength - 1 : STRONGEST));
        IWrenchable.playRotateSound(level, context.getClickedPos());
        return InteractionResult.SUCCESS;
    }

    // The signal

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** On all sides, so that other things can go off together with the prism. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return strength(state);
    }

    /** It is a strong one, so blocks next to it pass it on. */
    @Override
    protected int getDirectSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return this.getSignal(state, level, pos, side);
    }

    /** Of its signal, or 0 if there is none. */
    private static int strength(BlockState state) {
        return state.getBlock() instanceof TetherLink && state.getValue(POWERED) ? state.getValue(STRENGTH) : 0;
    }

    /** Those next to it hear of it anyway, but those behind them have to as well. */
    private void tell(Level level, BlockPos pos) {
        for (Direction side : Direction.values()) level.updateNeighborsAt(pos.relative(side), this);
    }

    /** Where the ember is, seen from the corner of the block. The antenna always points up if it is on a wall. */
    static Vec3 tip(BlockState state) {
        Direction facing = state.getValue(FACING);
        boolean turned = state.getValue(TURNED), flat = facing.getAxis().isVertical();
        Vec3 tip = facing == Direction.UP ? new Vec3(13.5, 12.5, 13.5) : flat ? new Vec3(13.5, 3.5, 2.5) : new Vec3(turned ? 15.5 : 2.5, 15.5, 13.5);
        double down = (flat ? LOWEST : LOWEST_WALL) * (STRONGEST - state.getValue(STRENGTH)) / (STRONGEST - 1);
        tip = tip.add(0, facing == Direction.DOWN ? down : -down, 0);
        int quarters = flat ? turned ? 1 : 0 : (facing.get2DDataValue() + 2) % 4;
        for (int i = 0; i < quarters; i++) tip = new Vec3(16 - tip.z, tip.y, tip.x);
        return tip.scale(1 / 16.0);
    }

    @Override
    public Class<LinkEntity> getBlockEntityClass() {
        return LinkEntity.class;
    }

    @Override
    public BlockEntityType<? extends LinkEntity> getBlockEntityType() {
        return TetherParts.LINK_ENTITY.get();
    }
}
