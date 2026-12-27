package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.data.Game;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The walls of force that belong together: up to one for each side of a room. */
final class Cage {
    /** How large a wall is, and how close to somebody it gets. */
    static final double SIZE = 3, MARGIN = 0.1;
    /** Someone with more air than this under their feet needs a floor as well. */
    private static final double DEEP = 1.3;
    private final Mob master;
    private final Set<Direction> sides;
    private final Map<Direction, ForceField> walls = new EnumMap<>(Direction.class);
    private AABB room;

    private Cage(Mob master, AABB room, Set<Direction> sides) {
        this.master = master;
        this.room = room;
        this.sides = sides;
    }

    /** All around somebody. In a narrow place the room makes way for what is there already. */
    static Cage around(Mob master, Entity whom) {
        double width = Math.max(SIZE, whom.getBbWidth() + 0.6), height = Math.max(SIZE, whom.getBbHeight() + 0.2);
        Vec3 feet = whom.position();
        BlockHitResult ground = clip(whom, feet.add(0, 0.1, 0), new Vec3(0, -1, 0), DEEP);
        boolean floats = ground.getType() == HitResult.Type.MISS;
        double y = floats ? feet.y - (height - whom.getBbHeight()) / 2 : ground.getLocation().y;
        Vec3 from = new Vec3(feet.x, y + 1.2, feet.z);
        double x = feet.x + shift(whom, from, Direction.EAST, width), z = feet.z + shift(whom, from, Direction.SOUTH, width);
        Set<Direction> sides = EnumSet.allOf(Direction.class);
        if (!floats) sides.remove(Direction.DOWN);
        return new Cage(master, new AABB(x - width / 2, y, z - width / 2, x + width / 2, y + height, z + width / 2), sides);
    }

    /** Only one wall, on this side of the room. */
    static Cage barrier(Mob master, AABB room, Direction side) {
        return new Cage(master, room, EnumSet.of(side));
    }

    static BlockHitResult clip(Entity viewer, Vec3 from, Vec3 way, double far) {
        return viewer.level().clip(new ClipContext(from, from.add(way.scale(far)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
    }

    /** How far one can go from here before there is a block in the way. */
    static double free(Entity viewer, Vec3 from, Direction way, double far) {
        return Math.sqrt(clip(viewer, from, Vec3.atLowerCornerOf(way.getNormal()), far).getLocation().distanceToSqr(from));
    }

    private static double shift(Entity whom, Vec3 from, Direction way, double width) {
        double half = width / 2, ahead = free(whom, from, way, half), behind = free(whom, from, way.getOpposite(), half), limit = half - whom.getBbWidth() / 2 - MARGIN;
        if (ahead >= half - 0.01 && behind >= half - 0.01) return 0;
        double shift = ahead < half - 0.01 && behind < half - 0.01 ? (ahead - behind) / 2 : ahead - behind;
        return Mth.clamp(shift, -limit, limit);
    }

    AABB room() {
        return this.room;
    }

    private AABB sheet(Direction side) {
        double thick = ForceField.SHEET;
        AABB room = this.room;
        return switch (side) {
            case EAST -> new AABB(room.maxX, room.minY, room.minZ, room.maxX + thick, room.maxY, room.maxZ);
            case WEST -> new AABB(room.minX - thick, room.minY, room.minZ, room.minX, room.maxY, room.maxZ);
            case SOUTH -> new AABB(room.minX, room.minY, room.maxZ, room.maxX, room.maxY, room.maxZ + thick);
            case NORTH -> new AABB(room.minX, room.minY, room.minZ - thick, room.maxX, room.maxY, room.minZ);
            case UP -> new AABB(room.minX, room.maxY, room.minZ, room.maxX, room.maxY + thick, room.maxZ);
            case DOWN -> new AABB(room.minX, room.minY - thick, room.minZ, room.maxX, room.minY, room.maxZ);
        };
    }

    private boolean stands(Direction side) {
        ForceField wall = this.walls.get(side);
        return wall != null && wall.stands();
    }

    boolean isClosed() {
        return this.sides.stream().allMatch(this::stands);
    }

    /** The smallest room for somebody of this size. */
    AABB tight(AABB box) {
        AABB room = box.inflate(MARGIN);
        return this.sides.contains(Direction.DOWN) ? room : room.setMinY(box.minY);
    }

    /** How many walls it has when it is done. */
    int sides() {
        return this.sides.size();
    }

    private int standing() {
        return (int) this.sides.stream().filter(this::stands).count();
    }

    boolean has(ForceField wall) {
        return this.walls.containsValue(wall);
    }

    /** Whether somebody is still in there, or would be if there were walls on all sides. */
    boolean holds(Entity whom) {
        return this.room.inflate(0.3).contains(Combat.center(whom));
    }

    /** Whether one of the walls is in between. */
    boolean separates(Vec3 one, Vec3 other) {
        return this.walls.values().stream().anyMatch(wall -> wall.stands() && wall.getBoundingBox().clip(one, other).isPresent());
    }

    /** The side that needs a wall most: first the one towards somebody, then the one that whoever is in there runs to. The lid comes last. */
    Direction next(Entity whom, Vec3 towards) {
        Vec3 way = towards.subtract(this.room.getCenter()), run = Game.movement(whom).scale(20);
        boolean first = this.standing() == 0;
        Direction best = null;
        double most = Double.NEGATIVE_INFINITY;
        for (Direction side : this.sides) {
            if (this.stands(side)) continue;
            Vec3 out = Vec3.atLowerCornerOf(side.getNormal());
            double need = side.getAxis().isVertical() ? side == Direction.UP ? -100 : -90 : first ? out.dot(way) : out.dot(run) + this.master.getRandom().nextDouble() * 0.5;
            if (need <= most) continue;
            most = need;
            best = side;
        }
        return best;
    }

    /** Lets a wall spring up. */
    ForceField raise(ServerLevel level, Direction side) {
        ForceField wall = ForceField.wall(level, this.master, this.sheet(side), side, ConstantanBlaze.WALL);
        this.walls.put(side, wall);
        return wall;
    }

    /** Makes the room larger or smaller, or moves it, with all its walls. */
    void fit(AABB room) {
        this.room = room;
        this.walls.forEach((side, wall) -> {
            if (wall.stands()) wall.place(this.sheet(side));
        });
    }

    /** The one that somebody hangs from who is squeezed in between them. */
    ForceField lid() {
        return this.walls.get(Direction.UP);
    }

    /** It will not change its size any more. */
    void lock() {
        this.walls.values().forEach(wall -> wall.hangFrom(this.lid()));
    }

    void last(int ticks) {
        this.walls.values().forEach(wall -> wall.last(ticks));
    }

    void fade() {
        List.copyOf(this.walls.values()).forEach(ForceField::fade);
    }
}
