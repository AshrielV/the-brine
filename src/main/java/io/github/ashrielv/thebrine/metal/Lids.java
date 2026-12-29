package io.github.ashrielv.thebrine.metal;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Chests and barrels that somebody holds open without being a player. The game asks for them in ContainerOpenersCounterMixin. They fall shut as soon as nobody holds them any more. */
public final class Lids {
    /** For how long it stays open after the last time that somebody has held it. The game looks every five ticks. */
    private static final int LONG = 7;
    private static final Map<Level, Map<BlockPos, Long>> HELD = new WeakHashMap<>();

    private Lids() {
    }

    /** Call this every tick for as long as it should be open. Does nothing to blocks without a lid. */
    public static void hold(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChestBlock) {
            if (ChestBlock.isChestBlockedAt(level, pos)) return;
            // Both halves, like for a player.
            if (state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) holdOne(level, pos.relative(ChestBlock.getConnectedDirection(state)));
        }
        holdOne(level, pos);
    }

    private static void holdOne(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof ChestBlockEntity || level.getBlockEntity(pos) instanceof BarrelBlockEntity)) return;
        long now = level.getGameTime();
        Map<BlockPos, Long> held = HELD.computeIfAbsent(level, one -> new HashMap<>());
        Long before = held.put(pos.immutable(), now + LONG);
        if (before != null && before > now) return;
        held.values().removeIf(until -> until <= now);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) chest.recheckOpen();
        else if (level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel) barrel.recheckOpen();
    }

    /** How many there are who hold this one open, apart from players. */
    public static int holders(Level level, BlockPos pos) {
        if (level.isClientSide) return 0;
        Map<BlockPos, Long> held = HELD.get(level);
        Long until = held == null ? null : held.get(pos);
        return until != null && until > level.getGameTime() ? 1 : 0;
    }
}
