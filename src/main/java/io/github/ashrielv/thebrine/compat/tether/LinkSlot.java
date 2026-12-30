package io.github.ashrielv.thebrine.compat.tether;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.ValueBoxTransform;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;

/** The two frames on a link, one above the other as on the redstone link of Create: what it is told to do, and what for. */
final class LinkSlot extends ValueBoxTransform {
    /** How far the frames are from the wall, in pixels, and where they are along it. */
    private static final double HIGH = 3.01, UPPER = 10, LOWER = 5;

    private final boolean upper;

    LinkSlot(boolean upper) {
        this.upper = upper;
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(TetherLink.FACING);
        double along = this.upper ? UPPER : LOWER;
        boolean turned = state.getValue(TetherLink.TURNED);
        if (facing.getAxis().isHorizontal()) return VecHelper.rotateCentered(turned ? VecHelper.voxelSpace(16 - along, 8, HIGH) : VecHelper.voxelSpace(8, along, HIGH), AngleHelper.horizontalAngle(facing), Direction.Axis.Y);
        return VecHelper.rotateCentered(VecHelper.rotateCentered(VecHelper.voxelSpace(8, HIGH, along), facing == Direction.DOWN ? 180 : 0, Direction.Axis.X), turned ? -90 : 0, Direction.Axis.Y);
    }

    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack poseStack) {
        Direction facing = state.getValue(TetherLink.FACING);
        float yaw = facing.getAxis().isVertical() ? state.getValue(TetherLink.TURNED) ? -90 : 0 : AngleHelper.horizontalAngle(facing) + 180, pitch = facing == Direction.UP ? 90 : facing == Direction.DOWN ? 270 : 0;
        poseStack.mulPose(new Quaternionf().rotateY((float) Math.toRadians(yaw)).rotateX((float) Math.toRadians(pitch)));
    }

    /** Both of them are close to each other. */
    @Override
    public boolean testHit(LevelAccessor level, BlockPos pos, BlockState state, Vec3 hit) {
        return hit.distanceTo(this.getLocalOffset(level, pos, state)) < this.getScale() / 3.2;
    }

    @Override
    public float getScale() {
        return 0.4975F;
    }
}
