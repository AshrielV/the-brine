package io.github.ashrielv.thebrine.client.metal;

import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.deck.BubbleCoreEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

/** Ships in a bubble that closes or opens. Only ever loaded together with Sable. */
public final class Shrinking {
    private Shrinking() {
    }

    public static void shrink(ClientSubLevel ship, Pose3d pose, float partialTick) {
        for (BubbleCoreEntity core : BubbleCoreEntity.folding(ship.getLevel())) {
            if (!core.fleet().contains(ship.getUniqueId())) continue;
            float size = core.size(partialTick);
            if (size >= 1) continue;
            // In the first moment, it does not have its bubble yet.
            AABB box = core.room();
            if (box == null) return;
            // Everything goes to the middle of the bubble.
            Vec3 middle = SubLevels.outside(ship.getLevel(), core.getBlockPos(), box.getCenter());
            Vector3d center = new Vector3d(middle.x, middle.y, middle.z);
            pose.position().sub(center).mul(size).add(center);
            pose.scale().mul(size);
            return;
        }
    }
}
