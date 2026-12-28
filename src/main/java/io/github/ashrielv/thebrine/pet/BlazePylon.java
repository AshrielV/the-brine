package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Glint;
import io.github.ashrielv.thebrine.metal.Metal;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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

/** A brazier with a cage that opens like a mouth, for one blaze. A click lets it out, and whoever breaks the block takes it along. */
public class BlazePylon extends BaseEntityBlock {
    public static final MapCodec<BlazePylon> CODEC = simpleCodec(BlazePylon::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Only for the light. Who is in there is up to the block entity, see {@link #tick}. */
    public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");
    public static final int LIGHT = 13;
    private static final int OPENED = 0, LEFT = 1;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 3, 16), Block.box(2, 3, 2, 14, 13, 14));

    public BlazePylon(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(OCCUPIED, false));
    }

    // Letting it out

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof Cell cell) || cell.soul == null || !player.mayBuild()) return InteractionResult.PASS;
        if (level instanceof ServerLevel server) release(server, pos, state, cell, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void release(ServerLevel level, BlockPos pos, BlockState state, Cell cell, Player player) {
        Soul soul = cell.soul;
        Direction front = state.getValue(FACING);
        Vec3 above = Vec3.atBottomCenterOf(pos).add(0, 13 / 16.0, 0);
        // Under a low ceiling it leaves through the front, or to one of the other sides.
        Vec3 at = soul.kind().map(type -> Soul.room(level, type, above, beside(pos, front), beside(pos, front.getClockWise()), beside(pos, front.getCounterClockWise()), beside(pos, front.getOpposite()))).orElse(above);
        Blaze blaze = soul.release(level, at, front.toYRot());
        if (blaze == null) return;
        cell.set(null);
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
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()).setValue(OCCUPIED, context.getItemInHand().has(Content.SOUL.get()));
    }

    /** The cage of an item with somebody in it is shut, and opens now. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level.getBlockEntity(pos) instanceof Cell cell) || cell.soul == null) return;
        cell.open();
        if (level.isClientSide) return;
        level.blockEvent(pos, this, OPENED, 0);
        level.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 0.9F, 0.75F);
        level.playSound(null, pos, SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 0.7F, 0.9F);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        super.onPlace(state, level, pos, before, moved);
        if (!before.is(this)) level.scheduleTick(pos, this, 1);
    }

    /** Whoever has put it there may have forgotten one of the two, like a schematic without what is in the blocks. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof Cell cell && state.getValue(OCCUPIED) != (cell.soul != null)) level.setBlock(pos, state.cycle(OCCUPIED), UPDATE_ALL);
    }

    /** Players in creative mode get no drops, but this is somebody. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && level.getBlockEntity(pos) instanceof Cell cell && cell.soul != null) {
            ItemStack stack = new ItemStack(this);
            stack.applyComponents(cell.collectComponents());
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
        builder.add(FACING, OCCUPIED);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new Cell(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? createTickerHelper(type, Content.PYLON_ENTITY.get(), Cell::watch) : null;
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int event, int value) {
        if (level.isClientSide && level.getBlockEntity(pos) instanceof Cell cell) {
            if (event == LEFT) cell.sinceLeft = 0;
            else if (cell.sinceOpened > Cell.OPENING) cell.open();
        }
        return true;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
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

    /** Remembers who is in there. */
    public static final class Cell extends BlockEntity {
        private static final String KEY = "Soul";
        /** Ticks that the cage takes to come to rest. */
        public static final int OPENING = 24;
        private static final int SIGHT = 7;

        @Nullable
        private Soul soul;
        // Only clients keep track of these. Whoever draws it without any ticks, such as Create on its contraptions, gets an open one that looks ahead.
        private int sinceOpened = OPENING + 1, sinceLeft = OPENING + 1;
        private float yaw, yawO, pitch, pitchO;

        public Cell(BlockPos pos, BlockState state) {
            super(Content.PYLON_ENTITY.get(), pos, state);
        }

        @Nullable
        public Soul soul() {
            return this.soul;
        }

        void set(@Nullable Soul soul) {
            this.soul = soul;
            this.setChanged();
            if (this.level == null) return;
            BlockState state = this.getBlockState().setValue(OCCUPIED, soul != null);
            this.level.setBlock(this.worldPosition, state, UPDATE_ALL);
            this.level.sendBlockUpdated(this.worldPosition, state, state, UPDATE_ALL);
        }

        // Looks

        private void open() {
            this.sinceOpened = 0;
        }

        private static void watch(Level level, BlockPos pos, BlockState state, Cell cell) {
            if (cell.sinceOpened <= OPENING) cell.sinceOpened++;
            if (cell.sinceLeft <= OPENING) cell.sinceLeft++;
            cell.yawO = cell.yaw;
            cell.pitchO = cell.pitch;
            if (cell.soul == null) return;
            Vec3 middle = Vec3.atCenterOf(pos);
            Player near = level.getNearestPlayer(middle.x, middle.y, middle.z, SIGHT, false);
            float yaw = 0, pitch = 0;
            if (near != null) {
                Vec3 way = near.getEyePosition().subtract(middle);
                yaw = Mth.wrapDegrees((float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90 - state.getValue(FACING).toYRot());
                pitch = Mth.clamp((float) -(Mth.atan2(way.y, way.horizontalDistance()) * Mth.RAD_TO_DEG), -35, 25);
            }
            cell.yaw = cell.yaw + Mth.wrapDegrees(yaw - cell.yaw) * 0.2F;
            cell.pitch += (pitch - cell.pitch) * 0.2F;
            RandomSource random = level.random;
            Metal metal = cell.soul.metal();
            if (random.nextInt(9) == 0) level.addParticle(metal == null ? ParticleTypes.SMALL_FLAME : Glint.flame(metal, 0.6F), pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.5 + random.nextDouble() * 0.4, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.02, 0);
            if (random.nextInt(160) == 0) level.playLocalSound(pos, SoundEvents.BLAZE_BURN, SoundSource.BLOCKS, 0.35F, 0.8F + random.nextFloat() * 0.4F, false);
        }

        /** Ticks since somebody has put it there, or a lot. */
        public float sinceOpened(float partialTick) {
            return this.sinceOpened > OPENING ? OPENING : Math.max(0, this.sinceOpened - 1 + partialTick);
        }

        public float sinceLeft(float partialTick) {
            return this.sinceLeft > OPENING ? OPENING : Math.max(0, this.sinceLeft - 1 + partialTick);
        }

        /** Where it looks, in degrees away from the front. */
        public float yaw(float partialTick) {
            return this.yawO + Mth.wrapDegrees(this.yaw - this.yawO) * partialTick;
        }

        public float pitch(float partialTick) {
            return Mth.lerp(partialTick, this.pitchO, this.pitch);
        }

        // Saving

        @Override
        protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.saveAdditional(tag, registries);
            if (this.soul != null) Soul.CODEC.encodeStart(NbtOps.INSTANCE, this.soul).ifSuccess(soul -> tag.put(KEY, soul));
        }

        @Override
        protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
            super.loadAdditional(tag, registries);
            Soul soul = tag.contains(KEY, Tag.TAG_COMPOUND) ? Soul.CODEC.parse(NbtOps.INSTANCE, tag.getCompound(KEY)).result().orElse(null) : null;
            // Still the same one, so that nobody has to draw it anew.
            if (soul == null || !soul.equals(this.soul)) this.soul = soul;
        }

        @Override
        public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
            CompoundTag tag = this.saveCustomOnly(registries);
            // Clients ignore an empty one, but have to know that somebody has left.
            tag.putBoolean("Empty", this.soul == null);
            return tag;
        }

        @Override
        public Packet<ClientGamePacketListener> getUpdatePacket() {
            return ClientboundBlockEntityDataPacket.create(this);
        }

        @Override
        protected void applyImplicitComponents(DataComponentInput input) {
            super.applyImplicitComponents(input);
            this.soul = input.get(Content.SOUL.get());
        }

        @Override
        protected void collectImplicitComponents(DataComponentMap.Builder builder) {
            super.collectImplicitComponents(builder);
            if (this.soul != null) builder.set(Content.SOUL.get(), this.soul);
        }

        @Override
        @Deprecated
        public void removeComponentsFromTag(CompoundTag tag) {
            tag.remove(KEY);
        }
    }
}
