package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.AllDataComponents;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.metal.Mason;
import net.createmod.catnip.levelWrappers.SchematicLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.CauldronFluidContent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The fluids of a schematic, which no schematicannon cares about. The blaze clangs its rods together, and the same rune appears at the tank and wherever the fluid belongs.
 * When they flare up, it is there. If there is not enough of it, it begins at the bottom.
 */
final class Pools {
    /** How many places it fills at once, and how long it waits if there is nothing to fill them with. */
    private static final int WAVE = 128, AGAIN = 20;
    /** How far up it looks for the top of a tank. */
    private static final int TOP = 32;

    /** So much of a fluid that belongs there, and what the place looks like with it. */
    private record Pool(BlockPos pos, FluidStack fluid, BlockState state) {
    }

    private final InvarMason mason;
    /** All that is on the schematic, from the bottom to the top, or null if nobody has looked yet. */
    @Nullable
    private List<Pool> pools;
    private List<Pool> wave = List.of();
    private int pause;

    Pools(InvarMason mason) {
        this.mason = mason;
    }

    void forget() {
        this.pools = null;
        this.wave = List.of();
        this.pause = 0;
        this.mason.endPouring();
    }

    /** It lets go of all that it has not poured yet. */
    void rest() {
        this.wave = List.of();
        this.mason.endPouring();
    }

    void work(ServerLevel level, Supplies supplies) {
        if (this.pools == null) this.pools = read(level, this.mason.schematic());
        if (this.mason.poured() >= 0) {
            this.pour(level, supplies);
            return;
        }
        if (this.pause > 0 && --this.pause > 0) return;
        List<Pool> open = this.pools.stream().filter(pool -> this.isOpen(level, pool)).toList();
        if (open.isEmpty()) {
            this.mason.tell(Mason.Status.DONE);
            this.pause = AGAIN * 5;
            return;
        }
        Set<Fluid> fluids = new LinkedHashSet<>();
        for (Pool pool : open) fluids.add(pool.fluid.getFluid());
        for (Fluid fluid : fluids) if (this.begin(level, supplies, open.stream().filter(pool -> pool.fluid.is(fluid)).toList())) return;
        this.mason.tell(Mason.Status.NO_FLUID, open.getFirst().fluid);
        this.pause = AGAIN;
    }

    /** Only as many of them as there is fluid for. */
    private boolean begin(ServerLevel level, Supplies supplies, List<Pool> pools) {
        FluidStack fluid = pools.getFirst().fluid;
        BlockPos well = supplies.well(fluid);
        if (well == null) return false;
        List<Pool> wave = new ArrayList<>();
        int needed = 0;
        for (Pool pool : pools) {
            if (wave.size() >= WAVE) break;
            needed += pool.fluid.getAmount();
            if (supplies.amount(fluid, needed) < needed) break;
            wave.add(pool);
        }
        if (wave.isEmpty()) return false;
        this.wave = wave;
        this.mason.tell(Mason.Status.POURING, fluid);
        this.mason.pour(above(level, well), wave.stream().map(Pool::pos).toList(), BuiltInRegistries.FLUID.getKey(fluid.getFluid()).toString().hashCode());
        return true;
    }

    /** Over the tank, or if there is something else, next to it. */
    private static BlockPos above(ServerLevel level, BlockPos well) {
        BlockState tank = level.getBlockState(well);
        BlockPos top = well.above();
        for (int i = 0; i < TOP && level.getBlockState(top).is(tank.getBlock()); i++) top = top.above();
        if (level.getBlockState(top).isAir()) return top;
        for (Direction side : Direction.Plane.HORIZONTAL) if (level.getBlockState(well.relative(side)).isAir()) return well.relative(side);
        return top;
    }

