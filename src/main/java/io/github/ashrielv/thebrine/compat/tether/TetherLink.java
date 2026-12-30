package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.foundation.block.IBE;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/** Belongs onto a prism that a tether holds. It says what that should be pointed at, and gives it a signal when it is. Its antenna smolders for as long as it knows its tether. */
public class TetherLink extends DirectionalBlock implements IBE<LinkEntity>, IWrenchable {
    public static final MapCodec<TetherLink> CODEC = simpleCodec(TetherLink::new);
    /** Whether it has found its tether, and whether it gives a signal. */
    public static final BooleanProperty LINKED = BooleanProperty.create("linked"), POWERED = BlockStateProperties.POWERED;
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Map.of(Direction.UP, box(3, 0, 1, 13, 3, 15), Direction.DOWN, box(3, 13, 1, 13, 16, 15), Direction.NORTH, box(3, 1, 13, 13, 15, 16),
            Direction.SOUTH, box(3, 1, 0, 13, 15, 3), Direction.WEST, box(13, 1, 3, 16, 15, 13), Direction.EAST, box(0, 1, 3, 3, 15, 13)));

    public TetherLink(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(LINKED, false).setValue(POWERED, false));
    }

    @Override
    protected MapCodec<? extends TetherLink> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LINKED, POWERED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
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
        return this.defaultBlockState().setValue(FACING, context.getClickedFace());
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
        IBE.onRemove(state, level, pos, next);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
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

    // The signal

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    /** Only for what it is fixed to. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction side) {
        return state.getValue(POWERED) && side == state.getValue(FACING) ? 15 : 0;
    }

    /** The tip of its antenna smokes like a match that somebody has just blown out, and burns while it gives a signal. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LINKED)) return;
        Vec3 tip = tip(state.getValue(FACING)).add(Vec3.atLowerCornerOf(pos));
        if (state.getValue(POWERED)) level.addParticle(ParticleTypes.SMALL_FLAME, tip.x, tip.y, tip.z, 0, 0.004, 0);
        if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.SMOKE, tip.x + (random.nextDouble() - 0.5) * 0.04, tip.y + 0.05, tip.z + (random.nextDouble() - 0.5) * 0.04, 0, 0.012, 0);
    }

    /** Where the head of the match is, seen from the corner of the block. It always points up if it is on a wall. */
    static Vec3 tip(Direction facing) {
        return switch (facing) {
            case UP -> new Vec3(13.5 / 16, 12.5 / 16, 13.5 / 16);
            case DOWN -> new Vec3(13.5 / 16, 3.5 / 16, 2.5 / 16);
            case SOUTH -> new Vec3(13.5 / 16, 15.5 / 16, 2.5 / 16);
            case NORTH -> new Vec3(2.5 / 16, 15.5 / 16, 13.5 / 16);
            case EAST -> new Vec3(2.5 / 16, 15.5 / 16, 2.5 / 16);
            case WEST -> new Vec3(13.5 / 16, 15.5 / 16, 13.5 / 16);
        };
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
