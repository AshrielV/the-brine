package io.github.ashrielv.thebrine.pet;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.deck.CageBlock;
import io.github.ashrielv.thebrine.deck.Captive;
import io.github.ashrielv.thebrine.hood.BlazeHood;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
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
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/** A brazier with a cage that opens like a mouth, for one blaze. Whoever breaks the block or takes it down with a wrench has the blaze in the item, and only from there it gets out, see {@link PylonItem}. */
public class BlazePylon extends BaseEntityBlock {
    public static final MapCodec<BlazePylon> CODEC = simpleCodec(BlazePylon::new);
    /** Where the blaze looks. If the pylon is on a wall, that is away from it. */
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** What its base is on. All that depends on it asks {@link Mount}. */
    public static final EnumProperty<AttachFace> FACE = BlockStateProperties.ATTACH_FACE;
    /** Only for the light. Who is in there is up to the block entity, see {@link #tick}. */
    public static final BooleanProperty OCCUPIED = BooleanProperty.create("occupied");
    public static final int LIGHT = 13;
    /** Whether its cage is open. With Create that depends on what the blaze is doing. */
    public static final BooleanProperty OPEN = BlockStateProperties.OPEN;
    /** Of Create, so it is only there with it. */
    private static final ResourceLocation WRENCH_SOUND = ResourceLocation.fromNamespaceAndPath("create", "wrench_remove");
    /** The event that tells clients that the blaze in there cannot get out. */
    public static final int COMPLAINT = 1;
    /** The brazier and the cage, and the plaques in the front and in the back, which stand out a little. */
    private static final VoxelShape[] BODY = {Block.box(0, 0, 0, 16, 3, 16), Block.box(2, 3, 2, 14, 13, 14)}, PLAQUES = {Block.box(4, 0, -1, 12, 6, 1), Block.box(4, 0, 15, 12, 6, 17)};
    private static final Map<Mount, VoxelShape> SOLID = new HashMap<>(), OUTLINE = new HashMap<>();

