package io.github.ashrielv.thebrine.pet;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

import java.util.EnumMap;
import java.util.Map;

/**
 * Which way a pylon points. Its base is on the ground, on a wall or on the ceiling, and the top of its cage is on the other side.
 * All places that belong to the pylon itself are written down as if it stood on the ground with its front in the north, seen from the lower corner of the block. This takes them to where they are.
 */
public final class Mount {
    private static final Map<AttachFace, Map<Direction, Mount>> ALL = new EnumMap<>(AttachFace.class);

    static {
        for (AttachFace face : AttachFace.values()) {
            Map<Direction, Mount> some = new EnumMap<>(Direction.class);
            for (Direction facing : Direction.Plane.HORIZONTAL) some.put(facing, new Mount(face, facing));
            ALL.put(face, some);
        }
    }

    /** In somebody's hand, for example. */
    public static final Mount USUAL = of(AttachFace.FLOOR, Direction.NORTH);
    private static final Vec3 MIDDLE = new Vec3(0.5, 0.5, 0.5);

    private final Direction top, front;
    /** What was east, up and south. */
    private final Vec3 right, up, back;
    private final Quaternionf turn, level, upright;

    private Mount(AttachFace face, Direction facing) {
        this.top = face == AttachFace.FLOOR ? Direction.UP : face == AttachFace.CEILING ? Direction.DOWN : facing;
        // On a wall the plaques are on the upper and on the lower side.
        this.front = face == AttachFace.WALL ? Direction.DOWN : facing;
        this.up = Vec3.atLowerCornerOf(this.top.getNormal());
        this.back = Vec3.atLowerCornerOf(this.front.getOpposite().getNormal());
        this.right = this.up.cross(this.back);
        this.turn = new Quaternionf().setFromNormalized(new Matrix3f(this.right.toVector3f(), this.up.toVector3f(), this.back.toVector3f()));
        this.level = this.turn().conjugate().rotateY((180 - facing.toYRot()) * Mth.DEG_TO_RAD);
        this.upright = new Quaternionf().rotationZ(-Mth.PI).mul(this.level).rotateZ(Mth.PI);
    }

    public static Mount of(AttachFace face, Direction facing) {
        return ALL.get(face).get(facing);
    }

    /** For everything that is the same from all sides, so that only its top matters. */
    public static Mount of(Direction top) {
        return top.getAxis().isVertical() ? of(top == Direction.UP ? AttachFace.FLOOR : AttachFace.CEILING, Direction.NORTH) : of(AttachFace.WALL, top);
    }

    public static Mount of(BlockState state) {
        return of(state.getOptionalValue(BlazePylon.FACE).orElse(AttachFace.FLOOR), state.getOptionalValue(BlazePylon.FACING).orElse(Direction.NORTH));
    }

    /** Where the cage opens. */
    public Direction top() {
        return this.top;
    }

    public boolean isOnWall() {
        return this.top.getAxis().isHorizontal();
    }

    /** Where the fuel comes in. */
    public Direction base() {
        return this.top.getOpposite();
    }

    /** Where one of the plaques is. The other one is on the opposite side. */
    public Direction front() {
        return this.front;
    }

    /** The side that counts as its face when it turns around its axis: where the blaze looks, or on a wall, where it looks along the axis, the upper one. */
    public Direction face() {
        return this.isOnWall() ? this.front.getOpposite() : this.front;
    }

    // From how it is written down to how it is in the world, and back

    public Vec3 way(Vec3 way) {
        return this.right.scale(way.x).add(this.up.scale(way.y)).add(this.back.scale(way.z));
    }

    public Direction way(Direction side) {
        Vec3 way = this.way(Vec3.atLowerCornerOf(side.getNormal()));
        return Direction.getNearest(way.x, way.y, way.z);
    }

    public Vec3 place(Vec3 at) {
        return this.way(at.subtract(MIDDLE)).add(MIDDLE);
    }

    public AABB box(AABB box) {
        return new AABB(this.place(box.getMinPosition()), this.place(box.getMaxPosition()));
    }

    public Vec3 wayBack(Vec3 way) {
        return new Vec3(way.dot(this.right), way.dot(this.up), way.dot(this.back));
    }

    public Direction wayBack(Direction side) {
        Vec3 way = this.wayBack(Vec3.atLowerCornerOf(side.getNormal()));
        return Direction.getNearest(way.x, way.y, way.z);
    }

    public AABB boxBack(AABB box) {
        return new AABB(this.placeBack(box.getMinPosition()), this.placeBack(box.getMaxPosition()));
    }

    public Vec3 placeBack(Vec3 at) {
        return this.wayBack(at.subtract(MIDDLE)).add(MIDDLE);
    }

    public Quaternionf turn() {
        return new Quaternionf(this.turn);
    }

    /** Turns something in the pylon so that it is upright in the world, and has its front where the blaze looks. */
    public Quaternionf level() {
        return new Quaternionf(this.level);
    }

    /** The same for something in the model of the blaze, where x and y are the other way round. */
    public Quaternionf upright() {
        return new Quaternionf(this.upright);
    }
}
