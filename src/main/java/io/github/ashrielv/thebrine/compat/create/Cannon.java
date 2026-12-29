package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity.CasingType;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.schematics.SchematicPrinter;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.ashrielv.thebrine.metal.Mason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * An invar blaze without fuel builds what is on a schematic that somebody has put somewhere. It goes about it like a schematicannon, but needs no gunpowder, is a good
 * deal faster, and carries everything on beams. When all blocks are in place it pours the fluids.
 */
final class Cannon {
    private static final String PLACED = "Placed", DONE = "Done", FLYING = "Flying";
    /** How many places it looks at in a tick at most, and for how long, in nanoseconds. Most of them are only air. */
    private static final int LOOKS = 3000;
    private static final long PATIENCE = 2_000_000;
    /** Ticks between two blocks, and until it looks again if something is missing. */
    private static final int PACE = 3, AGAIN = 10;

    private final InvarMason mason;
    private final SchematicPrinter printer = new SchematicPrinter();
    private final Pools pools;
    private final Map<Mason.Flight, LaunchedItem> flights = new HashMap<>();
    /** From before the world was saved. */
    private final List<CompoundTag> left = new ArrayList<>();
    /** Whether there is something wrong with the schematic, so that there is no use in trying again. */
    private boolean failed;
    /** Whether what is next could not be placed yet. */
    private boolean waiting;
    /** Whether all blocks are in place. */
    private boolean done;
    private int placed, pause;

    Cannon(InvarMason mason) {
        this.mason = mason;
        this.pools = new Pools(mason);
    }

    /** Somebody has pushed a button. */
    void reconsider() {
        this.pause = 0;
        // Whatever it has gone past already may have to be done now.
        if (this.printer.isLoaded()) this.printer.resetSchematic();
        this.waiting = this.done = false;
        this.pools.forget();
    }

    // Working

    void work(ServerLevel level, Supplies supplies) {
        this.resume(level);
        if (this.failed || this.pause > 0 && --this.pause > 0) return;
        if (this.done) {
            if (this.flights.isEmpty()) this.pools.work(level, supplies);
            return;
        }
        if (!this.printer.isLoaded() && !this.begin(level)) return;
        if (!this.waiting) this.mason.tell(Mason.Status.BUILDING, ItemStack.EMPTY, this.placed);
        long until = System.nanoTime() + PATIENCE;
        for (int looks = 0; looks < LOOKS && this.flights.size() < Mason.RODS; looks++) {
            if ((looks & 63) == 63 && System.nanoTime() > until) return;
            if (!this.waiting && !this.printer.advanceCurrentPos()) {
                this.done = true;
                if (this.mason.mode() == ReplaceMode.EMPTY) this.printer.sendBlockUpdates(level);
                this.printer.resetSchematic();
                this.mason.changed();
                return;
            }
            this.waiting = true;
            if (!level.isLoaded(this.printer.getCurrentTarget())) {
                this.mason.tell(Mason.Status.NOT_LOADED);
                this.pause = AGAIN;
                return;
            }
            if (this.isThere(level) || !this.printer.shouldPlaceCurrent(level, (pos, state, entity, there, other, solid) -> this.shouldPlace(level, pos, state, entity, there, other, solid))) {
                this.waiting = false;
                continue;
            }
            ItemRequirement needs = this.printer.getCurrentRequirement();
            Supplies.Order order = needs.isInvalid() ? null : supplies.find(needs.getRequiredItems());
            if (order == null && !needs.isInvalid() && !this.mason.skips()) {
                this.mason.tell(Mason.Status.MISSING, this.missing(supplies, needs), 0);
                this.pause = AGAIN;
                return;
            }
            this.waiting = false;
            if (order == null) continue;
            order.fetch();
            ItemStack icon = needs.isEmpty() || needs.getRequiredItems().isEmpty() ? ItemStack.EMPTY : needs.getRequiredItems().getFirst().stack;
            this.printer.handleCurrentTarget((target, state, entity) -> this.launchBlock(level, order.from(), target, icon, state, entity), (target, entity) -> this.launchEntity(level, order.from(), target, icon, entity));
            this.mason.tell(Mason.Status.BUILDING, ItemStack.EMPTY, this.placed);
            this.mason.changed();
            this.pause = PACE;
            return;
        }
    }

