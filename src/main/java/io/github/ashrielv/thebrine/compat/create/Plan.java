package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.fluids.pipes.FluidPipeBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity.CasingType;
import com.simibubi.create.content.kinetics.belt.BeltPart;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.SchematicProcessor;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import com.simibubi.create.content.schematics.requirement.ItemRequirement;
import com.simibubi.create.foundation.utility.BlockHelper;
import io.github.ashrielv.thebrine.metal.Breakage;
import io.github.ashrielv.thebrine.metal.Mason;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.item.HoneycombItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DirtPathBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.WeatheringCopper;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a place looked like when somebody took a schematic of it, seen from the pylon in there. It does not need the schematic any more after that, and goes wherever the
 * pylon goes, also when that is turned. The places in it are numbered from the bottom to the top.
 */
final class Plan {
    /** How large it can be in any direction. */
    static final int MOST = 24;
    private static final String SIZE = "Size", SELF = "Self", PALETTE = "Palette", CELLS = "Cells", DATA = "Data", CELL = "Cell", BLOCK = "Block", CASINGS = "Casings";
    /** Those that turn into each other on their own, and what they are all the same as. */
    private static final Map<Block, Block> KIN = Map.ofEntries(Map.entry(Blocks.ATTACHED_MELON_STEM, Blocks.MELON_STEM), Map.entry(Blocks.ATTACHED_PUMPKIN_STEM, Blocks.PUMPKIN_STEM), Map.entry(Blocks.KELP_PLANT, Blocks.KELP),
            Map.entry(Blocks.WEEPING_VINES_PLANT, Blocks.WEEPING_VINES), Map.entry(Blocks.TWISTING_VINES_PLANT, Blocks.TWISTING_VINES), Map.entry(Blocks.CAVE_VINES_PLANT, Blocks.CAVE_VINES), Map.entry(Blocks.BAMBOO_SAPLING, Blocks.BAMBOO),
            Map.entry(Blocks.BIG_DRIPLEAF_STEM, Blocks.BIG_DRIPLEAF), Map.entry(Blocks.WET_SPONGE, Blocks.SPONGE));
    /** Which way a block is turned. Nothing of that ever changes unless somebody does it. */
    private static final List<Property<?>> TURNS = List.of(BlockStateProperties.AXIS, BlockStateProperties.HORIZONTAL_AXIS, BlockStateProperties.FACING, BlockStateProperties.HORIZONTAL_FACING);

    private Vec3i size;
    /** Where the pylon is in it. */
    private BlockPos self;
    /** The first one stands for everything that does not matter. */
    private final List<BlockState> palette = new ArrayList<>(List.of(Blocks.AIR.defaultBlockState()));
    private int[] cells;
    /** What is in the blocks, as far as a schematicannon would know about it. */
    private final Map<Integer, CompoundTag> data = new HashMap<>();
    /** The end of each belt, where it is put on, and the casings along it. Its other pulleys are only shafts in here. */
    private final Map<Integer, int[]> belts = new HashMap<>();

    private Plan(Vec3i size, BlockPos self) {
        this.size = size;
        this.self = self;
        this.cells = new int[size.getX() * size.getY() * size.getZ()];
    }

    /** What has come of a schematic: a plan, or a reason why there is none. */
    record Reading(@Nullable Plan plan, Mason.Status problem) {
    }

    // Reading a schematic

    /** @param home where the pylon is that has to be in there. If there are several, it is the one around which the most looks like it does here. */
    static Reading read(ServerLevel level, ItemStack schematic, BlockPos home) {
        StructureTemplate template = SchematicItem.loadSchematic(level, schematic);
        Vec3i size = template.getSize();
        if (size.getX() <= 0 || size.getY() <= 0 || size.getZ() <= 0) return new Reading(null, Mason.Status.UNREADABLE);
        if (size.getX() > MOST || size.getY() > MOST || size.getZ() > MOST) return new Reading(null, Mason.Status.TOO_LARGE);
        // Anywhere in the world, as long as all of it is between its top and its bottom.
        BlockPos anchor = home.atY(Mth.clamp(home.getY(), level.getMinBuildHeight() + 1, level.getMaxBuildHeight() - MOST - 1));
        SchematicLevel paper = unfold(level, template, anchor, new StructurePlaceSettings());
        if (paper == null) return new Reading(null, Mason.Status.UNREADABLE);
        BlockState here = level.getBlockState(home);
        BlockPos self = null;
        int best = -1;
        for (Map.Entry<BlockPos, BlockState> entry : paper.getBlockMap().entrySet()) {
            BlockState state = entry.getValue();
            if (!(state.getBlock() instanceof BlazePylon) || state.getValue(BlazePylon.FACE) != here.getValue(BlazePylon.FACE) || state.getValue(BlazePylon.FACING) != here.getValue(BlazePylon.FACING)) continue;
            BlockPos shift = home.subtract(entry.getKey());
            int same = (int) paper.getBlockMap().entrySet().stream().filter(one -> !one.getValue().isAir() && isAlike(one.getValue().getBlock(), level.getBlockState(one.getKey().offset(shift)).getBlock())).count();
            if (same <= best) continue;
            best = same;
            self = entry.getKey();
        }
        return self == null ? new Reading(null, Mason.Status.NOT_INSIDE) : new Reading(new Plan(size, self).fill(level, paper, anchor), Mason.Status.WATCHING);
    }