    private void pour(ServerLevel level, Supplies supplies) {
        this.mason.countPouring();
        int t = this.mason.poured();
        if (this.wave.isEmpty() || t >= Mason.POURED) {
            this.rest();
            return;
        }
        FluidStack fluid = this.wave.getFirst().fluid;
        if (t == Mason.CLANG) {
            this.mason.sound(level, this.mason.heart(level), Content.ZINC_BAT.get(), 1.6F, 0.6F);
            this.mason.sound(level, this.mason.heart(level), Content.INVAR_GLOW.get(), 1, 0.8F);
        }
        if (t != Mason.FLARE) return;
        this.mason.sound(level, this.mason.middle(level, this.wave.getFirst().pos), Content.INVAR_GLOW.get(), 1.4F, 1.3F);
        SoundEvent splash = fluid.getFluidType().getSound(fluid, SoundActions.BUCKET_EMPTY);
        this.mason.sound(level, this.mason.middle(level, this.wave.get(this.wave.size() / 2).pos), splash == null ? SoundEvents.BUCKET_EMPTY : splash, 1.2F, 0.8F);
        for (Pool pool : this.wave) {
            // Somebody may have filled it already, or emptied the tank.
            if (!this.isOpen(level, pool)) continue;
            if (!supplies.drain(pool.fluid)) break;
            BlockState there = level.getBlockState(pool.pos);
            if (!there.isAir() && pool.state.getBlock() instanceof LiquidBlock && there.getFluidState().isEmpty()) level.destroyBlock(pool.pos, there.canBeReplaced());
            level.setBlock(pool.pos, pool.state.getBlock() instanceof LiquidBlock || !there.is(pool.state.getBlock()) ? pool.state : there.setValue(BlockStateProperties.WATERLOGGED, true), Block.UPDATE_ALL);
        }
    }

    /** Whether there is room for it. */
    private boolean isOpen(ServerLevel level, Pool pool) {
        if (!level.isLoaded(pool.pos)) return false;
        BlockState there = level.getBlockState(pool.pos);
        if (pool.state.getBlock() instanceof LiquidBlock) {
            if (there.getFluidState().isSource() && there.getFluidState().is(pool.fluid.getFluid())) return false;
            // Where even air makes room for itself, a fluid does as well.
            return there.canBeReplaced() || this.mason.mode() == ReplaceMode.EMPTY && !this.mason.isOwnPlace(pool.pos) && !there.hasBlockEntity() && there.getDestroySpeed(level, pool.pos) >= 0;
        }
        if (CauldronFluidContent.getForBlock(pool.state.getBlock()) != null) return there.is(Blocks.CAULDRON);
        return there.is(pool.state.getBlock()) && there.hasProperty(BlockStateProperties.WATERLOGGED) && !there.getValue(BlockStateProperties.WATERLOGGED);
    }

    private static List<Pool> read(ServerLevel level, ItemStack schematic) {
        BlockPos anchor = schematic.get(AllDataComponents.SCHEMATIC_ANCHOR);
        SchematicLevel paper = anchor == null ? null : Plan.unfold(level, SchematicItem.loadSchematic(level, schematic), anchor, SchematicItem.getSettings(schematic));
        if (paper == null) return List.of();
        List<Pool> pools = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> entry : paper.getBlockMap().entrySet()) {
            Pool pool = read(entry.getKey().offset(anchor), entry.getValue());
            // Water does not stay in the Nether.
            if (pool != null && !(level.dimensionType().ultraWarm() && pool.fluid.is(FluidTags.WATER) && !pool.state.is(Blocks.WATER_CAULDRON))) pools.add(pool);
        }
        pools.sort(Comparator.<Pool>comparingInt(pool -> pool.pos.getY()).thenComparingInt(pool -> pool.pos.getX()).thenComparingInt(pool -> pool.pos.getZ()));
        return pools;
    }

    @Nullable
    private static Pool read(BlockPos pos, BlockState state) {
        if (state.is(Blocks.BUBBLE_COLUMN)) return new Pool(pos, new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME), Blocks.WATER.defaultBlockState());
        FluidState fluid = state.getFluidState();
        if (state.getBlock() instanceof LiquidBlock) return fluid.isSource() ? new Pool(pos, new FluidStack(fluid.getType(), FluidType.BUCKET_VOLUME), state) : null;
        if (state.hasProperty(BlockStateProperties.WATERLOGGED)) return state.getValue(BlockStateProperties.WATERLOGGED) ? new Pool(pos, new FluidStack(Fluids.WATER, FluidType.BUCKET_VOLUME), state) : null;
        CauldronFluidContent content = CauldronFluidContent.getForBlock(state.getBlock());
        if (content == null || content.fluid == Fluids.EMPTY || content.currentLevel(state) <= 0) return null;
        return new Pool(pos, new FluidStack(content.fluid, Math.max(content.totalAmount * content.currentLevel(state) / content.maxLevel, 1)), state);
    }
}