    /** Whether the next one is an entity that it has put there before. */
    private boolean isThere(ServerLevel level) {
        if (this.printer.getPrintStage() != SchematicPrinter.PrintStage.ENTITIES) return false;
        boolean[] there = {false};
        this.printer.handleCurrentTarget((target, state, entity) -> {
        }, (target, entity) -> there[0] = !level.getEntities((Entity) null, entity.getBoundingBox().inflate(0.1), one -> one.getType() == entity.getType() && one.position().closerThan(entity.position(), 0.1)).isEmpty());
        return there[0];
    }

    private ItemStack missing(Supplies supplies, ItemRequirement needs) {
        for (StackRequirement one : needs.getRequiredItems()) if (supplies.find(List.of(one)) == null) return one.stack;
        return needs.getRequiredItems().getFirst().stack;
    }

    /** Whether somebody has chosen a place in the world for it. */
    static boolean isPlaced(ItemStack schematic) {
        return schematic.has(AllDataComponents.SCHEMATIC_ANCHOR) && schematic.getOrDefault(AllDataComponents.SCHEMATIC_DEPLOYED, false);
    }

    /** Returns whether there is something to build. */
    private boolean begin(ServerLevel level) {
        ItemStack schematic = this.mason.schematic();
        if (!isPlaced(schematic)) {
            this.fail(Mason.Status.NOT_PLACED);
            return false;
        }
        if (this.mason.away(level, schematic.get(AllDataComponents.SCHEMATIC_ANCHOR)) > SchematicannonBlockEntity.MAX_ANCHOR_DISTANCE) {
            // It may be on a ship that comes closer.
            this.mason.tell(Mason.Status.TOO_FAR);
            this.pause = 40;
            return false;
        }
        this.printer.loadSchematic(schematic, level, true);
        if (this.printer.isLoaded() && !this.printer.isErrored() && !this.printer.isWorldEmpty()) return true;
        this.printer.resetSchematic();
        this.fail(Mason.Status.UNREADABLE);
        return false;
    }

    private void fail(Mason.Status status) {
        this.failed = true;
        this.mason.tell(status);
    }

    /** Only what is on its way gets there. Returns whether there is still something. */
    boolean rest() {
        this.pools.rest();
        return !this.flights.isEmpty();
    }

    // What goes where

    /** The rules of the schematicannon. Besides, nobody builds over the pylon and its containers. */
    private boolean shouldPlace(ServerLevel level, BlockPos pos, BlockState state, @Nullable BlockEntity entity, BlockState there, @Nullable BlockState other, boolean solid) {
        if (this.mason.isOwnPlace(pos) || this.mason.spares() && (there.hasBlockEntity() || other != null && other.hasBlockEntity()) || isOtherPart(state, entity)) return false;
        boolean free = !there.isRedstoneConductor(level, pos) && (other == null || !other.isRedstoneConductor(level, pos));
        return switch (this.mason.mode()) {
            case DONT_REPLACE -> !state.isAir() && free;
            case SOLID -> !state.isAir() && (solid || free);
            case ANY -> !state.isAir();
            case EMPTY -> true;
        };
    }