    static {
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Mount mount = Mount.of(face, facing);
                VoxelShape solid = turned(mount, BODY);
                SOLID.put(mount, solid);
                OUTLINE.put(mount, Shapes.or(solid, turned(mount, PLAQUES)));
            }
        }
    }

    public BlazePylon(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACE, AttachFace.FLOOR).setValue(FACING, Direction.NORTH).setValue(OCCUPIED, false).setValue(OPEN, true));
    }

    private static VoxelShape turned(Mount mount, VoxelShape[] parts) {
        return Arrays.stream(parts).map(part -> Shapes.create(mount.box(part.bounds()))).reduce(Shapes.empty(), Shapes::or);
    }

    /** Whether there is something at the top of its cage, so that it cannot open. A prism has room for that, and a hood takes the blaze through the bars. */
    public static boolean isCovered(BlockGetter level, BlockPos pos, BlockState state) {
        return !level.getBlockState(pos.relative(Mount.of(state).top())).isAir() && BlazePrism.on(level, pos, state) == null && BlazeHood.on(level, pos, state) == null;
    }

    /** Turned in any way, also onto its side. */
    public static BlockState turn(BlockState state, UnaryOperator<Direction> turned) {
        Mount mount = Mount.of(state);
        Direction top = turned.apply(mount.top());
        return point(state, top, turned.apply(mount.front()));
    }

    /** @param front where the blaze looks if the top of the cage points up or down */
    private static BlockState point(BlockState state, Direction top, Direction front) {
        AttachFace face = top == Direction.UP ? AttachFace.FLOOR : top == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL;
        return state.setValue(FACE, face).setValue(FACING, face == AttachFace.WALL ? top : front);
    }

    // Putting it down and picking it up

    /** Its base is on whatever has been clicked, unless that was grass or the like, which is gone then. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction top = context.replacingClickedOnBlock() ? Direction.UP : context.getClickedFace();
        return point(this.defaultBlockState(), top, context.getHorizontalDirection().getOpposite()).setValue(OCCUPIED, context.getItemInHand().has(Content.SOUL.get())).setValue(OPEN, !context.getItemInHand().has(Content.SOUL.get()));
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
     * The cage of an item with somebody in it is shut, and without Create it opens now, and stays like that until somebody shuts it, or puts something on top of it.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Pylon pylon = Pylon.at(level, pos);
        if (pylon == null) return;
        boolean covered = pylon.lookUp(level);
        BlockState right = state.setValue(OCCUPIED, pylon.soul() != null);
        // An empty one stays the way that somebody has left it.
        if (pylon.soul() == null) right = right.setValue(OPEN, state.getValue(OPEN) || state.getValue(OCCUPIED));
        else if (!CreateMod.isLoaded()) right = right.setValue(OPEN, pylon.isKeptOpen() && !covered);
        if (right != state) move(level, pos, state, right);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos near) {
        if (side == Mount.of(state).top()) level.scheduleTick(pos, this, 1);
        return super.updateShape(state, side, there, level, pos, near);
    }

    @Override
    protected boolean triggerEvent(BlockState state, Level level, BlockPos pos, int id, int value) {
        Pylon pylon = Pylon.at(level, pos);
        if (id != COMPLAINT || pylon == null) return super.triggerEvent(state, level, pos, id, value);
        pylon.begin(value != 0);
        return true;
    }

    /** Changes the state, with the sounds of the cage if that opens or closes. */
    public static void move(ServerLevel level, BlockPos pos, BlockState state, BlockState next) {
        level.setBlock(pos, next, UPDATE_ALL);
        boolean open = next.getValue(OPEN);
        if (open == state.getValue(OPEN) || state.getValue(OCCUPIED) && !next.getValue(OCCUPIED)) return;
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

    /** In creative mode the spawn egg of a blaze decides who is in there, like that of anybody does with a spawner. Runs on both sides. Returns whether it was one. */
    private boolean hatch(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player) {
        if (!player.isCreative() || !Soul.isEgg(stack)) return false;
        if (!(level instanceof ServerLevel server) || !(((SpawnEggItem) stack.getItem()).getType(stack).create(server) instanceof Blaze blaze)) return true;
        blaze.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        EventHooks.finalizeMobSpawn(blaze, server, server.getCurrentDifficultyAt(pos), MobSpawnType.SPAWN_EGG, null);
        // The egg may have a name.
        EntityType.<Blaze>createDefaultStackConfig(server, stack, player).accept(blaze);
        BlockState next = Content.BLAZE_PYLON.get().withPropertiesOf(state).setValue(OCCUPIED, true);
        if (!state.getValue(OCCUPIED)) next = next.setValue(OPEN, false);
        if (next != state) move(server, pos, state, next);
        Pylon pylon = Pylon.at(server, pos);
        if (pylon == null) return true;
        if (pylon.placer() == null) pylon.setPlacer(player.getUUID());
        pylon.take(Soul.of(blaze));
        pylon.setChanged();
        server.sendBlockUpdated(pos, next, next, UPDATE_ALL);
        server.scheduleTick(pos, next.getBlock(), 1);
        return true;
    }

    /** With Create, it also takes its fuel out of a bucket. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (this.hatch(stack, state, level, pos, player)) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        if (level.getBlockEntity(pos) instanceof Pylon.Holder holder && holder.feed(player, hand)) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        if (!(this instanceof LitPylon) && !state.getValue(OCCUPIED) && LitPylon.light(stack, state, level, pos, player, hand)) return ItemInteractionResult.sidedSuccess(level.isClientSide);
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    /** An empty hand decides whether the cage stays open while the blaze is idle. If nobody is in there, it opens and shuts it. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (!state.getValue(OCCUPIED)) {
            if (level instanceof ServerLevel server) move(server, pos, state, state.cycle(OPEN));
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (level instanceof ServerLevel server && Pylon.at(level, pos) instanceof Pylon pylon) {
            boolean open = !pylon.isKeptOpen();
            pylon.setKeptOpen(open);
            // With Create it depends on what the blaze is doing.
            if (!CreateMod.isLoaded()) this.tick(state, server, pos, server.random);
            if (open && pylon.lookUp(server)) pylon.complain(server);
            player.displayClientMessage(Component.translatable(open ? "the_brine.pylon.stays_open" : "the_brine.pylon.closes"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Any wrench takes it down while its owner sneaks, like a machine of Create, and nobody gets lost on the way. */
    public static void listen(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            Player player = event.getEntity();
            BlockState state = event.getLevel().getBlockState(event.getPos());
            if (!(state.getBlock() instanceof BlazePylon || state.getBlock() instanceof CageBlock) || !event.getItemStack().is(Tags.Items.TOOLS_WRENCH) || !player.isShiftKeyDown() || !player.mayBuild()) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            if (event.getLevel() instanceof ServerLevel level) takeDown(level, event.getPos(), state, player, event.getItemStack());
        });
    }

    private static void takeDown(ServerLevel level, BlockPos pos, BlockState state, Player player, ItemStack wrench) {
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) return;
        Pylon pylon = Pylon.at(level, pos);
        Captive captive = Captive.at(level, pos);
        // As with other machines there is nothing for players in creative mode, unless there is somebody in it.
        if (!player.isCreative() || pylon != null && pylon.soul() != null || captive != null && !captive.isEmpty()) {
            for (ItemStack drop : getDrops(state, level, pos, level.getBlockEntity(pos), player, wrench)) player.getInventory().placeItemBackInInventory(drop);
        }
        level.destroyBlock(pos, false, player);
        BuiltInRegistries.SOUND_EVENT.getOptional(WRENCH_SOUND).ifPresent(sound -> level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 0.5F + level.random.nextFloat() * 0.5F));
    }

    // The block

    @Override
    protected MapCodec<? extends BlazePylon> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, OCCUPIED, OPEN);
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
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE.get(Mount.of(state));
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SOLID.get(Mount.of(state));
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
