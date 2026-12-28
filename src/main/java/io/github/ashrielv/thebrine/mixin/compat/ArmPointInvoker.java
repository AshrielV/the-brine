package io.github.ashrielv.thebrine.mixin.compat;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Where the claw of a mechanical arm goes, which is also where the rods of a nickel blaze go. */
@Pseudo
@Mixin(targets = "com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint")
public interface ArmPointInvoker {
    @Invoker("getInteractionPositionVector")
    Vec3 theBrine$position();

    /** Which way the claw points when it is there. */
    @Invoker("getInteractionDirection")
    Direction theBrine$side();
}
