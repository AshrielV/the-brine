package io.github.ashrielv.thebrine.compat.create;

import com.simibubi.create.foundation.blockEntity.behaviour.CenteredSideValueBoxTransform;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.createmod.catnip.math.AngleHelper;
import net.createmod.catnip.math.VecHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** The brass plates in the front and in the back of a pylon, which show how it is set. */
final class Plaque extends CenteredSideValueBoxTransform {
    Plaque() {
        super((state, side) -> side.getAxis() == state.getValue(BlazePylon.FACING).getAxis());
    }

    @Override
    public Vec3 getLocalOffset(LevelAccessor level, BlockPos pos, BlockState state) {
        return VecHelper.rotateCentered(VecHelper.voxelSpace(8, 3, 16.5), AngleHelper.horizontalAngle(this.getSide()), Direction.Axis.Y);
    }
}
