package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity.CasingType;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.ItemUseType;
import com.simibubi.create.content.schematics.requirement.ItemRequirement.StackRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.InvarRune;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.metal.Stain;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The place that a fueled invar blaze watches over. Whatever breaks there while it is awake it takes to itself, and puts back at once. What is gone for other reasons it
 * replaces with what is in the containers next to it, or shows where something is missing.
 */
final class SavePoint {
    private static final String PLAN = "Plan", CREDITS = "Credits", CELL = "Cell", KEPT = "Kept", PARTS = "Parts", WHOLE = "Whole", REAL = "Real";
    /** Ticks in which it has looked at every place once, and until it believes that something is gone. */
    private static final int ROUND = 20, SURE = 20;
    /** How many blocks can fly at once, how many places it looks up in its containers in a tick, and for how many it finds out whether something can go back there. */
    private static final int BEAMS = 8, LOOKS = 24, CHECKS = 64;
    /** Ticks until it tries again if something did not stay where it has put it. */
    private static final int LATER = 100;
    /** How many blocks that are in the way it deals with at once, and how many red runes there are. */
    private static final int DOOMED = 6, RED = 96;
    /** Contraptions this far away may still have blocks that belong here. */
    private static final double AROUND = 32;
    /** How far around the place it picks up what has dropped. */
    private static final double REACH = 2;

    /**
     * Something that has broken and is still to be put back.
     *
     * @param kept  the block as an item, if there is something in it, such as a shulker box, or nothing
     * @param parts what was in it besides the block itself, like the casing around a pipe
     * @param whole whether that was everything that should have been
     * @param real  whether anybody could have taken the block along at all, so that there is something to give back
     */
    private record Credit(ItemStack kept, List<ItemStack> parts, boolean whole, boolean real) {
        private static final Credit PLAIN = new Credit(ItemStack.EMPTY, List.of(), true, true);
    }

    /** Whatever drops while a block goes is caught here instead, in this level. */
    @Nullable
    private static List<ItemEntity> net;
    @Nullable
    private static ServerLevel under;

    private final InvarMason mason;
    @Nullable
    private Plan plan;
    /** Why there is none, if somebody has looked already. */
    @Nullable
    private Mason.Status problem;
    private final TreeMap<Integer, Credit> credits = new TreeMap<>();
    /** Where something is not as it should be, and since when. */
    private final TreeMap<Integer, Long> wrong = new TreeMap<>();
    /** Those where it does not have what is missing. */
    private final TreeSet<Integer> lacking = new TreeSet<>();
    /** Blocks that are in the way, and for how many ticks they have had a rune. */
    private final Map<Integer, Integer> doomed = new HashMap<>();
    /** What it turned back once without any success. */
    private final Map<Integer, BlockState> stubborn = new HashMap<>();
    /** Where something did not stay, and when. */
    private final Map<Integer, Long> failed = new HashMap<>();
    private final Map<Mason.Flight, Integer> flights = new HashMap<>();
    /** What a contraption has with it right now. */
    private final Set<Integer> away = new HashSet<>();
    private int cursor, looked, checked = -1;

    SavePoint(InvarMason mason) {
        this.mason = mason;
    }

    /** Only with Create, on both sides. */
    static void catchDrops(EntityJoinLevelEvent event) {
        if (net == null || event.getLevel() != under || !(event.getEntity() instanceof ItemEntity item)) return;
        net.add(item);
        event.setCanceled(true);
    }

    private BlockPos home() {
        return this.mason.home();
    }

    // Working

    void work(ServerLevel level, Supplies supplies) {
        if (this.plan == null && this.problem == null) {
            Plan.Reading reading = Plan.read(level, this.mason.schematic(), this.home());
            this.plan = reading.plan();
            this.problem = reading.problem();
            this.mason.changed();
        }
        if (this.plan == null) {
            this.mason.guard(false);
            this.mason.tell(this.problem);
            return;
        }
        this.mason.guard(true);
        this.look(level);
        this.doom(level, supplies);
        this.mend(level, supplies);
        this.show(level);
    }

