package io.github.ashrielv.thebrine.data;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractHurtingProjectile;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.ProjectileImpactEvent;
import net.minecraftforge.eventbus.api.IEventBus;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.WeakHashMap;

/** Where a shot goes on to when somebody has beaten it aside. */
@FunctionalInterface
public interface Deflection {
    /** Back to where it came from, more or less, and not as fast. */
    Deflection REVERSE = shot -> {
        float turn = 170 + shot.level().random.nextFloat() * 20;
        shot.setDeltaMovement(shot.getDeltaMovement().scale(-0.5));
        shot.setYRot(shot.getYRot() + turn);
        shot.yRotO += turn;
        shot.hasImpulse = true;
    };

    void turn(Projectile shot);

    /** Somebody whom not every shot hits. */
    interface Fencer {
        /** What becomes of this one, or null if it hits. */
        @Nullable
        Deflection deflection(Projectile shot);
    }

    /** Only on servers. */
    default void send(Projectile shot) {
        this.turn(shot);
        // Fireballs are pushed on all the time, and have to be pushed that way now.
        if (!(shot instanceof AbstractHurtingProjectile ball)) return;
        Vec3 push = shot.getDeltaMovement().normalize().scale(new Vec3(ball.xPower, ball.yPower, ball.zPower).length() * 0.5);
        ball.xPower = push.x;
        ball.yPower = push.y;
        ball.zPower = push.z;
    }

    static void listen(IEventBus bus) {
        // Nobody can beat the same one aside twice in a row.
        Map<Projectile, Integer> last = new WeakHashMap<>();
        bus.addListener((ProjectileImpactEvent event) -> {
            if (event.isCanceled() || !(event.getRayTraceResult() instanceof EntityHitResult hit) || !(hit.getEntity() instanceof Fencer fencer)) return;
            Projectile shot = event.getProjectile();
            Deflection deflection = fencer.deflection(shot);
            if (deflection == null) return;
            event.setImpactResult(ProjectileImpactEvent.ImpactResult.SKIP_ENTITY);
            Entity by = hit.getEntity();
            if (!shot.level().isClientSide && !Integer.valueOf(by.getId()).equals(last.put(shot, by.getId()))) deflection.send(shot);
        });
    }
}
