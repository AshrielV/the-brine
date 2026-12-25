/*
 * Ported from VerticalSwimmingMoveControl of Alex's Caves by AlexModGuy, GPL-3.0.
 * Changed in December 2026: the Brine bobs in place when it has nowhere to go, instead of sinking.
 */
package io.github.ashrielv.thebrine.entity.ai;

import io.github.ashrielv.thebrine.entity.Brine;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.phys.Vec3;

/** Swims in any direction. */
public class SwimControl extends MoveControl {
    private static final float SPEED = 0.8F, MAX_TURN = 10;

    public SwimControl(Brine brine) {
        super(brine);
    }

    @Override
    public void tick() {
        if (this.operation != Operation.MOVE_TO || this.mob.getNavigation().isDone()) {
            this.mob.setSpeed(0);
            FlyControl.bob(this.mob);
            return;
        }
        Vec3 way = new Vec3(this.wantedX - this.mob.getX(), this.wantedY - this.mob.getY(), this.wantedZ - this.mob.getZ());
        double distance = way.length();
        if (distance < 1.0E-4) {
            this.mob.setSpeed(0);
            return;
        }
        double horizontal = way.horizontalDistance();
        this.mob.yBodyRot = this.mob.getYRot();
        float speed = (float) (this.speedModifier * this.mob.getAttributeValue(Attributes.MOVEMENT_SPEED) * SPEED);
        float turn = MAX_TURN;
        this.mob.addDeltaMovement(new Vec3(0, speed * way.y / distance * 0.4, 0));
        if (horizontal < this.mob.getBbWidth() + 1.4F) {
            speed *= 0.7F;
            turn = horizontal < 0.3 ? 0 : 40;
        }
        float yaw = (float) (Mth.atan2(way.z, way.x) * Mth.RAD_TO_DEG) - 90;
        this.mob.setYRot(this.rotlerp(this.mob.getYRot(), yaw, turn));
        this.mob.setSpeed(distance > 0.3 ? speed : 0);
    }
}
