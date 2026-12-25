/*
 * Ported from DeepOneMageEntity.FlightMoveController of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: rearranged.
 */
package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/** Floats over land, bobbing up and down. */
public class FlyControl extends MoveControl {
    public FlyControl(Brine brine) {
        super(brine);
    }

    static void bob(Mob mob) {
        mob.addDeltaMovement(new Vec3(0, Math.sin(mob.tickCount * 0.1) * 0.005, 0));
    }

    @Override
    public void tick() {
        bob(this.mob);
        if (this.operation != Operation.MOVE_TO) return;
        Vec3 way = new Vec3(this.wantedX - this.mob.getX(), this.wantedY - this.mob.getY(), this.wantedZ - this.mob.getZ());
        double distance = way.length();
        double size = this.mob.getBoundingBox().getSize();
        if (distance < size * 0.3) {
            this.operation = Operation.WAIT;
            return;
        }
        this.mob.addDeltaMovement(way.scale(this.speedModifier * 0.025 / distance));
        if (this.mob.getTarget() == null && distance >= size) this.mob.setYRot((float) (-Mth.atan2(way.x, way.z) * Mth.RAD_TO_DEG));
    }
}
