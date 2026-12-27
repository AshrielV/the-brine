package io.github.ashrielv.thebrine.compat;

import com.rekindled.embers.ConfigManager;
import com.rekindled.embers.api.projectile.EffectArea;
import com.rekindled.embers.api.projectile.EffectDamage;
import com.rekindled.embers.api.projectile.ProjectileFireball;
import com.rekindled.embers.api.projectile.ProjectileRay;
import com.rekindled.embers.damage.DamageEmber;
import com.rekindled.embers.datagen.EmbersDamageTypes;
import com.rekindled.embers.datagen.EmbersSounds;
import com.rekindled.embers.particle.GlowParticleOptions;
import com.rekindled.embers.util.EmbersColors;
import io.github.ashrielv.thebrine.Content;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** The weapons of Embers that the dawnstone ones use. Only call its methods while {@link #LOADED} is true. */
public final class Embers {
    public static final boolean LOADED = ModList.get().isLoaded("embers");

    private Embers() {
    }

    /** The shot of an Ancient Golem. */
    public static void golemShot(LivingEntity shooter, Vec3 from, Vec3 direction) {
        Weapons.golemShot(shooter, from, direction);
    }

    /** The same, only smaller and not as bad. */
    public static void spark(LivingEntity shooter, Vec3 from, Vec3 direction, float damage) {
        Weapons.spark(shooter, from, direction, damage);
    }

    /**
     * The shot of a Blazing Ray, as strong as the config of Embers says.
     *
     * @param stopped whether whoever it hits can stop it with their shield
     */
    public static void blazingRay(LivingEntity shooter, Vec3 from, Vec3 direction, boolean stopped) {
        Weapons.blazingRay(shooter, from, direction, stopped);
    }

    /** How far that goes. */
    public static double rayLength() {
        return Weapons.rayLength();
    }

    /** The shot of a fully charged Cinder Staff. */
    public static void cinderBall(LivingEntity shooter, Vec3 from, Vec3 direction) {
        Weapons.cinderBall(shooter, from, direction);
    }

    /** The sound of a Cinder Staff that is being charged. */
    public static void chargeSound(LivingEntity shooter) {
        Weapons.chargeSound(shooter);
    }

    /** The glow that gathers at the tip of a Cinder Staff, from 0 to 1. For clients. */
    public static void gather(Level level, Vec3 at, float charge) {
        Weapons.gather(level, at, charge);
    }

    /** Java wants to see the classes of Embers as soon as it loads this one, so nothing else may be in here. */
    private static final class Weapons {
        static void golemShot(LivingEntity shooter, Vec3 from, Vec3 direction) {
            new ProjectileFireball(shooter, from, direction.scale(0.5), 4, 160, new EffectDamage(4, entity -> ember(shooter), 1, 1)).shoot(shooter.level());
            play(shooter, EmbersSounds.FIREBALL.get(), 1);
        }

        static void spark(LivingEntity shooter, Vec3 from, Vec3 direction, float damage) {
            new ProjectileFireball(shooter, from, direction.scale(0.5), 2.2F, 100, new EffectDamage(damage, entity -> ember(shooter), 1, 1)).shoot(shooter.level());
            play(shooter, EmbersSounds.FIREBALL.get(), 1.25F);
        }

        static double rayLength() {
            return ConfigManager.BLAZING_RAY_MAX_DISTANCE.get();
        }

        static void blazingRay(LivingEntity shooter, Vec3 from, Vec3 direction, boolean stopped) {
            Vec3 to = from.add(direction.scale(rayLength()));
            new ProjectileRay(shooter, from, to, false, new EffectDamage(ConfigManager.BLAZING_RAY_DAMAGE.get().floatValue(), entity -> stopped ? shooter.damageSources().source(Content.SCORCH, shooter) : ember(shooter), 1, 1)).shoot(shooter.level());
            play(shooter, EmbersSounds.BLAZING_RAY_FIRE.get(), 1);
        }

        static void cinderBall(LivingEntity shooter, Vec3 from, Vec3 direction) {
            EffectDamage damage = new EffectDamage(ConfigManager.CINDER_STAFF_DAMAGE.get().floatValue(), entity -> ember(shooter), 1, 1);
            new ProjectileFireball(shooter, from, direction.scale(0.85), ConfigManager.CINDER_STAFF_SIZE.get(), ConfigManager.CINDER_STAFF_LIFETIME.get(),
                    new EffectArea(damage, ConfigManager.CINDER_STAFF_AOE_SIZE.get(), false)).shoot(shooter.level());
            play(shooter, EmbersSounds.FIREBALL_BIG.get(), 1.5F);
        }

        static void gather(Level level, Vec3 at, float charge) {
            float size = (float) (charge * ConfigManager.CINDER_STAFF_SIZE.get()) / 1.75F;
            for (int i = 0; i < 4; i++) {
                level.addParticle(new GlowParticleOptions(EmbersColors.EMBER, size, 24), true, at.x, at.y, at.z,
                        (level.random.nextFloat() - 0.5) * 0.12, (level.random.nextFloat() - 0.5) * 0.12, (level.random.nextFloat() - 0.5) * 0.12);
            }
        }

        static void chargeSound(LivingEntity shooter) {
            play(shooter, EmbersSounds.CINDER_STAFF_CHARGE.get(), 1.5F);
        }

        static DamageSource ember(LivingEntity shooter) {
            return new DamageEmber(shooter.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(EmbersDamageTypes.EMBER_KEY), shooter, true);
        }

        static void play(LivingEntity shooter, SoundEvent sound, float volume) {
            shooter.playSound(sound, volume, 0.95F + shooter.getRandom().nextFloat() * 0.1F);
        }
    }
}
