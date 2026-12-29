package io.github.ashrielv.thebrine.mixin.compat;

import com.simibubi.create.api.contraption.transformable.TransformableBlock;
import com.simibubi.create.content.contraptions.StructureTransform;
import io.github.ashrielv.thebrine.pet.BlazePylon;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Contraptions of Create can also be turned onto their side. Without this a pylon on them would point up again as soon as they are blocks. */
@Mixin(BlazePylon.class)
abstract class BlazePylonMixin implements TransformableBlock {
    @Override
    public BlockState transform(BlockState state, StructureTransform transform) {
        return BlazePylon.turn(state, side -> transform.rotateFacing(transform.mirrorFacing(side)));
    }
}
