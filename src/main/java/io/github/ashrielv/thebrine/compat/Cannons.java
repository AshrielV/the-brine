package io.github.ashrielv.thebrine.compat;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;
import rbasamoyai.createbigcannons.index.CBCMunitionPropertiesHandlers;
import rbasamoyai.createbigcannons.munitions.AbstractCannonProjectile;
import rbasamoyai.createbigcannons.munitions.fragment_burst.CBCProjectileBurst;
import rbasamoyai.ritchiesprojectilelib.projectile_burst.ProjectileBurst;

/** The shells of Create Big Cannons. They do not hit others in the way that everything else does. */
public final class Cannons {
    private static final boolean LOADED = ModList.get().isLoaded("createbigcannons");

    /** Something that is in the way of splinters. */
    public interface Sieve {
        /** Returns whether it stops one on its way through these places. */
        boolean stops(Vec3 from, Vec3 to, float damage);
    }

    /** Something that sends shots back. */
    public interface Mirror {
        /** Returns where one is sent back on its way through these places, or null if it may go on. */
        @Nullable
        Vec3 meet(Vec3 from, Vec3 to);
    }

    private Cannons() {
    }

    /** What a shell does to whoever it hits, or -1 if this is something else. */
    public static float damage(Projectile shot) {
        return LOADED ? Shells.damage(shot) : -1;
    }

    /**
     * Grapeshot and the like stays where it was fired, and only its pieces fly. Takes out those that get stopped.
     *
     * @param at where it is
     * @return false if this is something else
     */
    public static boolean sift(Projectile shot, Vec3 at, Sieve sieve) {
        return LOADED && Shells.sift(shot, at, sieve);
    }

    /**
     * Turns around those pieces of grapeshot and the like that get sent back.
     *
     * @param at where it is
     * @return false if this is something else
     */
    public static boolean turn(Projectile shot, Vec3 at, Mirror mirror) {
        return LOADED && Shells.turn(shot, at, mirror);
    }

    /** Where that piece of grapeshot and the like is that is closest to here, or just here if there is none left. Null if this is something else. */
    @Nullable
    public static Vec3 piece(Projectile shot, Vec3 near) {
        return LOADED ? Shells.piece(shot, near) : null;
    }

    /** Only ever loaded together with the mod. */
    private static final class Shells {
        @Nullable
        static Vec3 piece(Projectile shot, Vec3 near) {
            if (!(shot instanceof ProjectileBurst burst)) return null;
            Vec3 best = null;
            for (ProjectileBurst.SubProjectile piece : burst.getSubProjectiles()) {
                double[] place = piece.displacement();
                Vec3 at = shot.position().add(place[0], place[1], place[2]);
                if (best == null || at.distanceToSqr(near) < best.distanceToSqr(near)) best = at;
            }
            return best == null ? near : best;
        }

        static float damage(Projectile shot) {
            return shot instanceof AbstractCannonProjectile shell ? shell.getDamageProperties().entityDamage() : -1;
        }

        static boolean turn(Projectile shot, Vec3 at, Mirror mirror) {
            if (!(shot instanceof ProjectileBurst burst)) return false;
            for (ProjectileBurst.SubProjectile piece : burst.getSubProjectiles()) {
                double[] place = piece.displacement(), speed = piece.velocity();
                Vec3 from = at.add(place[0], place[1], place[2]), back = mirror.meet(from, from.add(speed[0], speed[1], speed[2]));
                if (back == null) continue;
                Vec3 there = back.subtract(at);
                place[0] = there.x;
                place[1] = there.y;
                place[2] = there.z;
                for (int i = 0; i < 3; i++) speed[i] = -speed[i];
            }
            return true;
        }

        static boolean sift(Projectile shot, Vec3 at, Sieve sieve) {
            if (!(shot instanceof ProjectileBurst burst)) return false;
            float damage = burst instanceof CBCProjectileBurst ? CBCMunitionPropertiesHandlers.PROJECTILE_BURST.getPropertiesOf(burst).damage().entityDamage() : 1;
            burst.getSubProjectiles().removeIf(piece -> {
                Vec3 from = at.add(piece.displacement()[0], piece.displacement()[1], piece.displacement()[2]);
                return sieve.stops(from, from.add(piece.velocity()[0], piece.velocity()[1], piece.velocity()[2]), damage);
            });
            return true;
        }
    }
}
