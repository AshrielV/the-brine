package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import io.github.ashrielv.thebrine.pet.Mount;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** The two frames next to each other on the plaques at the base of a tether, which are on two of its sides, or the only one of a seeker. */
final class TetherSlot extends CenteredSideValueBoxTransform {
    private final double along;

    /** For somebody in front of it. */
    static final double LEFT = 4, MIDDLE = 8, RIGHT = 12;

    TetherSlot(double along) {
        super((state, side) -> BlazeTether.mount(state).wayBack(side).getAxis() == state.getValue(BlazeTether.PANELS));
        this.along = along;
    }

    @Override
    protected Vec3 getSouthLocation() {
        return VecHelper.voxelSpace(this.along, 3, 16.5);
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Mount mount = BlazeTether.mount(state);
        Direction side = mount.wayBack(this.getSide());
        // There are none at the top and at the bottom.
        return side.getAxis().isVertical() ? null : mount.place(VecHelper.rotateCentered(this.getSouthLocation(), AngleHelper.horizontalAngle(side), Direction.Axis.Y));
    }

    /** What is on it is upright, or if it lies flat, for somebody who looks at the wall. */
    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack poseStack) {
        Mount mount = BlazeTether.mount(state);
        Direction side = this.getSide(), up = side == Direction.UP ? mount.base() : side == Direction.DOWN ? mount.top() : Direction.UP;
        Vec3 above = Vec3.atLowerCornerOf(up.getNormal()), behind = Vec3.atLowerCornerOf(side.getOpposite().getNormal());
        poseStack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(above.cross(behind).toVector3f(), above.toVector3f(), behind.toVector3f())));
    }

    /** Both of them are close to each other. */
    @Override
    public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 hit) {
        Vec3 offset = this.getLocalOffset(level, pos, state);
        return offset != null && this.isSideActive(state, this.getSide()) && hit.distanceTo(offset) < this.getScale() / 2;
    }
}