    /** It must not do anything any more, but what is on its way gets there. Returns whether there is still something. */
    boolean rest() {
        this.mason.guard(false);
        if (!this.wrong.isEmpty() || !this.lacking.isEmpty() || !this.doomed.isEmpty()) {
            this.wrong.clear();
            this.lacking.clear();
            this.doomed.clear();
        }
        this.mason.showRunes(List.of());
        return !this.flights.isEmpty();
    }

    /** Goes through all places, some of them in every tick. */
    private void look(ServerLevel level) {
        Plan plan = this.plan;
        if (this.cursor == 0) this.findContraptions(level);
        int until = Math.min(this.cursor + (plan.cells() + ROUND - 1) / ROUND, plan.cells());
        long now = level.getGameTime();
        for (; this.cursor < until; this.cursor++) {
            int cell = this.cursor;
            if (!plan.asks(cell)) continue;
            BlockPos pos = plan.place(cell, this.home());
            BlockState there = level.isLoaded(pos) ? level.getBlockState(pos) : null;
            if (there == null || there.is(Blocks.MOVING_PISTON) || this.away.contains(cell) || plan.matches(cell, there)) {
                this.wrong.remove(cell);
                this.lacking.remove(cell);
                this.doomed.remove(cell);
                // Create has it, and may want to put it back.
                if (there != null && there.is(Content.STAND_IN) && this.away.contains(cell)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                else if (there != null && !there.is(Blocks.MOVING_PISTON)) this.straighten(level, cell, pos, there);
            } else {
                this.wrong.putIfAbsent(cell, now);
                if (there.isAir()) Mason.bridge(level, pos);
            }
        }
        if (this.cursor >= plan.cells()) this.cursor = 0;
    }

    /** What is a part of something that moves has not broken, and will be back. */
    private void findContraptions(ServerLevel level) {
        this.away.clear();
        BlockPos low = this.plan.place(0, this.home()), high = this.plan.place(this.plan.cells() - 1, this.home());
        for (AbstractContraptionEntity entity : level.getEntitiesOfClass(AbstractContraptionEntity.class, AABB.encapsulatingFullBlocks(low, high).inflate(AROUND))) {
            Contraption contraption = entity.getContraption();
            if (contraption == null || contraption.anchor == null) continue;
            for (BlockPos pos : contraption.getBlocks().keySet()) {
                int cell = this.plan.cell(pos.offset(contraption.anchor), this.home());
                if (cell >= 0) this.away.add(cell);
            }
        }
    }

    /** A block that is still there, but has been turned, or has lost its connections while another one was missing. */
    private void straighten(ServerLevel level, int cell, BlockPos pos, BlockState there) {
        BlockState right = this.plan.straighten(cell, there);
        if (right == there || this.stubborn.get(cell) == there || this.isFlying(cell) || this.flights.size() >= BEAMS) return;
        for (Direction side : Direction.values()) {
            // As long as something is missing next to it, that is no wonder.
            int next = this.plan.cell(pos.relative(side), this.home());
            if (this.plan.asks(next) && (this.credits.containsKey(next) || this.wrong.containsKey(next))) return;
        }
        this.launch(level, this.home(), cell, Blocks.AIR.defaultBlockState());
    }

    private boolean isFlying(int cell) {
        return this.flights.containsValue(cell);
    }

    private void launch(ServerLevel level, BlockPos from, int cell, BlockState state) {
        BlockPos to = this.plan.place(cell, this.home());
        this.flights.put(this.mason.send(level, from, to, state, ItemStack.EMPTY, Mth.clamp(5 + (int) (Math.sqrt(from.distSqr(to)) * 0.4), 6, 14)), cell);
    }

    // Putting things back

    private void mend(ServerLevel level, Supplies supplies) {
        for (int i = 0; i < Math.min(CHECKS, this.credits.size()) && this.flights.size() < BEAMS; i++) {
            Integer cell = this.credits.higherKey(this.checked);
            this.checked = cell == null ? -1 : cell;
            // Then it begins at the bottom again.
            if (cell == null || this.isFlying(cell) || this.away.contains(cell)) continue;
            BlockPos pos = this.plan.place(cell, this.home());
            if (!level.isLoaded(pos)) continue;
            BlockState there = level.getBlockState(pos);
            if (this.plan.matches(cell, there)) {
                // Somebody else was faster.
                this.refund(level, supplies, cell, this.credits.remove(cell));
                this.mason.changed();
            } else if (this.isReady(level, cell, pos, there)) this.launch(level, this.home(), cell, this.plan.state(cell));
        }
        // Everything else has to come out of the containers. That is a lot to look through, so it only gets to some of it.
        long now = level.getGameTime();
        // What has broken in a way that it did not notice may still lie around here.
        if (!this.wrong.isEmpty()) supplies.gather(level, this.home(), this.bounds(level));
        for (int i = 0; i < Math.min(LOOKS, this.wrong.size()); i++) {
            Integer cell = this.wrong.higherKey(this.looked);
            this.looked = cell == null ? -1 : cell;
            if (cell == null || this.isFlying(cell) || now - this.wrong.get(cell) < SURE) continue;
            BlockPos pos = this.plan.place(cell, this.home());
            BlockState there = level.getBlockState(pos);
            if (this.plan.matches(cell, there)) continue;
            if (!this.isOpen(cell, there)) {
                this.condemn(level, cell, pos, supplies);
                continue;
            }
            if (this.credits.containsKey(cell) || this.flights.size() >= BEAMS) continue;
            Supplies.Order order = supplies.find(this.needs(level, cell));
            if (order == null) {
                this.lacking.add(cell);
                continue;
            }
            this.lacking.remove(cell);
            if (!this.isReady(level, cell, pos, there)) continue;
            this.buy(level, cell, order);
            this.launch(level, order.from(), cell, this.plan.state(cell));
        }
    }

    /** Where all of it really is, and a little more. */
    private AABB bounds(ServerLevel level) {
        BlockPos low = this.plan.place(0, this.home()), high = this.plan.place(this.plan.cells() - 1, this.home());
        AABB box = null;
        for (int corner = 0; corner < 8; corner++) {
            Vec3 at = SubLevels.outside(level, this.home(), new Vec3((corner & 1) == 0 ? low.getX() : high.getX() + 1, (corner & 2) == 0 ? low.getY() : high.getY() + 1, (corner & 4) == 0 ? low.getZ() : high.getZ() + 1));
            box = box == null ? new AABB(at, at) : box.minmax(new AABB(at, at));
        }
        return box.inflate(REACH);
    }

    /** From now on this is for that place, and nothing else. */
    private void buy(ServerLevel level, int cell, Supplies.Order order) {
        order.fetch();
        this.credits.put(cell, new Credit(ItemStack.EMPTY, this.parts(level, cell).stream().map(part -> part.stack.copy()).toList(), true, true));
        this.mason.changed();
    }

    /** Whether nothing is there that somebody might miss. */
    private static boolean isGone(BlockState there) {
        return there.canBeReplaced() || there.getBlock() instanceof Stain || there.getBlock() instanceof InvarRune;
    }

    /** A belt goes over the shaft that is there already. */
    private boolean isOpen(int cell, BlockState there) {
        return isGone(there) || this.plan.belt(cell) != null && AllBlocks.SHAFT.has(there);
    }

    /** Whether it can go there now: nobody stands in the way, and it has something to hold on to. */
    private boolean isReady(ServerLevel level, int cell, BlockPos pos, BlockState there) {
        BlockState asked = this.plan.state(cell);
        if (!this.isOpen(cell, there) || level.getGameTime() < this.failed.getOrDefault(cell, -1L)) return false;
        CasingType[] belt = this.plan.belt(cell);
        if (belt != null) return this.isBeltReady(level, pos, asked, belt.length);
        if (!asked.canSurvive(level, pos)) return false;
        // The next wave would wash it away again.
        if (!there.getFluidState().isEmpty() && !asked.blocksMotion() && !(asked.getBlock() instanceof LiquidBlockContainer)) return false;
        if (asked.getBlock() instanceof FallingBlock && FallingBlock.isFree(level.getBlockState(pos.below()))) return false;
        BlockPos other = other(asked, pos);
        if (other != null && !isGone(level.getBlockState(other)) && !level.getBlockState(other).is(asked.getBlock())) return false;
        return level.isUnobstructed(asked, pos, CollisionContext.empty()) && (other == null || level.isUnobstructed(asked, other, CollisionContext.empty()));
    }

    /** The other half of a door, a bed or a tall plant. */
    @Nullable
    private static BlockPos other(BlockState state, BlockPos pos) {
        if (state.getBlock() instanceof BlazePrism) return state.getValue(BlazePrism.PART) == BlazePrism.Part.CHAMBER ? BlazePrism.other(pos, state) : null;
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? pos.above() : null;
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
        return null;
    }

    /** A belt goes on when all of its shafts are there, and nothing is between them. */
    private boolean isBeltReady(ServerLevel level, BlockPos pos, BlockState end, int length) {
        boolean ahead = end.getValue(BeltBlock.PART) == BeltPart.START;
        BlockPos step = BeltBlock.nextSegmentPosition(end, BlockPos.ZERO, ahead);
        if (step == null) return false;
        for (int i = 1; i < length; i++) {
            BlockPos at = pos.offset(step.multiply(i));
            BlockState there = level.isLoaded(at) ? level.getBlockState(at) : null;
            boolean shaft = i == length - 1 || this.plan.asks(this.plan.cell(at, this.home()));
            if (there == null || (shaft ? !AllBlocks.SHAFT.has(there) : !isGone(there))) return false;
        }
        return true;
    }

    /** Some of these may be its own. */
    void land(ServerLevel level, List<Mason.Flight> landed) {
        for (Mason.Flight flight : landed) {
            Integer cell = this.flights.remove(flight);
            if (cell == null || this.plan == null) continue;
            BlockPos pos = this.plan.place(cell, this.home());
            if (!level.isLoaded(pos)) continue;
            BlockState there = level.getBlockState(pos);
            if (flight.state.isAir()) {
                BlockState right = this.plan.straighten(cell, there);
                if (right == there) continue;
                KineticBlockEntity.switchToBlockState(level, pos, right);
                // Some of them have a mind of their own.
                if (level.getBlockState(pos) == there) this.stubborn.put(cell, there);
                continue;
            }
            Credit credit = this.credits.get(cell);
            // If somebody has got in its way, it stays where it is until there is some room.
            if (credit == null || this.plan.matches(cell, there) || !this.isReady(level, cell, pos, there)) continue;
            this.credits.remove(cell);
            this.wrong.remove(cell);
            this.lacking.remove(cell);
            this.place(level, cell, pos, there, credit);
            this.stubborn.clear();
            this.mason.changed();
        }
    }

    /** As good as a schematicannon would do it, and whatever is next to it notices. */
    private void place(ServerLevel level, int cell, BlockPos pos, BlockState there, Credit credit) {
        BlockState asked = this.plan.state(cell);
        CasingType[] belt = this.plan.belt(cell);
        if (belt != null) {
            LaunchedItem launched = new LaunchedItem.ForBelt(this.home(), pos, ItemStack.EMPTY, asked, belt);
            launched.ticksRemaining = 0;
            launched.update(level);
            return;
        }
        boolean wet = level.getFluidState(pos).isSourceOfType(Fluids.WATER);
        if (!there.isAir() && !there.liquid() && !there.is(Content.STAND_IN)) level.destroyBlock(pos, false);
        List<StackRequirement> needs = this.needs(level, cell);
        ItemStack stack = !credit.kept.isEmpty() ? credit.kept.copy() : needs.isEmpty() ? ItemStack.EMPTY : needs.getFirst().stack.copy();
        BlockHelper.placeSchematicBlock(level, asked, pos, stack, credit.whole ? this.plan.data(cell) : null);
        BlockState now = level.getBlockState(pos);
        if (!credit.kept.isEmpty() && level.getBlockEntity(pos) instanceof BlockEntity entity) {
            entity.applyComponentsFromItemStack(credit.kept);
            entity.setChanged();
            level.sendBlockUpdated(pos, now, now, Block.UPDATE_ALL);
        }
        if (wet && now.hasProperty(BlockStateProperties.WATERLOGGED) && !now.getValue(BlockStateProperties.WATERLOGGED)) level.setBlock(pos, now = now.setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_ALL);
        if (Pylon.at(level, pos) instanceof Pylon other && this.mason.owner() != null) other.setPlacer(this.mason.owner());
        if (!this.plan.matches(cell, now)) {
            // Not even a schematicannon could do it.
            this.credits.put(cell, credit);
            this.failed.put(cell, level.getGameTime() + LATER);
            return;
        }
        now.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        level.updateNeighborsAt(pos, now.getBlock());
        level.playSound(null, pos, now.getSoundType(level, pos, null).getPlaceSound(), SoundSource.BLOCKS, 0.7F, 0.9F + level.random.nextFloat() * 0.2F);
    }

    // What it costs

    /** All that it takes to build this one anew. */
    private List<StackRequirement> needs(ServerLevel level, int cell) {
        BlockPos pos = this.plan.place(cell, this.home());
        if (this.plan.belt(cell) != null) {
            List<StackRequirement> belt = new ArrayList<>(List.of(new StackRequirement(AllItems.BELT_CONNECTOR.asStack(), ItemUseType.CONSUME)));
            if (!AllBlocks.SHAFT.has(level.getBlockState(pos))) belt.add(new StackRequirement(AllBlocks.SHAFT.asStack(), ItemUseType.CONSUME));
            return belt;
        }
        return ItemRequirement.of(this.plan.state(cell), this.plan.sample(cell, level, pos)).getRequiredItems();
    }

    /** What of that is in the block, and not the block itself. */
    private List<StackRequirement> parts(ServerLevel level, int cell) {
        BlockEntity sample = this.plan.belt(cell) != null ? null : this.plan.sample(cell, level, this.plan.place(cell, this.home()));
        if (sample == null) return List.of();
        List<StackRequirement> all = ItemRequirement.of(this.plan.state(cell), sample).getRequiredItems();
        int block = ItemRequirement.of(this.plan.state(cell), null).getRequiredItems().size();
        return block >= all.size() ? List.of() : all.subList(block, all.size());
    }

    /** What has not been put back in the end goes into the containers, or onto the ground. */
    private void refund(ServerLevel level, Supplies supplies, int cell, Credit credit) {
        List<ItemStack> stacks = new ArrayList<>();
        if (!credit.kept.isEmpty()) stacks.add(credit.kept.copy());
        else if (credit.real) {
            List<StackRequirement> needs = this.needs(level, cell);
            for (StackRequirement need : needs.subList(0, needs.size() - this.parts(level, cell).size())) if (need.usage == ItemUseType.CONSUME) stacks.add(need.stack.copy());
        }
        credit.parts.forEach(part -> stacks.add(part.copy()));
        for (ItemStack stack : stacks) this.mason.giveBack(level, supplies, stack);
    }

    /** Whether it has a place to look after. */
    boolean hasPlan() {
        return this.plan != null;
    }

    void refundAll(ServerLevel level, Supplies supplies) {
        this.mason.guard(false);
        this.clearStandIns(level);
        if (this.plan != null) this.credits.forEach((cell, credit) -> this.refund(level, supplies, cell, credit));
        this.forget();
    }

    /** Nobody holds the ship together any more. */
    private void clearStandIns(ServerLevel level) {
        if (this.plan == null) return;
        for (int cell = 0; cell < this.plan.cells(); cell++) {
            BlockPos pos = this.plan.asks(cell) ? this.plan.place(cell, this.home()) : null;
            if (pos != null && level.isLoaded(pos) && level.getBlockState(pos).is(Content.STAND_IN)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Without giving anything back. */
    void forget() {
        this.plan = null;
        this.problem = null;
        this.credits.clear();
        this.wrong.clear();
        this.lacking.clear();
        this.doomed.clear();
        this.stubborn.clear();
        this.failed.clear();
        this.flights.clear();
        this.away.clear();
        this.cursor = 0;
        this.looked = this.checked = -1;
    }

    // What is in the way

    /** It is sorry for this block, but it has to go. It only does that if it has got hold of what belongs there. */
    private void condemn(ServerLevel level, int cell, BlockPos pos, Supplies supplies) {
        if (this.doomed.size() >= DOOMED || this.doomed.containsKey(cell) || !this.isInTheWay(level, cell, supplies)) return;
        if (!this.credits.containsKey(cell)) {
            Supplies.Order order = supplies.find(this.needs(level, cell));
            if (order == null) return;
            this.buy(level, cell, order);
        }
        this.doomed.put(cell, 0);
        this.mason.sound(level, this.mason.middle(level, pos), Content.INVAR_CRY.get(), 1, 0.95F + level.random.nextFloat() * 0.1F);
    }

    private void doom(ServerLevel level, Supplies supplies) {
        for (Iterator<Map.Entry<Integer, Integer>> left = this.doomed.entrySet().iterator(); left.hasNext(); ) {
            Map.Entry<Integer, Integer> entry = left.next();
            int cell = entry.getKey(), ticks = entry.getValue() + 1;
            entry.setValue(ticks);
            if (ticks % 10 != 0) continue;
            if (!this.isInTheWay(level, cell, supplies)) left.remove();
            else if (ticks >= Mason.DOOM) {
                left.remove();
                this.remove(level, this.plan.place(cell, this.home()), supplies);
            }
        }
    }

    private boolean isInTheWay(ServerLevel level, int cell, Supplies supplies) {
        BlockPos pos = this.plan.place(cell, this.home());
        BlockState there = level.getBlockState(pos);
        return !this.isOpen(cell, there) && !there.is(Blocks.MOVING_PISTON) && !this.plan.matches(cell, there) && !this.away.contains(cell) && there.getDestroySpeed(level, pos) >= 0 && !supplies.contains(pos);
    }

    /** Breaks a block, and brings it home if there is a container. */
    private void remove(ServerLevel level, BlockPos pos, Supplies supplies) {
        BlockState state = level.getBlockState(pos);
        BlockPos root = Breakage.root(state, pos);
        BlockState whole = level.getBlockState(root);
        List<ItemStack> drops = Block.getDrops(whole, level, root, level.getBlockEntity(root), null, tool(level));
        level.levelEvent(LevelEvent.PARTICLES_DESTROY_BLOCK, pos, Block.getId(state));
        List<ItemEntity> rest = vanish(level, root);
        if (!root.equals(pos) && level.getBlockState(pos).is(state.getBlock())) rest.addAll(vanish(level, pos));
        for (ItemStack drop : drops) {
            ItemStack left = supplies.put(drop);
            if (!left.isEmpty()) Block.popResource(level, pos, left);
        }
        for (ItemEntity item : rest) {
            item.setItem(supplies.put(item.getItem()));
            if (!item.getItem().isEmpty()) level.addFreshEntity(item);
        }
    }

    /** Takes blocks along as they are. */
    private static ItemStack tool(ServerLevel level) {
        ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
        level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.SILK_TOUCH).ifPresent(silk -> tool.enchant(silk, 1));
        return tool;
    }

    /** Nothing is left of this block. Returns what has dropped out of it, which is not in the world yet. */
    private static List<ItemEntity> vanish(ServerLevel level, BlockPos pos) {
        List<ItemEntity> caught = new ArrayList<>(), outer = net;
        ServerLevel before = under;
        net = caught;
        under = level;
        try {
            level.setBlock(pos, level.getFluidState(pos).createLegacyBlock(), Block.UPDATE_ALL);
        } finally {
            net = outer;
            under = before;
        }
        return caught;
    }

    // What breaks

    boolean absorb(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.plan == null) return false;
        if (AllBlocks.BELT.has(state)) return this.absorbBelt(level, pos);
        BlockPos root = Breakage.root(state, pos);
        int cell = this.plan.cell(root, this.home());
        if (!this.plan.asks(cell)) return false;
        BlockState whole = level.getBlockState(root);
        if (this.plan.belt(cell) != null) {
            // What is left of a belt that it is going to put back as a whole.
            if (!AllBlocks.SHAFT.has(whole) || !this.credits.containsKey(cell)) return false;
            vanish(level, root).forEach(level::addFreshEntity);
            this.mourn(root);
            return true;
        }
        if (whole.getBlock() != state.getBlock() || !this.plan.matches(cell, whole)) return false;
        BlockEntity entity = level.getBlockEntity(root);
        ItemStack kept = ItemStack.EMPTY;
        List<StackRequirement> parts = this.parts(level, cell), needs = this.needs(level, cell);
        List<ItemStack> drops = new ArrayList<>(Block.getDrops(whole, level, root, entity, null, tool(level)));
        // Of a bed, the other half drops it.
        BlockPos other = other(whole, root);
        if (other != null) drops.addAll(Block.getDrops(level.getBlockState(other), level, other, level.getBlockEntity(other), null, tool(level)));
        if (entity != null) for (ItemStack drop : drops) if (drop.is(whole.getBlock().asItem()) && !drop.getComponentsPatch().equals(DataComponentPatch.EMPTY)) kept = drop.copyWithCount(1);
        // Nobody gets a spawner out of this.
        boolean real = needs.subList(0, needs.size() - parts.size()).stream().allMatch(need -> need.usage != ItemUseType.CONSUME || drops.stream().anyMatch(drop -> need.matches(drop) && drop.getCount() >= need.stack.getCount()));
        // Whoever harvests something still gets it. It only takes the seeds.
        List<ItemStack> harvest = new ArrayList<>();
        if (isGrown(whole)) {
            harvest.addAll(Block.getDrops(whole, level, root, entity, null, ItemStack.EMPTY));
            for (StackRequirement need : needs) take(harvest, need);
        }
        // There may already be something for this place, that came out of a container and is on its way.
        Credit old = this.credits.get(cell);
        List<ItemEntity> dropped = vanish(level, root);
        if (other != null) for (StackRequirement need : needs) take(dropped.stream().map(ItemEntity::getItem).toList(), need);
        List<ItemStack> had = new ArrayList<>();
        for (StackRequirement part : parts) for (ItemEntity item : dropped) {
            if (item.getItem().getCount() < part.stack.getCount() || !part.matches(item.getItem())) continue;
            had.add(item.getItem().split(part.stack.getCount()));
            break;
        }
        for (ItemEntity item : dropped) if (!item.getItem().isEmpty()) level.addFreshEntity(item);
        for (ItemStack stack : harvest) if (!stack.isEmpty()) Block.popResource(level, root, stack);
        this.credits.put(cell, new Credit(kept, had, had.size() == parts.size(), real));
        if (old != null) {
            this.mason.supplies().look(level, this.home());
            this.refund(level, this.mason.supplies(), cell, old);
        }
        this.mourn(root);
        return true;
    }

    private static boolean isGrown(BlockState state) {
        for (Property<?> property : state.getProperties()) if (property.getName().equals("age")) return BlockHelper.setZeroAge(state) != state;
        return false;
    }

    private static void take(List<ItemStack> stacks, StackRequirement need) {
        for (ItemStack stack : stacks) {
            if (!need.matches(stack)) continue;
            stack.shrink(need.stack.getCount());
            return;
        }
    }

    /** If one piece of it breaks, all of it is gone, and only the shafts stay. */
    private boolean absorbBelt(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof BeltBlockEntity belt) || belt.getController() == null) return false;
        int end = -1;
        for (BlockPos at : BeltBlock.getBeltChain(level, belt.getController())) {
            int cell = this.plan.cell(at, this.home());
            if (cell >= 0 && this.plan.belt(cell) != null) end = cell;
        }
        if (end < 0) return false;
        // A pulley takes its shaft with it.
        int cell = this.plan.cell(pos, this.home());
        if (belt.hasPulley() && cell != end) {
            if (!this.plan.asks(cell)) return false;
            this.credits.put(cell, Credit.PLAIN);
        }
        this.credits.put(end, Credit.PLAIN);
        vanish(level, pos).forEach(level::addFreshEntity);
        this.mourn(pos);
        return true;
    }

