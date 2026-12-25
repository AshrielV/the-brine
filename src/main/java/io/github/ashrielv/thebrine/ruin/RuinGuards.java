package io.github.ashrielv.thebrine.ruin;

import io.github.ashrielv.thebrine.Config;
import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.entity.Brine;
import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Posts a Brine at some ocean ruins as they generate, remembers which blocks belong to those ruins, and tells the Brine
 * when a player breaks one of them or opens a container among them.
 */
public final class RuinGuards {
    /** How far below and above the sea floor ruins can reach. */
    private static final int DEPTH = 16, HEIGHT = 32;
    /** With more than this to look through, the sea floor in this chunk is not the one of the ruins. Only in worlds taller than the game's own. */
    private static final int MAX_ROWS = 512;
    private static final double ALARM_RANGE = 64;

    private record Click(BlockPos pos, long time) {
    }

    /** The last block every player used. A container that opens in the same tick is that block's. */
    private static final Map<Player, Click> CLICKS = new WeakHashMap<>();

    private RuinGuards() {
    }

    public static void listen(IEventBus bus) {
        bus.addListener(EventPriority.LOWEST, RuinGuards::onBreak);
        bus.addListener(EventPriority.LOWEST, RuinGuards::onUse);
        bus.addListener(RuinGuards::onOpen);
    }

    /**
     * Runs on world generation threads, once for every chunk a structure reaches into. Mods with very tall worlds place a chunk
     * in slices and call this once for each: only the slice is looked at then, and the one with the sea floor posts the guard.
     */
    public static void whilePlacing(StructureStart start, WorldGenLevel level, BoundingBox area, ChunkPos chunk, Runnable place) {
        if (!isGuarded(start, level)) {
            place.run();
            return;
        }
        BoundingBox ruins = start.getBoundingBox();
        int minX = Math.max(ruins.minX(), area.minX()), maxX = Math.min(ruins.maxX(), area.maxX());
        int minZ = Math.max(ruins.minZ(), area.minZ()), maxZ = Math.min(ruins.maxZ(), area.maxZ());
        if (minX > maxX || minZ > maxZ) {
            place.run();
            return;
        }
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                int floor = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z);
                lowest = Math.min(lowest, floor);
                highest = Math.max(highest, floor);
            }
        }
        int minY = Math.max(lowest - DEPTH, Math.max(area.minY(), level.getMinBuildHeight()));
        int maxY = Math.min(highest + HEIGHT, Math.min(area.maxY(), level.getMaxBuildHeight() - 1));
        if (minY > maxY || maxY - minY >= MAX_ROWS) place.run();
        else placeAndRemember(level, chunk, new BlockPos(minX, minY, minZ), new BlockPos(maxX, maxY, maxZ), place);

        if (new ChunkPos(ruins.getCenter()).equals(chunk)) post(level, ruins, area, chunk, random(start, level));
    }

    private static void placeAndRemember(WorldGenLevel level, ChunkPos chunk, BlockPos from, BlockPos to, Runnable place) {
        BlockState[] before = new BlockState[(to.getX() - from.getX() + 1) * (to.getY() - from.getY() + 1) * (to.getZ() - from.getZ() + 1)];
        int i = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) before[i++] = level.getBlockState(pos);
        place.run();

        ChunkAccess owner = level.getChunk(chunk.x, chunk.z);
        LongOpenHashSet blocks = new LongOpenHashSet(owner.getExistingData(Content.RUIN_BLOCKS).orElseGet(LongOpenHashSet::new));
        i = 0;
        for (BlockPos pos : BlockPos.betweenClosed(from, to)) {
            BlockState now = level.getBlockState(pos);
            if (now != before[i++] && !now.isAir() && !(now.getBlock() instanceof LiquidBlock)) blocks.add(pos.asLong());
        }
        if (!blocks.isEmpty()) owner.setData(Content.RUIN_BLOCKS, blocks);
    }

    private static boolean isGuarded(StructureStart start, WorldGenLevel level) {
        return level.registryAccess().registryOrThrow(Registries.STRUCTURE).wrapAsHolder(start.getStructure()).is(Content.GUARDED_RUINS)
                && random(start, level).nextDouble() < Config.GUARDING_CHANCE.get();
    }

    /** The same for every chunk of the same ruins, so all of them agree on whether there is a guard. */
    private static RandomSource random(StructureStart start, WorldGenLevel level) {
        return RandomSource.create(HashCommon.mix(level.getSeed() ^ HashCommon.mix(start.getChunkPos().toLong())));
    }

    private static void post(WorldGenLevel level, BoundingBox ruins, BoundingBox area, ChunkPos chunk, RandomSource random) {
        GuardPost post = GuardPost.around(ruins, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, ruins.getCenter().getX(), ruins.getCenter().getZ()));
        if (post.center().getY() < area.minY() || post.center().getY() > area.maxY()) return;
        for (int tries = 0; tries < 12; tries++) {
            double angle = random.nextDouble() * Mth.TWO_PI;
            // World generation only lets a chunk touch its direct neighbors.
            int x = Mth.clamp(Mth.floor(post.center().getX() + Math.cos(angle) * post.radius()), chunk.getMinBlockX() - 15, chunk.getMaxBlockX() + 15);
            int z = Mth.clamp(Mth.floor(post.center().getZ() + Math.sin(angle) * post.radius()), chunk.getMinBlockZ() - 15, chunk.getMaxBlockZ() + 15);
            BlockPos pos = new BlockPos(x, level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) + 1, z);
            if (!level.getFluidState(pos).is(FluidTags.WATER) || !level.getFluidState(pos.above()).is(FluidTags.WATER)) continue;
            Brine brine = Content.BRINE.get().create(level.getLevel());
            if (brine == null) return;
            brine.moveTo(pos, random.nextFloat() * 360, 0);
            brine.guard(post);
            brine.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.STRUCTURE, null);
            level.addFreshEntityWithPassengers(brine);
            return;
        }
    }

    public static boolean isRuinBlock(ServerLevel level, BlockPos pos) {
        return level.getChunk(pos).getExistingData(Content.RUIN_BLOCKS).filter(blocks -> blocks.contains(pos.asLong())).isPresent();
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getPlayer() instanceof ServerPlayer player)) return;
        if (!isRuinBlock(level, event.getPos())) return;
        ChunkAccess chunk = level.getChunk(event.getPos());
        LongOpenHashSet left = new LongOpenHashSet(chunk.getData(Content.RUIN_BLOCKS));
        left.remove(event.getPos().asLong());
        chunk.setData(Content.RUIN_BLOCKS, left);
        alarm(level, event.getPos(), player);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getEntity() instanceof ServerPlayer player) CLICKS.put(player, new Click(event.getPos(), player.level().getGameTime()));
    }

    // Going by the clicked block instead of by the menu also covers mods that swap in their own loot chests.
    private static void onOpen(PlayerContainerEvent.Open event) {
        Click click = CLICKS.get(event.getEntity());
        if (!(event.getEntity() instanceof ServerPlayer player) || click == null || click.time != player.level().getGameTime()) return;
        ServerLevel level = player.serverLevel();
        if (level.getBlockEntity(click.pos) != null && isRuinBlock(level, click.pos)) alarm(level, click.pos, player);
    }

    private static void alarm(ServerLevel level, BlockPos pos, ServerPlayer intruder) {
        for (Brine brine : level.getEntitiesOfClass(Brine.class, new AABB(pos).inflate(ALARM_RANGE))) {
            GuardPost post = brine.guardPost();
            if (post != null && post.covers(pos)) brine.provoke(intruder);
        }
    }
}
