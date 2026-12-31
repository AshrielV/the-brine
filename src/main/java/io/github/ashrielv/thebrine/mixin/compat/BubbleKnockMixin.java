package io.github.ashrielv.thebrine.mixin.compat;

import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import dev.ryanhcode.sable.api.block.BlockWithSubLevelCollisionCallback;
import dev.ryanhcode.sable.api.physics.callback.BlockSubLevelCollisionCallback;
import dev.ryanhcode.sable.sublevel.system.SubLevelPhysicsSystem;
import io.github.ashrielv.thebrine.compat.Stowage;
import io.github.ashrielv.thebrine.deck.EnchantedBubble;
import io.github.ashrielv.thebrine.deck.EnchantedBubbleEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;

/** Sable tells an enchanted bubble what it runs into, and how fast, and when it goes from one sub-level to another one or into the world. */
@Mixin(EnchantedBubble.class)
abstract class BubbleKnockMixin implements BlockWithSubLevelCollisionCallback, BlockSubLevelAssemblyListener {
    @Override
    public BlockSubLevelCollisionCallback sable$getCallback() {
        return (pos, other, at, speed) -> {
            if (SubLevelPhysicsSystem.getCurrentlySteppingSystem().getLevel().getBlockEntity(pos) instanceof EnchantedBubbleEntity bubble) bubble.knock(Math.abs(speed));
            return BlockSubLevelCollisionCallback.CollisionResult.NONE;
        };
    }

    @Override
    public void beforeMove(ServerLevel from, ServerLevel to, BlockState state, BlockPos before, BlockPos after) {
        Stowage.expect(Stowage.mass(from, before));
    }

    @Override
    public void afterMove(ServerLevel from, ServerLevel to, BlockState state, BlockPos before, BlockPos after) {
        Stowage.expect(0);
    }
}
