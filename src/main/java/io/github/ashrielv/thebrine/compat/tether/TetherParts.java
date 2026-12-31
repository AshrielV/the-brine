package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.serialization.Codec;
import com.simibubi.create.api.contraption.BlockMovementChecks;
import io.github.ashrielv.thebrine.TheBrine;
import io.github.ashrielv.thebrine.deck.FlickerItem;
import io.github.ashrielv.thebrine.hood.Pipes;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;
import java.util.function.Consumer;

/** The blaze tether, the seeker, and their link. They are only there together with Sable and Create, so they are not among the rest of the content. */
public final class TetherParts {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(TheBrine.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(TheBrine.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, TheBrine.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, TheBrine.MODID);

    public static final DeferredBlock<BlazeTether> BLAZE_TETHER = BLOCKS.registerBlock("blaze_tether", BlazeTether::new, cage());
    public static final DeferredItem<FlickerItem> BLAZE_TETHER_ITEM = ITEMS.register("blaze_tether", () -> new FlickerItem(BLAZE_TETHER.get(), new Item.Properties().fireResistant()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TetherEntity>> TETHER_ENTITY = BLOCK_ENTITIES.register("blaze_tether", () -> BlockEntityType.Builder.of(TetherEntity::new, BLAZE_TETHER.get()).build(null));

    public static final DeferredBlock<BlazeSeeker> BLAZE_SEEKER = BLOCKS.registerBlock("blaze_seeker", BlazeSeeker::new, cage());
    public static final DeferredItem<FlickerItem> BLAZE_SEEKER_ITEM = ITEMS.register("blaze_seeker", () -> new FlickerItem(BLAZE_SEEKER.get(), new Item.Properties().fireResistant()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SeekerEntity>> SEEKER_ENTITY = BLOCK_ENTITIES.register("blaze_seeker", () -> BlockEntityType.Builder.of(SeekerEntity::new, BLAZE_SEEKER.get()).build(null));

    public static final DeferredBlock<TetherLink> TETHER_LINK = BLOCKS.registerBlock("tether_link", TetherLink::new, BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(1.5F, 6).sound(SoundType.NETHERITE_BLOCK).noOcclusion().noCollission().lightLevel(state -> state.getValue(TetherLink.POWERED) ? 7 : state.getValue(TetherLink.LINKED) ? 3 : 0));
    public static final DeferredItem<LinkItem> TETHER_LINK_ITEM = ITEMS.register("tether_link", () -> new LinkItem(TETHER_LINK.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LinkEntity>> LINK_ENTITY = BLOCK_ENTITIES.register("tether_link", () -> BlockEntityType.Builder.of(LinkEntity::new, TETHER_LINK.get()).build(null));
    /** On a link: which tether it belongs to. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> TUNED = COMPONENTS.registerComponentType("tether", builder -> builder.persistent(Codec.withAlternative(UUIDUtil.CODEC, UUIDUtil.STRING_CODEC)).networkSynchronized(UUIDUtil.STREAM_CODEC));
    /** The same for a helm: such a link belongs onto the side of a tether. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> HELM = COMPONENTS.registerComponentType("helm", builder -> builder.persistent(Codec.withAlternative(UUIDUtil.CODEC, UUIDUtil.STRING_CODEC)).networkSynchronized(UUIDUtil.STREAM_CODEC));
    /** The same for a prism, before the link goes onto a hood. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<UUID>> PRISM = COMPONENTS.registerComponentType("prism", builder -> builder.persistent(Codec.withAlternative(UUIDUtil.CODEC, UUIDUtil.STRING_CODEC)).networkSynchronized(UUIDUtil.STREAM_CODEC));

    private TetherParts() {
    }

    private static BlockBehaviour.Properties cage() {
        return BlockBehaviour.Properties.of()
            .mapColor(MapColor.METAL).strength(3, 12).sound(SoundType.NETHERITE_BLOCK).noOcclusion().isRedstoneConductor((state, level, pos) -> false).isSuffocating((state, level, pos) -> false)
            .isViewBlocking((state, level, pos) -> false).lightLevel(state -> state.getValue(BlazeTether.OCCUPIED) ? BlazeTether.LIGHT : 0);
    }

    public static void listen(IEventBus modBus, IEventBus bus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        TetherReadings.listen(modBus);
        // A link goes wherever the prism goes that it is on, and a tether does not tear a prism off its pylon.
        modBus.addListener((FMLCommonSetupEvent event) -> event.enqueueWork(() -> BlockMovementChecks.registerAttachedCheck((state, level, pos, side) ->
                state.getBlock() instanceof TetherLink ? BlockMovementChecks.CheckResult.of(side == state.getValue(TetherLink.FACING).getOpposite()) : Rig.isTogether(level, pos, state, pos.relative(side)) ? BlockMovementChecks.CheckResult.SUCCESS : BlockMovementChecks.CheckResult.PASS)));
        // Whoever crouches uses what is in their other hand instead of the block. An empty one means the tether anyway.
        bus.addListener((PlayerInteractEvent.RightClickBlock event) -> {
            if (event.getHand() == InteractionHand.MAIN_HAND && event.getItemStack().isEmpty() && event.getEntity().isSecondaryUseActive() && event.getLevel().getBlockEntity(event.getPos()) instanceof HolderEntity) event.setUseBlock(TriState.TRUE);
        });
        modBus.addListener((RegisterCapabilitiesEvent event) -> {
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TETHER_ENTITY.get(), (tether, side) -> tether.passage(side));
            event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, SEEKER_ENTITY.get(), (seeker, side) -> seeker.passage(side));
        });
        modBus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").optional().playToServer(Trigger.TYPE, Trigger.STREAM_CODEC, (trigger, context) -> trigger.handle(context.player()))
                .playToServer(Follow.TYPE, Follow.STREAM_CODEC, (follow, context) -> follow.handle(context.player())).playToClient(Flight.TYPE, Flight.STREAM_CODEC, (flight, context) -> Flight.listener.accept(flight)));
        Chase.listen(bus);
    }

    public static void addItems(Consumer<ItemLike> tab) {
        tab.accept(BLAZE_TETHER_ITEM);
        tab.accept(BLAZE_SEEKER_ITEM);
        tab.accept(TETHER_LINK_ITEM);
    }

    // For caged pipes, see Pipes

    public static boolean isEnd(BlockState state, Direction way) {
        return state.getBlock() instanceof BlazeTether && state.getValue(BlazeTether.TOP).getAxis() == way.getAxis();
    }

    @Nullable
    public static Pipes.Step down(ServerLevel level, BlockPos pos, Direction side) {
        HolderEntity tether = HolderEntity.under(level, pos);
        return tether == null || tether.mount().base() != side ? null : new Pipes.Step(tether.getBlockPos().relative(side), side);
    }

    @Nullable
    public static Pipes.Step through(ServerLevel level, Pipes.Step step) {
        if (!(level.getBlockEntity(step.pos()) instanceof HolderEntity tether)) return null;
        Mount mount = tether.mount();
        if (step.way() == mount.base()) return tether.isHolding() ? null : new Pipes.Step(step.pos().relative(step.way()), step.way());
        BlockPos above = step.way() == mount.top() ? tether.next(level) : null;
        return above == null ? null : new Pipes.Step(above, step.way());
    }

    /** Where the tether is that holds this sub-level, or null if it is free. */
    @Nullable
    public static BlockPos holder(ServerLevel level, UUID ship) {
        HolderEntity tether = HolderEntity.holder(level, ship);
        return tether == null ? null : tether.getBlockPos();
    }
}
