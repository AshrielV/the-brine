package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.prism.BlazePrism;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Blocks that are about to break, no matter what does that to them: tools, explosions, fire, machines, shells or somebody large. Those who look after them have a say
 * in it. The game has no single place for this, so everything that breaks blocks has to ask here, before it drops anything: whoever has handed out the drops already
 * must not be stopped any more, or there would be two of them.
 */
public final class Breakage {
    /**
     * For how many ticks something goes on that breaks blocks. All of that is one blow: a shell hits a block before it explodes, bombs often are several explosions, and water comes from many sides.
     * Only players break blocks one by one.
     */
    static final int ONCE = 0, BLAST = 10, FLOOD = Integer.MAX_VALUE;

    /** Blocks whose drops somebody has asked for in this tick, before they break. Some tools put these right into an inventory. */
    private static final Map<ServerLevel, Handed> HANDED = new WeakHashMap<>();

    private record Handed(long time, Set<BlockPos> blocks) {
    }

    private Breakage() {
    }

    public static void listen(IEventBus bus) {
        // Whoever protects land comes first, and what they do not allow is no reason to wear anything down.
        bus.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (prevent(event.getLevel(), event.getPos(), ONCE)) event.setCanceled(true);
        });
        // After the walls of force, which keep some of them safe already.
        bus.addListener(EventPriority.LOW, (ExplosionEvent.Detonate event) -> {
            Explosion.BlockInteraction interaction = event.getExplosion().getBlockInteraction();
            if (interaction == Explosion.BlockInteraction.DESTROY || interaction == Explosion.BlockInteraction.DESTROY_WITH_DECAY) event.getAffectedBlocks().removeIf(pos -> prevent(event.getLevel(), pos));
        });
        // All others that ask this either do not mean it yet, or break the block in a way that comes through here anyway.
        bus.addListener(EventPriority.LOWEST, (LivingDestroyBlockEvent event) -> {
            if (event.getEntity() instanceof EnderDragon && prevent(event.getEntity().level(), event.getPos())) event.setCanceled(true);
        });
        Plating.listen(bus);
        Mason.listen(bus);
    }

    /** Somebody has got what drops out of this block, so it would be there twice if it stayed. */
    public static void noteDrops(LootParams.Builder params) {
        ServerLevel level = params.getLevel();
        Vec3 at = params.getOptionalParameter(LootContextParams.ORIGIN);
        if (at == null || !level.getServer().isSameThread() || isUnattended(level)) return;
        Handed handed = HANDED.get(level);
        if (handed == null || handed.time != level.getGameTime()) HANDED.put(level, handed = new Handed(level.getGameTime(), new HashSet<>()));
        handed.blocks.add(BlockPos.containing(at));
    }

    private static boolean isHandedOut(ServerLevel level, BlockPos pos, BlockState state) {
        Handed handed = HANDED.get(level);
        return handed != null && handed.time == level.getGameTime() && (handed.blocks.contains(pos) || handed.blocks.contains(root(state, pos)));
    }

    private static boolean isUnattended(ServerLevel level) {
        return Plating.all(level).isEmpty() && Mason.all(level).isEmpty();
    }

    /** Whether this is something that can break at all. */
    public static boolean isBreakable(BlockState state) {
        return !state.isAir() && !(state.getBlock() instanceof LiquidBlock) && !(state.getBlock() instanceof BaseFireBlock) && !(state.getBlock() instanceof Stain) && !(state.getBlock() instanceof InvarRune) && !(state.getBlock() instanceof StandIn)
                && !state.is(Blocks.BUBBLE_COLUMN) && !state.is(Blocks.MOVING_PISTON);
    }

    /** Doors, beds, tall plants and pistons are in two places, but they are one block. This is where that is. */
    public static BlockPos root(BlockState state, BlockPos pos) {
        if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.UPPER) return pos.below();
        if (state.hasProperty(BlockStateProperties.BED_PART) && state.getValue(BlockStateProperties.BED_PART) == BedPart.HEAD && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING))
            return pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING), -1);
        if (state.getBlock() instanceof BlazePrism && state.getValue(BlazePrism.PART) == BlazePrism.Part.BURNER) return BlazePrism.other(pos, state);
        if (state.getBlock() instanceof PistonHeadBlock) return pos.relative(state.getValue(PistonHeadBlock.FACING), -1);
        return pos.immutable();
    }

    /**
     * Somebody is just about to break this block, and nothing has dropped yet. This counts, so nobody may ask who does not mean it.
     *
     * @return whether they must leave it alone. It may also be gone already, if somebody has taken it to put it back later.
     */
    public static boolean prevent(LevelAccessor world, BlockPos pos) {
        return prevent(world, pos, BLAST);
    }

    /** The same for a fluid that would wash it away. */
    public static boolean holdsBack(LevelAccessor world, BlockPos pos) {
        return prevent(world, pos, FLOOD);
    }

    private static boolean prevent(LevelAccessor world, BlockPos pos, int ticks) {
        if (!(world instanceof ServerLevel level) || isUnattended(level)) return false;
        BlockState state = level.getBlockState(pos);
        if (!isBreakable(state) || isHandedOut(level, pos, state)) return false;
        // What has nothing left to hold on to falls off.
        return state.canSurvive(level, pos) && Plating.save(level, pos.immutable(), state, ticks) || Mason.save(level, pos.immutable(), state);
    }

    /** This falls off because something else has changed, and drops as soon as nobody wants it. Returns whether somebody does. */
    public static boolean collect(LevelAccessor world, BlockPos pos) {
        if (!(world instanceof ServerLevel level) || Mason.all(level).isEmpty()) return false;
        BlockState state = level.getBlockState(pos);
        return isBreakable(state) && !isHandedOut(level, pos, state) && Mason.save(level, pos.immutable(), state);
    }

    /**
     * This is about to drop because it has lost its hold, and vanishes right after that, or has done so already.
     *
     * @return whether somebody has taken it to put it back later, so that nothing must drop any more
     */
    public static boolean keepDrops(LevelAccessor world, BlockPos pos, BlockState state, @Nullable BlockEntity entity) {
        if (!(world instanceof ServerLevel level) || Mason.all(level).isEmpty() || !isBreakable(state) || isHandedOut(level, pos, state)) return false;
        if (level.getBlockState(pos) == state) return Mason.save(level, pos.immutable(), state);
        // Only if it would drop itself, and nothing else.
        List<ItemStack> drops = Block.getDrops(state, level, pos, entity);
        return drops.size() == 1 && drops.getFirst().is(state.getBlock().asItem()) && drops.getFirst().getCount() == 1 && drops.getFirst().getComponentsPatch().isEmpty() && Mason.regain(level, pos.immutable(), state);
    }

    /** Whether something that would get out of the way of a piston, and break from that, has to stay. */
    public static boolean blocksPiston(LevelAccessor level, Iterable<BlockPos> crushed) {
        boolean blocks = false;
        for (BlockPos pos : crushed) blocks |= prevent(level, pos) && isBreakable(level.getBlockState(pos));
        return blocks;
    }

    /** The sides of a block that somebody could see. */
    public static boolean isExposed(BlockGetter level, BlockPos pos, Direction side) {
        BlockPos next = pos.relative(side);
        return !level.getBlockState(next).isSolidRender(level, next);
    }
}
