package io.github.ashrielv.thebrine.prism;

import com.mojang.serialization.MapCodec;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.CreateMod;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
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
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * Two blocks that go on top of a pylon without keeping its cage shut: a chamber of glass, and a burner with a nozzle. The blaze of the pylon flies up into the chamber and does something else there than it would in its cage, see {@link Ascent}.
 * All that the prism does is up to that pylon. Without one it is only glass and steel.
 */
public class BlazePrism extends BaseEntityBlock {
    public enum Part implements StringRepresentable {
        /** Next to the pylon. It has the block entity, and it is the one that drops the item. */
        CHAMBER("chamber"), BURNER("burner");

        private final String name;

        Part(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return this.name;
        }
    }

    public static final MapCodec<BlazePrism> CODEC = simpleCodec(BlazePrism::new);
    /** Where its nozzle points. */
    public static final DirectionProperty FACING = BlockStateProperties.FACING;
    /** Along which axis its ports are. That only matters if it is upright, as they are level otherwise. */
    public static final EnumProperty<Direction.Axis> PORTS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    /** Whether the crystal in the nozzle shines. */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** Whether there is a casing around it. Which one that is only the chamber knows. */
    public static final BooleanProperty CASED = BooleanProperty.create("cased");
    /** All that fit around it. Create says which those are, and mods that add some to that. */
    public static final TagKey<Block> CASINGS = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("create", "casing"));
    public static final int LIGHT = 10;
    private static final ResourceLocation WRENCH_SOUND = ResourceLocation.fromNamespaceAndPath("create", "wrench_remove");
    private static final VoxelShape[] CHAMBER = {Block.box(1, 0, 1, 15, 2, 15), Block.box(2, 2, 2, 14, 14, 14), Block.box(1, 14, 1, 15, 16, 15)};
    private static final VoxelShape[] BURNER = {Block.box(2, 0, 2, 14, 3, 14), Block.box(1.5, 3, 1.5, 14.5, 10, 14.5), Block.box(3.5, 10, 3.5, 12.5, 16, 12.5)};
    /** Four thin walls around each axis, with nothing at the ends. */
    private static final Map<Direction.Axis, VoxelShape> SIDES = Map.of(Direction.Axis.X, Shapes.or(Block.box(0, 0, 0, 16, 1, 16), Block.box(0, 15, 0, 16, 16, 16), Block.box(0, 0, 0, 16, 16, 1), Block.box(0, 0, 15, 16, 16, 16)),
            Direction.Axis.Y, Shapes.or(Block.box(0, 0, 0, 1, 16, 16), Block.box(15, 0, 0, 16, 16, 16), Block.box(0, 0, 0, 16, 16, 1), Block.box(0, 0, 15, 16, 16, 16)),
            Direction.Axis.Z, Shapes.or(Block.box(0, 0, 0, 16, 1, 16), Block.box(0, 15, 0, 16, 16, 16), Block.box(0, 0, 0, 1, 16, 16), Block.box(15, 0, 0, 16, 16, 16)));
    private static final Map<Mount, VoxelShape> CHAMBERS = new HashMap<>(), BURNERS = new HashMap<>();

    static {
        for (AttachFace face : AttachFace.values()) {
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                Mount mount = Mount.of(face, facing);
                CHAMBERS.put(mount, turned(mount, CHAMBER));
                BURNERS.put(mount, turned(mount, BURNER));
            }
        }
    }

    public BlazePrism(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.UP).setValue(PORTS, Direction.Axis.X).setValue(PART, Part.CHAMBER).setValue(LIT, false).setValue(CASED, false));
    }

    private static VoxelShape turned(Mount mount, VoxelShape[] parts) {
        return Arrays.stream(parts).map(part -> Shapes.create(mount.box(part.bounds()))).reduce(Shapes.empty(), Shapes::or);
    }

    // Which way it points

    /** The same as that of a pylon below it, except that this one does not have a front. */
    public static Mount mount(BlockState state) {
        Direction top = state.getValue(FACING);
        if (top.getAxis().isHorizontal()) return Mount.of(AttachFace.WALL, top);
        return Mount.of(top == Direction.UP ? AttachFace.FLOOR : AttachFace.CEILING, state.getValue(PORTS) == Direction.Axis.X ? Direction.NORTH : Direction.EAST);
    }

    /** Along which axis the halves of the cage of a pylon fold out. There are no plaques on those sides. */
    private static Direction.Axis ports(Mount mount) {
        return level(mount.isOnWall() ? mount.top() : mount.front());
    }

    /** The level axis across this direction. */
    private static Direction.Axis level(Direction way) {
        return way.getAxis() == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X;
    }

    private static BlockState point(BlockState state, Direction top, Direction.Axis ports) {
        return state.setValue(FACING, top).setValue(PORTS, top.getAxis().isHorizontal() ? level(top) : ports);
    }

    /** Turned in any way, also onto its side. */
    public static BlockState turn(BlockState state, UnaryOperator<Direction> turned) {
        Direction.Axis ports = turned.apply(Direction.fromAxisAndDirection(state.getValue(PORTS), Direction.AxisDirection.POSITIVE)).getAxis();
        return point(state, turned.apply(state.getValue(FACING)), ports.isHorizontal() ? ports : Direction.Axis.X);
    }

    /** Where the other half is. */
    public static BlockPos other(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING), state.getValue(PART) == Part.CHAMBER ? 1 : -1);
    }

    private static boolean belongs(BlockState one, BlockState other) {
        return other.getBlock() instanceof BlazePrism && one.getValue(FACING) == other.getValue(FACING) && one.getValue(PART) != other.getValue(PART);
    }

    /** Where the chamber of a prism is that points the same way as this pylon and is in one piece, or null if there is none. */
    @Nullable
    public static BlockPos on(BlockGetter level, BlockPos pylon, BlockState state) {
        Mount mount = Mount.of(state);
        BlockPos pos = pylon.relative(mount.top());
        BlockState there = level.getBlockState(pos);
        if (!(there.getBlock() instanceof BlazePrism) || there.getValue(PART) != Part.CHAMBER || there.getValue(FACING) != mount.top()) return null;
        return belongs(there, level.getBlockState(other(pos, there))) ? pos : null;
    }

    /** Where the pylon would be that this half of a prism belongs to. */
    public static BlockPos below(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING), state.getValue(PART) == Part.CHAMBER ? -1 : -2);
    }

    // Putting it down

    /** Whoever clicks on a pylon wants to have it on top of that, no matter from which side. */
    public static BlockPlaceContext onto(BlockPlaceContext context) {
        BlockPos clicked = context.replacingClickedOnBlock() ? context.getClickedPos() : context.getClickedPos().relative(context.getClickedFace(), -1);
        BlockState state = context.getLevel().getBlockState(clicked);
        if (!(state.getBlock() instanceof BlazePylon)) return context;
        Direction top = Mount.of(state).top();
        return new Onto(BlockPlaceContext.at(context, clicked.relative(top), top), clicked.relative(top));
    }

    /** Whether that is what {@link #onto} has made of a click. */
    public static boolean isOnto(BlockPlaceContext context) {
        return context instanceof Onto;
    }

    /** Says where it goes even if there is something else in the way, so that somebody can point that out. */
    private static final class Onto extends BlockPlaceContext {
        private final BlockPos pos;

        Onto(BlockPlaceContext context, BlockPos pos) {
            super(context);
            this.pos = pos;
        }

        @Override
        public BlockPos getClickedPos() {
            return this.pos;
        }

        @Override
        public boolean canPlace() {
            return this.getLevel().getBlockState(this.pos).canBeReplaced(this);
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction top = context.replacingClickedOnBlock() && !(context instanceof Onto) ? Direction.UP : context.getClickedFace();
        BlockState below = context.getLevel().getBlockState(context.getClickedPos().relative(top, -1));
        Direction.Axis ports = below.getBlock() instanceof BlazePylon && Mount.of(below).top() == top ? ports(Mount.of(below)) : context.getHorizontalDirection().getClockWise().getAxis();
        return point(this.defaultBlockState(), top, ports);
    }

    /** Whether there is room for both halves. */
    static boolean fits(BlockPlaceContext context, BlockState state) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos(), other = other(pos, state);
        return level.getBlockState(pos).canBeReplaced(context) && level.getBlockState(other).canBeReplaced(BlockPlaceContext.at(context, other, state.getValue(FACING))) && !level.isOutsideBuildHeight(other) && level.getWorldBorder().isWithinBounds(other);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(other(pos, state), state.setValue(PART, Part.BURNER), UPDATE_ALL);
    }

    // Keeping both halves together

    /** One half goes with the other. It also turns so that it fits a pylon that somebody puts below it later. */
    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState there, LevelAccessor level, BlockPos pos, BlockPos near) {
        boolean chamber = state.getValue(PART) == Part.CHAMBER;
        Direction top = state.getValue(FACING);
        if (side == (chamber ? top : top.getOpposite())) {
            if (!belongs(state, there)) return Blocks.AIR.defaultBlockState();
            if (!chamber) return state.setValue(PORTS, there.getValue(PORTS)).setValue(CASED, there.getValue(CASED));
        }
        if (chamber && side == top.getOpposite() && there.getBlock() instanceof BlazePylon && Mount.of(there).top() == top) return state.setValue(PORTS, ports(Mount.of(there)));
        return super.updateShape(state, side, there, level, pos, near);
    }

    /** As with a door, nobody in creative mode gets one for the half that falls apart on its own. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && state.getValue(PART) == Part.BURNER && (player.isCreative() || !player.hasCorrectToolForDrops(state, level, pos))) {
            BlockPos other = other(pos, state);
            BlockState chamber = level.getBlockState(other);
            if (belongs(state, chamber)) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, LevelEvent.PARTICLES_DESTROY_BLOCK, other, Block.getId(chamber));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Any wrench takes it down while its owner sneaks, like the pylon. */
    public static void listen(IEventBus bus) {
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            Player player = event.getEntity();
            BlockState state = event.getLevel().getBlockState(event.getPos());
            if (!(state.getBlock() instanceof BlazePrism) || !event.getItemStack().is(Tags.Items.TOOLS_WRENCH) || !player.isShiftKeyDown() && !state.getValue(CASED) || !player.mayBuild()) return;
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
            if (!(event.getLevel() instanceof ServerLevel level)) return;
            if (player.isShiftKeyDown()) takeDown(level, event.getPos(), state, player);
            else {
                encase(level, event.getPos(), null);
                BuiltInRegistries.SOUND_EVENT.getOptional(WRENCH_SOUND).ifPresent(sound -> level.playSound(null, event.getPos(), sound, SoundSource.BLOCKS, 1, 0.5F + level.random.nextFloat() * 0.5F));
            }
        });
    }

    private static void takeDown(ServerLevel level, BlockPos pos, BlockState state, Player player) {
        if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, pos, state, player)).isCanceled()) return;
        if (!player.isCreative()) player.getInventory().placeItemBackInInventory(new ItemStack(state.getBlock()));
        BlockPos other = other(pos, state);
        if (belongs(state, level.getBlockState(other))) level.setBlock(other, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_SUPPRESS_DROPS | UPDATE_KNOWN_SHAPE);
        level.destroyBlock(pos, false, player);
        BuiltInRegistries.SOUND_EVENT.getOptional(WRENCH_SOUND).ifPresent(sound -> level.playSound(null, pos, sound, SoundSource.BLOCKS, 1, 0.5F + level.random.nextFloat() * 0.5F));
    }

    /** Whether a pipe that goes this way ends at the back of a prism there, where its pylon would be. */
    public static boolean isBack(BlockState there, Direction way) {
        return there.getBlock() instanceof BlazePrism && there.getValue(PART) == Part.CHAMBER && there.getValue(FACING) == way;
    }

    /** Puts a casing around both halves, or takes it off again if that is null. As with the machines of Create, nobody loses or gets one for that. */
    public static boolean encase(ServerLevel level, BlockPos pos, @Nullable Block casing) {
        PrismEntity chamber = PrismEntity.at(level, pos);
        if (chamber == null || chamber.casing() == casing) return false;
        chamber.setCasing(casing);
        BlockState state = chamber.getBlockState();
        // The other half does the same.
        level.setBlockAndUpdate(chamber.getBlockPos(), state.setValue(CASED, casing != null));
        return true;
    }

    /** What the blaze needs can also be put in there by hand, and a casing goes around it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem item && item.getBlock().builtInRegistryHolder().is(CASINGS) && player.mayBuild() && PrismEntity.at(level, pos) instanceof PrismEntity prism && prism.casing() != item.getBlock()) {
            if (level instanceof ServerLevel server) {
                encase(server, pos, item.getBlock());
                SoundType sound = item.getBlock().defaultBlockState().getSoundType(level, pos, player);
                level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (stack.isEmpty() || !(level.getBlockEntity(pos) instanceof PrismEntity chamber)) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        ItemStack rest = chamber.store().insert(stack, level.isClientSide);
        if (rest.getCount() == stack.getCount()) return super.useItemOn(stack, state, level, pos, player, hand, hit);
        if (!level.isClientSide) {
            player.setItemInHand(hand, player.isCreative() ? stack : rest);
            level.playSound(null, pos, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.7F, 1.2F);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    /** Whoever moves it has emptied it before. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof PrismEntity chamber) {
            for (ItemStack stack : chamber.store().all()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack.copy());
            chamber.store().clear();
            chamber.guest().destroyed();
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /** The same at both halves. */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(state.getValue(PART) == Part.CHAMBER ? pos : other(pos, state)) instanceof PrismEntity chamber ? chamber.reading() : 0;
    }

    /** Lets the crystal shine, or not. Nobody but those who see it has to know. */
    public static void light(ServerLevel level, BlockPos chamber, boolean lit) {
        BlockState state = level.getBlockState(chamber);
        if (!(state.getBlock() instanceof BlazePrism) || state.getValue(PART) != Part.CHAMBER) return;
        BlockPos pos = other(chamber, state);
        BlockState burner = level.getBlockState(pos);
        if (belongs(state, burner) && burner.getValue(LIT) != lit) level.setBlock(pos, burner.setValue(LIT, lit), UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
    }

    // The block

    @Override
    protected MapCodec<? extends BlazePrism> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, PORTS, PART, LIT, CASED);
    }

    @Override
    @Nullable
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) != Part.CHAMBER ? null : CreateMod.isLoaded() ? CreateMod.newChamber(pos, state) : new PrismEntity(pos, state);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, Content.PRISM_ENTITY.get(), (at, pos, now, entity) -> entity.tick(at));
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (state.getValue(CASED)) return Shapes.block();
        return (state.getValue(PART) == Part.CHAMBER ? CHAMBERS : BURNERS).get(mount(state));
    }

    /** Levers, buttons and the like go on the sides of the burner, next to the nozzle. See {@link io.github.ashrielv.thebrine.client.metal.PrismRenderer} for what holds them there. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        if (state.getValue(CASED)) return Shapes.block();
        return state.getValue(PART) == Part.CHAMBER ? super.getBlockSupportShape(state, level, pos) : SIDES.get(state.getValue(FACING).getAxis());
    }

    /** What is in there shines through. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state, BlockGetter level, BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turn(state, rotation::rotate);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return turn(state, mirror::mirror);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** In a casing it passes for one, so that the casings around it connect to it. */
    @Override
    public BlockState getAppearance(BlockState state, BlockAndTintGetter level, BlockPos pos, Direction side, @Nullable BlockState asks, @Nullable BlockPos from) {
        PrismEntity prism = state.getValue(CASED) ? PrismEntity.at(level, pos) : null;
        return prism == null || prism.casing() == null ? state : prism.casing().defaultBlockState();
    }
}
