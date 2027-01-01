package io.github.ashrielv.thebrine.hood;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Mount;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.property.Properties;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

/** Goes on top of a pylon, and lets its blaze into a caged pipe. All hoods of a network send their blazes to the same prism. As long as nobody is on their way it is only a block, and after that it unfolds like the hood of a stove, see {@link io.github.ashrielv.thebrine.client.metal.HoodRenderer}. */
public class BlazeHood extends BaseEntityBlock {
    public static final MapCodec<BlazeHood> CODEC = simpleCodec(BlazeHood::new);
    /** The same two as on a pylon: which side of a block it is on, and which way its front looks. */
    public static final DirectionProperty FACING = BlazePylon.FACING;
    public static final EnumProperty<AttachFace> FACE = BlazePylon.FACE;
    /** Whether all is well with its network. Then there is something smoldering behind the grate in its front. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int LIGHT = 5;
    private static final ResourceLocation WRENCH_SOUND = ResourceLocation.fromNamespaceAndPath("create", "wrench_remove");

    public BlazeHood(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACE, AttachFace.FLOOR).setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    /** Where the pipe goes on. The pylon is on the other side. */
    public static Direction top(BlockState state) {
        return Mount.of(state).top();
    }

    /** Points it that way. Below this front there may be a pylon, and then theirs are the same. */
    private static BlockState point(BlockState state, Direction top, Direction front) {
        return state.setValue(FACE, top == Direction.UP ? AttachFace.FLOOR : top == Direction.DOWN ? AttachFace.CEILING : AttachFace.WALL).setValue(FACING, top.getAxis().isHorizontal() ? top : front);
    }

    /** Turned as whatever is below it, if that is a pylon. */
    private static BlockState follow(BlockState state, BlockState below) {
        return below.getBlock() instanceof BlazePylon && Mount.of(below).top() == top(state) ? state.setValue(FACING, below.getValue(BlazePylon.FACING)) : state;
    }

    /** Where the hood of this pylon is, or null if it has none. */
    @Nullable
    public static BlockPos on(BlockGetter level, BlockPos pylon, BlockState state) {
        Direction top = Mount.of(state).top();
        BlockState there = level.getBlockState(pylon.relative(top));
        return there.getBlock() instanceof BlazeHood && top(there) == top ? pylon.relative(top) : null;
    }

    /** The same, with what it knows. */
    @Nullable
    public static HoodEntity at(BlockGetter level, BlockPos pylon, BlockState state) {
        BlockPos pos = on(level, pylon, state);
        return pos != null && level.getBlockEntity(pos) instanceof HoodEntity hood ? hood : null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction top = context.replacingClickedOnBlock() && !BlazePrism.isOnto(context) ? Direction.UP : context.getClickedFace();
        return follow(point(this.defaultBlockState(), top, context.getHorizontalDirection().getOpposite()), context.getLevel().getBlockState(context.getClickedPos().relative(top, -1)));
    }

    /** It also turns for a pylon that somebody puts below it later. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos near) {
        return side == top(state).getOpposite() ? follow(state, there) : state;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && level.getBlockEntity(pos) instanceof HoodEntity hood) hood.greet(server, placer instanceof ServerPlayer player ? player : null, stack.get(Content.HOOD_NETWORK.get()));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (!level.isClientSide && !before.is(this)) Pipes.changed();
    }

    /** If it does not only go somewhere else together with all around it, its network has to do without it. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel server) {
            Pipes.changed();
            if (!moving && level.getBlockEntity(pos) instanceof HoodEntity hood) hood.leave(server);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    /** Any wrench takes hoods, caged pipes and combinerators down while its owner sneaks. */
    public static void listen(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            Player player = event.getEntity();
            BlockState state = event.getLevel().getBlockState(event.getPos());
            if (!(state.getBlock() instanceof BlazeHood || state.getBlock() instanceof CagedPipe || state.getBlock() instanceof BlazeCombinerator) || !event.getItemStack().is(Tags.Items.TOOLS_WRENCH) || !player.mayBuild()) return;
            // The output of a combinerator is the only thing that one can turn. A pipe loses its casing first.
            boolean turns = !player.isShiftKeyDown(), cased = state.getBlock() instanceof CagedPipe && state.getValue(CagedPipe.CASED);
            if (turns && !cased && !(state.getBlock() instanceof BlazeCombinerator)) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            if (event.getLevel() instanceof ServerLevel level) {
                if (turns && cased) {
                    CagedPipe.encase(level, event.getPos(), null);
                    BuiltInRegistries.SOUND_EVENT.getOptional(WRENCH_SOUND).ifPresent(sound -> level.playSound(null, event.getPos(), sound, SoundSource.BLOCKS, 1, 0.9F));
                } else if (turns) BlazeCombinerator.turn(level, event.getPos(), state, event.getFace());
                else takeDown(level, event.getPos(), state, player);
            }
        });
    }

    private static void takeDown(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) return;
        if (!player.isCreative()) player.getInventory().placeItemBackInInventory(new ItemStack(state.getBlock()));
        level.destroyBlock(pos, false, player);
        BuiltInRegistries.SOUND_EVENT.getOptional(WRENCH_SOUND).ifPresent(sound -> level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 0.5F + level.random.nextFloat() * 0.5F));
    }

    // The block

    @Override
    protected MapCodec<? extends BlazeHood> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACE, FACING, LIT);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return CreateMod.isLoaded() ? CreateMod.newHood(pos, state) : new HoodEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Content.HOOD_ENTITY.get(), (at, pos, now, hood) -> hood.tick((ServerLevel) at));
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
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }
}