    /** All of its blocks as a world of their own, or null if there are none. */
    @Nullable
    static SchematicLevel unfold(ServerLevel level, StructureTemplate template, BlockPos anchor, StructurePlaceSettings settings) {
        if (settings.getProcessors().isEmpty()) settings.addProcessor(SchematicProcessor.INSTANCE);
        SchematicLevel paper = new SchematicLevel(anchor, level);
        try {
            template.placeInWorld(paper, anchor, anchor, settings, paper.getRandom(), Block.UPDATE_CLIENTS);
        } catch (RuntimeException e) {
            // Nobody knows what other mods do with their blocks in there.
            return null;
        }
        return paper.getBlockMap().isEmpty() ? null : paper;
    }

    private Plan fill(ServerLevel level, SchematicLevel paper, BlockPos anchor) {
        Map<BlockState, Integer> known = new HashMap<>();
        paper.getBlockMap().keySet().forEach(at -> {
            int cell = this.cell(at);
            BlockPos pos = at.offset(anchor);
            BlockState state = BlockHelper.setZeroAge(paper.getBlockState(pos));
            if (cell < 0 || at.equals(this.self) || !Breakage.isBreakable(state) || state.is(Blocks.STRUCTURE_VOID) || !Breakage.root(state, pos).equals(pos)) return;
            BlockEntity entity = paper.getBlockEntity(pos);
            if (AllBlocks.BELT.has(state)) {
                BlockState stripped = SchematicannonBlockEntity.stripBeltIfNotLast(state);
                if (stripped.isAir()) return;
                if (AllBlocks.BELT.has(stripped)) {
                    if (!(entity instanceof BeltBlockEntity belt)) return;
                    this.belts.put(cell, casings(paper, pos, stripped, belt.beltLength));
                }
                state = stripped;
                entity = null;
            }
            if (ItemRequirement.of(state, entity).isInvalid()) return;
            BlockState asked = state;
            this.cells[cell] = known.computeIfAbsent(asked, one -> {
                this.palette.add(one);
                return this.palette.size() - 1;
            });
            CompoundTag data = BlockHelper.prepareBlockEntityData(level, asked, entity);
            if (data != null) this.data.put(cell, data.copy());
        });
        return this;
    }

    private static int[] casings(SchematicLevel paper, BlockPos pos, BlockState last, int length) {
        int[] casings = new int[length];
        BlockPos at = pos;
        for (int i = 0; i < length && at != null; i++) {
            BlockState state = paper.getBlockState(at);
            if (!(state.getBlock() instanceof BeltBlock) || !(paper.getBlockEntity(at) instanceof BeltBlockEntity belt)) break;
            casings[i] = belt.casing.ordinal();
            at = BeltBlock.nextSegmentPosition(state, at, last.getValue(BeltBlock.PART) != BeltPart.END);
        }
        return casings;
    }

    // Places

    int cells() {
        return this.cells.length;
    }

    /** The number of this place, or -1 if it is outside. */
    private int cell(BlockPos at) {
        int x = at.getX(), y = at.getY(), z = at.getZ();
        return x < 0 || y < 0 || z < 0 || x >= this.size.getX() || y >= this.size.getY() || z >= this.size.getZ() ? -1 : (y * this.size.getZ() + z) * this.size.getX() + x;
    }

    /** The number of a real place. */
    int cell(BlockPos pos, BlockPos home) {
        return this.cell(pos.subtract(home).offset(this.self));
    }

