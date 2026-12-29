package io.github.ashrielv.thebrine.compat.create;

import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import io.github.ashrielv.thebrine.pet.Mount;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3f;
import org.joml.Quaternionf;

/** The brass plates in the front and in the back of a pylon, which show how it is set. If that is on a wall, they are on its upper and on its lower side, so there is always one of them that somebody in front of it can see. */
final class Plaque extends CenteredSideValueBoxTransform {
    Plaque() {
        super((state, side) -> side.getAxis() == Mount.of(state).front().getAxis());
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        Mount mount = Mount.of(state);
        return mount.place(new Vec3(0.5, 3 / 16.0, this.getSide() == mount.front() ? -0.5 / 16 : 16.5 / 16));
    }

    /** What is on it is upright, or if it lies flat, for somebody who looks at the wall. */
    @Override
    public void rotate(LevelAccessor level, BlockPos pos, BlockState state, PoseStack poseStack) {
        Mount mount = Mount.of(state);
        Direction side = this.getSide(), up = side == Direction.UP ? mount.base() : side == Direction.DOWN ? mount.top() : Direction.UP;
        Vec3 above = Vec3.atLowerCornerOf(up.getNormal()), behind = Vec3.atLowerCornerOf(side.getOpposite().getNormal());
        poseStack.mulPose(new Quaternionf().setFromNormalized(new Matrix3f(above.cross(behind).toVector3f(), above.toVector3f(), behind.toVector3f())));
    }
}