    /** It has begun to fall, so it is gone from its place already. */
    boolean recover(ServerLevel level, BlockPos pos, BlockState state) {
        if (this.plan == null) return false;
        int cell = this.plan.cell(pos, this.home());
        if (!this.plan.asks(cell) || this.credits.containsKey(cell) || !this.plan.matches(cell, state) || this.plan.matches(cell, level.getBlockState(pos))) return false;
        // It has not dropped yet, so nobody knows. Sand and gravel can be taken along in any case.
        this.credits.put(cell, Credit.PLAIN);
        this.mourn(pos);
        return true;
    }

    boolean claims(ServerLevel level, BlockPos pos) {
        if (this.plan == null) return false;
        int cell = this.plan.cell(pos, this.home());
        return this.plan.asks(cell) && !this.away.contains(cell) && !this.plan.matches(cell, level.getBlockState(pos));
    }

    private void mourn(BlockPos pos) {
        this.stubborn.clear();
        this.mason.lose(pos);
        this.mason.changed();
    }

    // What others see

    private void show(ServerLevel level) {
        List<Mason.Rune> runes = new ArrayList<>();
        this.doomed.forEach((cell, ticks) -> runes.add(new Mason.Rune(this.plan.place(cell, this.home()), true, ticks)));
        this.lacking.removeIf(cell -> !this.wrong.containsKey(cell) || this.credits.containsKey(cell));
        for (int cell : this.lacking) {
            if (runes.size() >= RED) break;
            BlockPos pos = this.plan.place(cell, this.home());
            runes.add(new Mason.Rune(pos, false, 0));
            // Something that one can point at, and put the right block into.
            if (level.isLoaded(pos) && level.getBlockState(pos).isAir()) level.setBlock(pos, Content.STAND_IN.get().defaultBlockState(), Block.UPDATE_ALL);
        }
        this.mason.showRunes(runes);
        if (!this.lacking.isEmpty()) {
            List<StackRequirement> needs = this.needs(level, this.lacking.first());
            this.mason.tell(Mason.Status.LACKING, needs.isEmpty() ? ItemStack.EMPTY : needs.getFirst().stack, this.lacking.size());
        } else if (!this.credits.isEmpty() || !this.doomed.isEmpty()) this.mason.tell(Mason.Status.REPAIRING, ItemStack.EMPTY, Math.max(this.credits.size(), this.doomed.size()));
        else this.mason.tell(Mason.Status.WATCHING);
    }