    private BlockPos at(int cell) {
        int x = this.size.getX(), z = this.size.getZ();
        return new BlockPos(cell % x, cell / x / z, cell / x % z);
    }

    /** Where this one really is. */
    BlockPos place(int cell, BlockPos home) {
        return this.at(cell).subtract(this.self).offset(home);
    }

    /** Whether anything belongs there. */
    boolean asks(int cell) {
        return cell >= 0 && this.cells[cell] != 0;
    }

    BlockState state(int cell) {
        return this.palette.get(this.cells[cell]);
    }

    @Nullable
    CompoundTag data(int cell) {
        CompoundTag data = this.data.get(cell);
        return data == null ? null : data.copy();
    }

    /** If a belt ends here, what it is cased with, from there on. */
    @Nullable
    CasingType[] belt(int cell) {
        int[] casings = this.belts.get(cell);
        return casings == null ? null : Arrays.stream(casings).mapToObj(casing -> CasingType.values()[Mth.clamp(casing, 0, CasingType.values().length - 1)]).toArray(CasingType[]::new);
    }

    /** Whether something here is what it should be. A block may be in another state, or rusty by now. */
    boolean matches(int cell, BlockState there) {
        BlockState asked = this.state(cell);
        if (this.belts.containsKey(cell)) return AllBlocks.BELT.has(there);
        return isAlike(asked.getBlock(), there.getBlock()) || AllBlocks.SHAFT.has(asked) && AllBlocks.BELT.has(there);
    }

    private static boolean isAlike(Block one, Block other) {
        return one == other || kind(one) == kind(other);
    }

    private static Block kind(Block block) {
        Block bare = HoneycombItem.WAX_OFF_BY_BLOCK.get().getOrDefault(block, block);
        if (WeatheringCopper.getPrevious(bare).isPresent()) return WeatheringCopper.getFirst(bare);
        if (bare.builtInRegistryHolder().is(BlockTags.DIRT) || bare instanceof FarmBlock || bare instanceof DirtPathBlock) return Blocks.DIRT;
        if (bare.builtInRegistryHolder().is(BlockTags.CAULDRONS)) return Blocks.CAULDRON;
        if (bare == AllBlocks.POWERED_SHAFT.get()) return AllBlocks.SHAFT.get();
        if (bare == AllBlocks.GLASS_FLUID_PIPE.get()) return AllBlocks.FLUID_PIPE.get();
        return KIN.getOrDefault(bare, bare);
    }

    /** The same block as there, but turned like it was, and with all the connections of a pipe. If nothing has changed it is still the one from there. */
    BlockState straighten(int cell, BlockState there) {
        BlockState asked = this.state(cell), right = there;
        if (asked == there || this.belts.containsKey(cell) || AllBlocks.BELT.has(there)) return there;
        if (asked.getBlock() != there.getBlock()) return asked.getBlock() instanceof FluidPipeBlock || AllBlocks.GLASS_FLUID_PIPE.has(asked) ? keepWet(asked, there) : there;
        for (Property<?> turn : TURNS) if (there.hasProperty(turn)) right = copy(turn, asked, right);
        if (there.getBlock() instanceof FluidPipeBlock) for (Direction side : Direction.values()) right = copy(PipeBlock.PROPERTY_BY_DIRECTION.get(side), asked, right);
        return right;
    }

    private static BlockState keepWet(BlockState state, BlockState there) {
        return there.hasProperty(BlockStateProperties.WATERLOGGED) ? copy(BlockStateProperties.WATERLOGGED, there, state) : state;
    }

    private static <T extends Comparable<T>> BlockState copy(Property<T> property, BlockState from, BlockState to) {
        return from.hasProperty(property) && to.hasProperty(property) ? to.setValue(property, from.getValue(property)) : to;
    }

    /** One of the blocks with all that is in it, only to look at. */
    @Nullable
    BlockEntity sample(int cell, Level level, BlockPos pos) {
        BlockState state = this.state(cell);
        CompoundTag data = this.data.get(cell);
        if (data == null || !(state.getBlock() instanceof EntityBlock block)) return null;
        BlockEntity entity = block.newBlockEntity(pos, state);
        if (entity == null) return null;
        entity.setLevel(level);
        entity.loadWithComponents(data.copy(), level.registryAccess());
        return entity;
    }

    // Turning