    /** Doors, beds and the like come in one piece. */
    private static boolean isOtherPart(BlockState state, @Nullable BlockEntity entity) {
        if (state.is(Blocks.STRUCTURE_VOID)) return true;
        ItemRequirement needs = ItemRequirement.of(state, entity);
        if (needs.isEmpty() || needs.isInvalid()) return false;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return true;
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD) return true;
        return state.getBlock() instanceof PistonHeadBlock || AllBlocks.BELT.has(state) && state.getValue(BeltBlock.PART) == BeltPart.MIDDLE;
    }

    private void launchBlock(ServerLevel level, BlockPos from, BlockPos target, ItemStack icon, BlockState state, @Nullable BlockEntity entity) {
        if (AllBlocks.BELT.has(state)) {
            BlockState stripped = SchematicannonBlockEntity.stripBeltIfNotLast(state);
            if (stripped.isAir()) return;
            if (entity instanceof BeltBlockEntity belt && AllBlocks.BELT.has(stripped)) this.launch(level, new LaunchedItem.ForBelt(from, target, AllItems.BELT_CONNECTOR.asStack(), stripped, casings(belt, target, stripped)), from, stripped);
            else this.launch(level, new LaunchedItem.ForBlockState(from, target, icon, stripped, null), from, stripped);
            return;
        }
        this.launch(level, new LaunchedItem.ForBlockState(from, target, icon, state, BlockHelper.prepareBlockEntityData(level, state, entity)), from, state);
    }

    private static CasingType[] casings(BeltBlockEntity belt, BlockPos target, BlockState last) {
        CasingType[] casings = new CasingType[belt.beltLength];
        Arrays.fill(casings, CasingType.NONE);
        BlockPos at = target;
        for (int i = 0; i < casings.length && at != null && belt.getLevel() != null; i++) {
            BlockState state = belt.getLevel().getBlockState(at);
            if (!(state.getBlock() instanceof BeltBlock) || !(belt.getLevel().getBlockEntity(at) instanceof BeltBlockEntity segment)) break;
            casings[i] = segment.casing;
            at = BeltBlock.nextSegmentPosition(state, at, last.getValue(BeltBlock.PART) != BeltPart.END);
        }
        return casings;
    }

    private void launchEntity(ServerLevel level, BlockPos from, BlockPos target, ItemStack icon, Entity entity) {
        this.launch(level, new LaunchedItem.ForEntity(from, target, icon, entity), from, Blocks.AIR.defaultBlockState());
    }

    private void launch(ServerLevel level, LaunchedItem item, BlockPos from, BlockState state) {
        int length = Mth.clamp((int) (10 + this.mason.away(level, item.target) * 0.35), 11, 26);
        this.flights.put(this.mason.send(level, from, item.target, state, state.isAir() ? item.stack.copy() : ItemStack.EMPTY, length), item);
        if (!state.isAir()) this.placed++;
        this.mason.sound(level, this.mason.middle(level, from), SoundEvents.AMETHYST_BLOCK_HIT, 0.7F, 1.3F + level.random.nextFloat() * 0.3F);
    }

    /** Some of these may be its own. */
    void land(ServerLevel level, List<Mason.Flight> landed) {
        for (Mason.Flight flight : landed) {
            LaunchedItem item = this.flights.remove(flight);
            if (item != null) this.place(level, item);
        }
    }

    private void place(ServerLevel level, LaunchedItem item) {
        this.mason.changed();
        if (!level.isLoaded(item.target)) {
            this.mason.giveBack(level, null, item.stack.copy());
            return;
        }
        BlockState before = level.getBlockState(item.target);
        item.ticksRemaining = 0;
        item.update(level);
        BlockState now = level.getBlockState(item.target);
        if (now != before && !now.isAir()) this.mason.sound(level, this.mason.middle(level, item.target), now.getSoundType(level, item.target, null).getPlaceSound(), 0.7F, 0.8F + level.random.nextFloat() * 0.2F);
    }

    /** What was on its way when the world was saved goes on from there. */
    private void resume(ServerLevel level) {
        if (this.left.isEmpty()) return;
        for (CompoundTag tag : this.left) this.place(level, LaunchedItem.fromNBT(tag, level.registryAccess(), level.holderLookup(Registries.BLOCK)));
        this.left.clear();
    }

    /** All that is in the air is there at once, and then it forgets about the schematic. */
    void finish(ServerLevel level) {
        this.resume(level);
        for (LaunchedItem item : List.copyOf(this.flights.values())) this.place(level, item);
        this.forget();
    }

    void forget() {
        this.flights.clear();
        this.left.clear();
        if (this.printer.isLoaded()) this.printer.resetSchematic();
        this.pools.forget();
        this.failed = this.waiting = this.done = false;
        this.placed = this.pause = 0;
    }

    // Saving

    /** Where it was does not matter. It begins anew, and leaves out all that is there already. */
    void save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt(PLACED, this.placed);
        tag.putBoolean(DONE, this.done);
        ListTag flying = new ListTag();
        flying.addAll(this.left);
        for (LaunchedItem item : this.flights.values()) flying.add(item.serializeNBT(registries));
        tag.put(FLYING, flying);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.forget();
        this.placed = tag.getInt(PLACED);
        this.done = tag.getBoolean(DONE);
        for (Tag item : tag.getList(FLYING, Tag.TAG_COMPOUND)) this.left.add((CompoundTag) item);
    }
}
