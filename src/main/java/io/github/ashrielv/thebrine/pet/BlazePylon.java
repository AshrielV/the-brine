package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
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
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/** A brazier with a cage that opens like a mouth, for one blaze. A click with an empty hand lets it out, and whoever breaks the block takes it along. */
public class BlazePylon extends BaseEntityBlock {
    public static final MapCodec<BlazePylon> CODEC = simpleCodec(BlazePylon::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Only for the light. Who is in there is up to the block entity, see {@link #tick}. */
    public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");
    public static final int LIGHT = 13;
    /** Whether its cage is open. With Create that depends on what the blaze is doing. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    private static final int LEFT = 0;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(2, 3, 2, 14, 13, 14));
    /** With the plaques in the front and in the back, which stand out a little. */
    private static final VoxelShape NORTH_SOUTH = Shapes.or(SHAPE, Block.box(4, 0, -1, 12, 6, 1), Block.box(4, 0, 15, 12, 6, 17)), EAST_WEST = Shapes.or(SHAPE, Block.box(-1, 0, 4, 1, 6, 12), Block.box(15, 0, 4, 17, 6, 12));

    public BlazePylon(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OCCUPIED, false).setValue(OPEN, true));
    }

    // Letting it out

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        // Whoever puts a pipe next to it, or misses the plaque with a wrench, does not mean that.
        Pylon pylon = player.getMainHandItem().isEmpty() ? Pylon.at(level, pos) : null;
        if (pylon == null || pylon.soul() == null || !player.mayBuild()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) release(server, pos, state, pylon, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void release(ServerLevel level, BlockPos pos, BlockState state, Pylon pylon, Player player) {
        Soul soul = pylon.soul();
        Direction front = state.getValue(FACING);
        Vec3 above = Vec3.atBottomCenterOf(pos).add(0, 13 / 16.0, 0);
        // Under a low ceiling it leaves through the front, or to one of the other sides.
        Vec3 at = soul.kind().map(type -> Soul.room(level, type, above, beside(pos, front), beside(pos, front.getClockWise()), beside(pos, front.getCounterClockWise()), beside(pos, front.getOpposite()))).orElse(above);
        Blaze blaze = soul.release(level, at, front.toYRot());
        if (blaze == null) return;
        pylon.set(null);
        if (at == above) blaze.setDeltaMovement(blaze.getDeltaMovement().add(0, 0.3, 0));
        Metal metal = soul.metal();
        ParticleOptions flame = metal == null ? ParticleTypes.FLAME : Glint.flame(metal, 1);
        level.sendParticles(flame, blaze.getX(), blaze.getY(0.4), blaze.getZ(), 36, 0.3, 0.5, 0.3, 0.05);
        level.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.6F, 1.2F);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 0.8F);
        blaze.playSound(SoundEvents.BLAZE_AMBIENT, 0.8F, blaze.getVoicePitch());
        level.blockEvent(pos, state.getBlock(), LEFT, 0);
        level.gameEvent(player, GameEvent.BLOCK_CHANGE, pos);
    }

    private static Vec3 beside(BlockPos pos, Direction side) {
        return Vec3.atBottomCenterOf(pos.relative(side));
    }

    // Putting it down and picking it up

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(OCCUPIED, context.getItemInHand().has(Content.SOUL.get())).setValue(OPEN, !context.getItemInHand().has(Content.SOUL.get()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockEntity(pos) instanceof Pylon.Holder holder) holder.pylon().setPlacer(player.getUUID());
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        if (!before.is(this)) level.scheduleTick(pos, this, 1);
    }

    /**
     * Whoever has put it there may have forgotten one of the two, like a schematic without what is in the blocks.
     * The cage of an item with somebody in it is shut, and without Create it opens now for good.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Pylon pylon = Pylon.at(level, pos);
        if (pylon == null) return;
        BlockState right = state.setValue(OCCUPIED, pylon.soul() != null);
        if (pylon.soul() == null || !CreateMod.isLoaded()) right = right.setValue(OPEN, true);
        if (right != state) move(level, pos, state, right);
    }

    /** Changes the state, with the sounds of the cage if that opens or closes. */
    public static void move(ServerLevel level, BlockPos pos, BlockState state, BlockState next) {
        level.setBlock(pos, next, UPDATE_ALL);
        boolean open = next.getValue(OPEN);
        if (open == state.getValue(OPEN) || !next.getValue(OCCUPIED)) return;
        level.playSound(null, pos, open ? SoundEvents.IRON_TRAPDOOR_OPEN : SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.9F, 0.75F);
        level.playSound(null, pos, open ? SoundEvents.CHAIN_FALL : SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.7F, 0.9F);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState now, boolean moved) {
        if (!now.is(this) && level.getBlockEntity(pos) instanceof Pylon.Holder holder) holder.destroyed();
        super.onRemove(state, level, pos, now, moved);
    }

    /** Players in creative mode get no drops, but this is somebody. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof BlockEntity entity && entity instanceof Pylon.Holder holder && holder.pylon().soul() != null) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(entity.collectComponents());
            ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack);
            item.setDefaultPickUpDelay();
            level.addFreshEntity(item);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    // The block

    @Override
    protected MapCodec<BlazePylon> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, OCCUPIED, OPEN);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return CreateMod.isLoaded() ? CreateMod.newPylon(pos, state) : new PylonEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        // Without Create there is nothing to do for servers.
        return level.isClientSide || CreateMod.isLoaded() ? createTickerHelper(type, Content.PYLON_ENTITY.get(), (at, pos, now, entity) -> ((Pylon.Holder) entity).tick()) : null;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int value) {
        Pylon pylon = level.isClientSide && event == LEFT ? Pylon.at(level, pos) : null;
        if (pylon != null) pylon.wobble();
        return true;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTH_SOUTH : EAST_WEST;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