    /** Somebody has turned the pylon, with everything around it. */
    void transform(StructureTransform transform, Level level) {
        Vec3i before = this.size;
        int[] cells = this.cells;
        Map<Integer, CompoundTag> data = new HashMap<>(this.data);
        Map<Integer, int[]> belts = new HashMap<>(this.belts);
        BlockPos low = transform.applyWithoutOffset(BlockPos.ZERO.subtract(this.self)), high = transform.applyWithoutOffset(new BlockPos(before).offset(-1, -1, -1).subtract(this.self));
        BlockPos from = BlockPos.min(low, high), to = BlockPos.max(low, high);
        int[] places = new int[cells.length];
        Plan next = new Plan(to.subtract(from).offset(1, 1, 1), BlockPos.ZERO.subtract(from));
        for (int cell = 0; cell < cells.length; cell++) places[cell] = next.cell(transform.applyWithoutOffset(this.at(cell).subtract(this.self)), BlockPos.ZERO);
        // What is in the blocks may depend on that as well.
        for (Map.Entry<Integer, CompoundTag> entry : data.entrySet()) {
            BlockEntity sample = this.sample(entry.getKey(), level, BlockPos.ZERO);
            if (sample == null) continue;
            transform.apply(sample);
            CompoundTag turned = BlockHelper.prepareBlockEntityData(level, this.state(entry.getKey()), sample);
            if (turned != null) entry.setValue(turned);
        }
        this.size = next.size;
        this.self = next.self;
        this.cells = next.cells;
        this.data.clear();
        this.belts.clear();
        for (int cell = 0; cell < cells.length; cell++) this.cells[places[cell]] = cells[cell];
        data.forEach((cell, one) -> this.data.put(places[cell], one));
        belts.forEach((cell, one) -> this.belts.put(places[cell], one));
        this.palette.replaceAll(transform::apply);
    }

    // Saving

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.put(SIZE, new IntArrayTag(new int[]{this.size.getX(), this.size.getY(), this.size.getZ()}));
        tag.put(SELF, new IntArrayTag(new int[]{this.self.getX(), this.self.getY(), this.self.getZ()}));
        ListTag palette = new ListTag(), data = new ListTag(), belts = new ListTag();
        for (BlockState state : this.palette) palette.add(NbtUtils.writeBlockState(state));
        this.data.forEach((cell, one) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt(CELL, cell);
            entry.put(BLOCK, one.copy());
            data.add(entry);
        });
        this.belts.forEach((cell, casings) -> {
            CompoundTag entry = new CompoundTag();
            entry.putInt(CELL, cell);
            entry.putIntArray(CASINGS, casings);
            belts.add(entry);
        });
        tag.put(PALETTE, palette);
        tag.putIntArray(CELLS, this.cells);
        tag.put(DATA, data);
        tag.put(CASINGS, belts);
        return tag;
    }

    /** Returns null if there is something wrong with it. */
    @Nullable
    static Plan load(CompoundTag tag, HolderLookup.Provider registries) {
        int[] size = tag.getIntArray(SIZE), self = tag.getIntArray(SELF), cells = tag.getIntArray(CELLS);
        if (size.length != 3 || self.length != 3 || Arrays.stream(size).anyMatch(one -> one <= 0 || one > MOST) || cells.length != size[0] * size[1] * size[2]) return null;
        Plan plan = new Plan(new Vec3i(size[0], size[1], size[2]), new BlockPos(self[0], self[1], self[2]));
        plan.palette.clear();
        for (Tag state : tag.getList(PALETTE, Tag.TAG_COMPOUND)) plan.palette.add(NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), (CompoundTag) state));
        // A mod may be gone by now, and its blocks with it.
        for (int cell = 0; cell < cells.length; cell++) plan.cells[cell] = cells[cell] < 0 || cells[cell] >= plan.palette.size() || plan.palette.get(cells[cell]).isAir() ? 0 : cells[cell];
        for (Tag entry : tag.getList(DATA, Tag.TAG_COMPOUND)) plan.data.put(((CompoundTag) entry).getInt(CELL), ((CompoundTag) entry).getCompound(BLOCK));
        for (Tag entry : tag.getList(CASINGS, Tag.TAG_COMPOUND)) plan.belts.put(((CompoundTag) entry).getInt(CELL), ((CompoundTag) entry).getIntArray(CASINGS));
        return plan.palette.isEmpty() ? null : plan;
    }
}
