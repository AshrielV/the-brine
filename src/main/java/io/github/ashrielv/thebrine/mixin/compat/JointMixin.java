package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.api.physics.PhysicsPipelineBody;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintConfiguration;
import dev.ryanhcode.sable.api.physics.constraint.PhysicsConstraintHandle;
import io.github.ashrielv.thebrine.compat.Joints;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Whatever is fixed to a ship goes wherever that goes. */
@Mixin(targets = "dev.ryanhcode.sable.physics.impl.rapier.RapierPhysicsPipeline", remap = false)
abstract class JointMixin {
    @Inject(method = "addConstraint", at = @At("RETURN"), require = 0)
    private void theBrine$remember(PhysicsPipelineBody one, PhysicsPipelineBody other, PhysicsConstraintConfiguration<?> how, CallbackInfoReturnable<PhysicsConstraintHandle> info) {
        Joints.add(one, other, info.getReturnValue());
    }
}