    /** Somebody has turned the pylon, with everything around it. */
    void transform(StructureTransform transform) {
        if (this.plan == null || this.mason.level() == null) return;
        Map<BlockPos, Credit> credits = new HashMap<>();
        this.credits.forEach((cell, credit) -> credits.put(transform.applyWithoutOffset(this.plan.place(cell, BlockPos.ZERO)), credit));
        this.plan.transform(transform, this.mason.level());
        this.credits.clear();
        credits.forEach((place, credit) -> this.credits.put(this.plan.cell(place, BlockPos.ZERO), credit));
        this.wrong.clear();
        this.lacking.clear();
        this.doomed.clear();
        this.stubborn.clear();
        this.failed.clear();
        this.away.clear();
        this.flights.clear();
        this.cursor = 0;
        this.looked = this.checked = -1;
    }

    // Saving

    void save(CompoundTag tag, HolderLookup.Provider registries) {
        if (this.plan == null) return;
        tag.put(PLAN, this.plan.save());
        ListTag credits = new ListTag();
        this.credits.forEach((cell, credit) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt(CELL, cell);
            entry.put(KEPT, credit.kept.saveOptional(registries));
            ListTag parts = new ListTag();
            for (ItemStack part : credit.parts) parts.add(part.saveOptional(registries));
            entry.put(PARTS, parts);
            entry.putBoolean(WHOLE, credit.whole);
            entry.putBoolean(REAL, credit.real);
            credits.add(entry);
        });
        tag.put(CREDITS, credits);
    }

    void load(CompoundTag tag, HolderLookup.Provider registries) {
        this.forget();
        this.plan = tag.contains(PLAN) ? Plan.load(tag.getCompound(PLAN), registries) : null;
        if (this.plan == null) return;
        for (Tag one : tag.getList(CREDITS, Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag) one;
            List<ItemStack> parts = new ArrayList<>();
            for (Tag part : entry.getList(PARTS, Tag.TAG_COMPOUND)) parts.add(ItemStack.parseOptional(registries, (CompoundTag) part));
            int cell = entry.getInt(CELL);
            if (cell >= 0 && cell < this.plan.cells() && this.plan.asks(cell)) this.credits.put(cell, new Credit(ItemStack.parseOptional(registries, entry.getCompound(KEPT)), parts, entry.getBoolean(WHOLE), entry.getBoolean(REAL)));
        }
    }
}
