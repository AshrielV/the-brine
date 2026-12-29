package io.github.ashrielv.thebrine.metal;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;

/** For one that swims through the air: it goes up and down as freely as to the sides, and stays wherever it stops. */
final class SwimControl extends HoverControl {
    private static final double PACE = 0.8, GRIP = 0.14;
    /** How far above the ground it treads air. Farther up than that it sinks a little. */
    private static final double LOWEST = 0.7, HIGHEST = 3.5;

    SwimControl(MetalBlaze blaze) {
        super(blaze);
    }

    @Override
    public void tick() {
        LivingEntity target = this.blaze.getTarget();
        Vec3 movement = this.blaze.getDeltaMovement();
        if (this.blaze instanceof AluminumBlaze aluminum && aluminum.isGrounded()) {
            this.forget();
            // Blazes sink slowly, and this one has nothing to hold on to.
            double fall = this.blaze.onGround() || movement.y >= 0 ? movement.y : movement.y / 0.6;
            this.blaze.setDeltaMovement(movement.x * 0.85, fall - 0.08, movement.z * 0.85);
            return;
        }
        if (this.isDriven()) {
            super.tick();
            if (target != null) this.face(target.position().subtract(this.blaze.position()));
            else if (movement.horizontalDistance() > 0.05) this.face(movement);
            return;
        }
        Vec3 wish;
        if (this.operation == Operation.MOVE_TO) {
            this.operation = Operation.WAIT;
            Vec3 way = new Vec3(this.wantedX - this.blaze.getX(), this.wantedY + 0.3 - this.blaze.getY(), this.wantedZ - this.blaze.getZ());
            double top = this.blaze.getAttributeValue(Attributes.MOVEMENT_SPEED) * PACE * this.speedModifier, length = way.length();
            wish = length < 0.05 ? Vec3.ZERO : way.scale(Math.min(top, length) / length);
            // The game looks at this to see whether it is stuck.
            this.blaze.setSpeed((float) (this.blaze.getAttributeValue(Attributes.MOVEMENT_SPEED) * this.speedModifier));
            if (target == null && way.horizontalDistance() > 0.3) this.face(way);
        } else {
            double above = this.blaze.getY() - this.ground();
            wish = new Vec3(0, Mth.clamp(above < LOWEST ? (LOWEST - above) * 0.2 : above > HIGHEST ? (HIGHEST - above) * 0.05 : 0, -0.07, 0.12) + Math.sin((this.blaze.tickCount + this.blaze.getId() * 13) * 0.08) * 0.012, 0);
        }
        if (target != null) this.face(target.position().subtract(this.blaze.position()));
        if (this.blaze.isInWater()) wish = new Vec3(wish.x, 0.2, wish.z);
        this.blaze.setDeltaMovement(movement.lerp(wish, GRIP));
    }
}
