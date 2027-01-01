package io.github.ashrielv.thebrine.compat;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.Level;
import net.minecraft.Util;

/** The way of something that is about to be far away at once. The world ends after a few chunks, so that has to be loaded first, a piece at a time, and only until there is something in the way. */
public final class Road {
    private static final TicketType<ChunkPos> TICKET = TicketType.create("the_brine_road", Comparator.comparingLong(ChunkPos::toLong), 600);
    /** How many blocks it asks for at a time, how many milliseconds it waits for the next ones, and for all of them. The world takes the same time to load no matter how fast the ticks are. */
    private static final int PIECE = 128, PATIENCE = 6000, LONGEST = 25000;
    private static final int STEP = 8;

    /** How far it is there, how far it has asked for, and how far it has looked for something in the way. */
    private double known, asked, seen;
    /** When it has begun, and when it has got any further for the last time. */
    private long start = -1, last;

    /**
     * Every tick.
     *
     * @param boxes what goes there, as it is in the world now
     * @return whether it may go: all of it is there, or something is in the way, or it takes too long
     */
    public boolean isOpen(ServerLevel level, List<AABB> boxes, Vec3 aim, double range) {
        if (boxes.isEmpty()) return true;
        double before = this.known;
        while (this.known < range && isThere(level, boxes, aim.scale(Math.min(this.known + STEP, range)))) this.known = Math.min(this.known + STEP, range);
        if (this.known >= range) return true;
        long now = Util.getMillis();
        if (this.known > before || this.start < 0) {
            if (this.start < 0) this.start = now;
            this.last = now;
            if (this.isBlocked(level, boxes, aim)) return true;
        }
        if (now - this.start > LONGEST || now - this.last > PATIENCE) return true;
        if (this.known + STEP < this.asked) return false;
        double from = this.known;
        this.asked = Math.min(from + PIECE, range);
        for (double far = from; ; far = Math.min(far + STEP, this.asked)) {
            for (AABB box : boxes) chunks(box.move(aim.scale(far)), (x, z) -> {
                ChunkPos chunk = new ChunkPos(x, z);
                if (level.getWorldBorder().isWithinBounds(chunk)) level.getChunkSource().addRegionTicket(TICKET, chunk, 1, chunk);
                return true;
            });
            if (far >= this.asked) return false;
        }
    }

    /** It is only about whether there is any use in more of the world. Whoever goes there has to look for themselves. */
    private boolean isBlocked(ServerLevel level, List<AABB> boxes, Vec3 aim) {
        for (AABB box : boxes) {
            Vec3 from = box.getCenter().add(aim.scale(Math.max(this.seen - STEP, 0))), to = box.getCenter().add(aim.scale(this.known));
            BlockHitResult hit = SubLevels.clip(level, new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            if (hit.getType() != HitResult.Type.MISS && !SubLevels.isOn(level, hit.getBlockPos())) return true;
        }
        this.seen = this.known;
        return false;
    }

    private interface Each {
        boolean test(int x, int z);
    }

    private static boolean chunks(AABB box, Each each) {
        for (int x = Mth.floor(box.minX - 2) >> 4; x <= Mth.floor(box.maxX + 2) >> 4; x++) for (int z = Mth.floor(box.minZ - 2) >> 4; z <= Mth.floor(box.maxZ + 2) >> 4; z++) if (!each.test(x, z)) return false;
        return true;
    }

    /** Whether all of the world is there that these boxes would be in, with a little room around them. Blocks have to tick there, as Sable puts ships away everywhere else. Nobody has to wait for an answer. */
    static boolean isThere(ServerLevel level, List<AABB> boxes, Vec3 shift) {
        for (AABB box : boxes) if (!chunks(box.move(shift), (x, z) -> level.getChunkSource().getChunkNow(x, z) != null && level.shouldTickBlocksAt(ChunkPos.asLong(x, z)) && level.getWorldBorder().isWithinBounds(new ChunkPos(x, z)))) return false;
        return true;
    }

    /** How far these can go before that is not so any more. */
    static double loaded(ServerLevel level, List<AABB> boxes, Vec3 aim, double most) {
        double far = 0;
        while (far < most && isThere(level, boxes, aim.scale(Math.min(far + STEP, most)))) far = Math.min(far + STEP, most);
        return far;
    }

    /** The same for a single place, on both sides. */
    public static boolean isThere(Level level, Vec3 at) {
        return level instanceof ServerLevel server ? server.getChunkSource().getChunkNow(Mth.floor(at.x) >> 4, Mth.floor(at.z) >> 4) != null : level.hasChunkAt(BlockPos.containing(at));
    }
}
