package io.github.ashrielv.thebrine.compat;

import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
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

    /** Only ever loaded together with the mod. */
    private static final class Shells {
        static float damage(Projectile shot) {
            return shot instanceof AbstractCannonProjectile shell ? shell.getDamageProperties().entityDamage() : -1;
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
