package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import io.github.ashrielv.thebrine.deck.EnchantedBubble;
import io.github.ashrielv.thebrine.deck.EnchantedBubbleEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Sable tells an enchanted bubble what it runs into, and how fast. */
@Mixin(EnchantedBubble.class)
abstract class BubbleKnockMixin implements BlockWithSubLevelCollisionCallback {
    @Override
    public BlockSubLevelCollisionCallback sable$getCallback() {
        return (pos, other, at, speed) -> {
            if (SubLevelPhysicsSystem.getCurrentlySteppingSystem().getLevel().getBlockEntity(pos) instanceof EnchantedBubbleEntity bubble) bubble.knock(Math.abs(speed));
            return BlockSubLevelCollisionCallback.CollisionResult.NONE;
        };
    }
}
