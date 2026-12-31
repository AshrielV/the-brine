package io.github.ashrielv.thebrine.compat;

import io.github.ashrielv.thebrine.pet.Bond;
import io.redspace.irons_artifice.advancement.ShotRecord;
import io.redspace.irons_artifice.api.AmmoEvent;
import io.redspace.irons_artifice.api.GunAboutToShootEvent;
import io.redspace.irons_artifice.api.GunShootEvent;
import io.redspace.irons_artifice.client.ClientHelper;
import io.redspace.irons_artifice.data.MuzzleFlashSettings;
import io.redspace.irons_artifice.data.ShotComponents;
import io.redspace.irons_artifice.entity.Bullet;
import io.redspace.irons_artifice.gun.ArmPoseKind;
import io.redspace.irons_artifice.gun.ShotProfile;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.item.GunplayManager;
import io.redspace.irons_artifice.modifier.OnShotEffect;
import io.redspace.irons_artifice.network.packets.ClientboundMuzzleFlashPacket;
import io.redspace.irons_artifice.network.packets.MuzzleFlashVisuals;
import io.redspace.irons_artifice.registry.IronsArtificeEntities;
import io.redspace.irons_artifice.utils.IronsArtificeTags;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import software.bernie.geckolib.animatable.GeoItem;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/** The guns of Iron's Arms 'n Artifice, for those who have no hands to hold them. */
public final class Gunplay {
    public static final boolean LOADED = ModList.get().isLoaded("irons_artifice");

    private Gunplay() {
    }

    public static boolean isGun(ItemStack stack) {
        return LOADED && !stack.isEmpty() && Guns.isGun(stack);
    }

    /** Before anybody draws it, so that each of them moves on its own. */
    public static void name(ItemStack gun, ServerLevel level) {
        GeoItem.getOrAssignId(gun, level);
    }

    /** From where one holds it to where the bullets come out, in blocks. */
    public static double length(ItemStack gun) {
        return Guns.length(gun);
    }

    /** On clients: a gun does what it does in the hands of a player. */
    public static void play(ItemStack gun, boolean reload) {
        if (isGun(gun)) Client.play(gun, reload);
    }

    /** Whether a gun can be loaded with this. */
    public static boolean isAmmo(ItemStack stack) {
        return LOADED && !stack.isEmpty() && Guns.isAmmo(stack);
    }

    /** Whether there is still something in its magazine. */
    public static boolean isLoaded(ItemStack gun) {
        return isGun(gun) && Guns.count(gun) > 0;
    }

    /** How many rounds would still fit into it. */
    public static int missing(ItemStack gun) {
        return isGun(gun) ? Guns.missing(gun) : 0;
    }

    /** Ticks until it is loaded again. */
    public static int reloadTicks(ItemStack gun) {
        return isGun(gun) ? Guns.reloadTicks(gun) : 0;
    }

    /** Where the rounds come from. */
    public interface Supply {
        int rounds();

        void spend(int rounds);
    }

    /** What a gun is doing. */
    public static final class Trigger {
        private int wait;
        /** Seconds since it has begun to reload, or less than 0. */
        private double loading = -1;

        public boolean isLoading() {
            return this.loading >= 0;
        }

        /**
         * Every tick.
         *
         * @param gun    where it is
         * @param change what to do with the gun when there is more or less in it than before
         * @param muzzle where the bullets come out
         * @param way    where it points
         * @param pull   whether it should shoot as soon as it can
         * @param calm   whether there is time to load it before it is empty
         * @return what one should see of that
         */
        public Act tick(ServerLevel level, Mob shooter, Entity gun, ItemStack stack, Consumer<ItemStack> change, Supply supply, Vec3 muzzle, Vec3 way, boolean pull, boolean calm) {
            return Guns.tick(this, level, shooter, gun, stack, change, supply, muzzle, way, pull, calm);
        }
    }

    public enum Act {NOTHING, SHOT, RELOAD}

    /** Only ever loaded together with the mod. */
    private static final class Guns {
        static boolean isGun(ItemStack stack) {
            return stack.getItem() instanceof GunItem;
        }

        static double length(ItemStack stack) {
            return stack.getItem() instanceof GunItem gun && gun.getGun().armPoseKind() == ArmPoseKind.PISTOL ? 0.8 : 1.5;
        }

        static boolean isAmmo(ItemStack stack) {
            return stack.is(IronsArtificeTags.AMMO);
        }

        static int count(ItemStack stack) {
            return GunItem.getMagazine(stack).count();
        }

        static int missing(ItemStack stack) {
            return GunItem.getMagazine(stack).missing(((GunItem) stack.getItem()).magazineCapacity());
        }

        static int reloadTicks(ItemStack stack) {
            GunItem item = (GunItem) stack.getItem();
            return (int) Math.ceil(item.getGun().reloadTimeTicks() / Math.max(0.05, GunplayManager.compose(null, item.getGun(), stack).value(ShotComponents.RELOAD_SPEED_MULTIPLIER)));
        }

        private static void fill(ItemStack stack, int count, Consumer<ItemStack> change) {
            // Another one, or nobody would notice.
            ItemStack changed = stack.copy();
            GunItem.setMagazine(changed, GunItem.getMagazine(stack).with(count));
            change.accept(changed);
        }

        static Act tick(Trigger trigger, ServerLevel level, Mob shooter, Entity gun, ItemStack stack, Consumer<ItemStack> change, Supply supply, Vec3 muzzle, Vec3 way, boolean pull, boolean calm) {
            if (!(stack.getItem() instanceof GunItem item)) return Act.NOTHING;
            if (trigger.loading >= 0) {
                double speed = GunplayManager.compose(shooter, item.getGun(), stack).value(ShotComponents.RELOAD_SPEED_MULTIPLIER), before = trigger.loading;
                trigger.loading += speed / 20;
                item.getGun().reloadCues().playCuesBetween(gun, gun.position(), SoundSource.NEUTRAL, before, trigger.loading, (float) ((speed + 2) / 3));
                if (trigger.loading < item.getGun().reloadTimeTicks() / 20.0) return Act.NOTHING;
                trigger.loading = -1;
                // Another gun may have been faster.
                int rounds = Math.min(missing(stack), supply.rounds());
                if (rounds > 0) {
                    supply.spend(rounds);
                    fill(stack, count(stack) + rounds, change);
                }
                return Act.NOTHING;
            }
            if (trigger.wait > 0) {
                trigger.wait--;
                return Act.NOTHING;
            }
            int count = count(stack);
            if (count == 0 || calm) return load(trigger, stack, supply);
            if (!pull) return Act.NOTHING;
            ShotProfile profile = GunplayManager.compose(shooter, item.getGun(), stack);
            int needs = NeoForge.EVENT_BUS.post(new AmmoEvent.Amount(shooter, profile, 1)).getAmmoToConsume();
            if (count < needs) return load(trigger, stack, supply);
            trigger.wait = profile.fireDelayTicks();
            if (!shoot(level, shooter, gun, muzzle, way, profile, count == item.magazineCapacity())) return Act.NOTHING;
            if (needs > 0) {
                AmmoEvent.Consume spent = NeoForge.EVENT_BUS.post(new AmmoEvent.Consume(shooter, profile, needs));
                if (!spent.isCanceled()) fill(stack, count - spent.getAmmoToConsume(), change);
            }
            return Act.SHOT;
        }

        private static Act load(Trigger trigger, ItemStack stack, Supply supply) {
            if (missing(stack) <= 0 || supply.rounds() <= 0) return Act.NOTHING;
            trigger.loading = 0;
            return Act.RELOAD;
        }

        /** What the mod itself does for a shot, but from where the gun is and not from the eyes of the shooter. */
        private static boolean shoot(ServerLevel level, Mob shooter, Entity gun, Vec3 muzzle, Vec3 way, ShotProfile profile, boolean full) {
            if (NeoForge.EVENT_BUS.post(new GunAboutToShootEvent(shooter, profile)).isCanceled()) return false;
            GunShootEvent.Pre event = NeoForge.EVENT_BUS.post(new GunShootEvent.Pre(shooter, profile, muzzle, way));
            Vec3 from = event.getOrigin(), to = event.getDirection();
            profile.peek(ShotComponents.GUNSHOT_SOUND).playGunShotSound(level, from);
            for (OnShotEffect effect : profile.peek(ShotComponents.ON_SHOT).all()) effect.onShot(level, shooter, profile);
            UUID shot = UUID.randomUUID();
            int count = Math.max(1, (int) Math.round(profile.value(ShotComponents.PROJECTILE_COUNT)));
            for (int i = 0; i < count; i++) {
                Bullet bullet = new Bullet(IronsArtificeEntities.BULLET.get(), level);
                bullet.setOwner(shooter);
                Bond.lend(shooter, bullet);
                bullet.applyProfile(profile.copy());
                bullet.setShotRecord(ShotRecord.of(shot, full));
                bullet.setPos(from);
                bullet.shoot(to.x, to.y, to.z, (float) profile.value(ShotComponents.BULLET_SPEED), (float) Math.max(0, profile.value(ShotComponents.SPREAD)));
                level.addFreshEntity(bullet);
            }
            flash(level, gun, from, profile);
            NeoForge.EVENT_BUS.post(new GunShootEvent.Post(shooter, profile));
            return true;
        }

        /** Nobody holds a gun with the ID of the gun itself, so the flash is right where this says. */
        private static void flash(ServerLevel level, Entity gun, Vec3 at, ShotProfile profile) {
            MuzzleFlashSettings settings = profile.peek(ShotComponents.MUZZLE_FLASH);
            if (!settings.hasVisuals()) return;
            Optional<ParticleOptions> flash = settings.types().isEmpty() ? Optional.empty() : Optional.of(settings.pick(level.random).particle(settings.pickTint(level.random)));
            PacketDistributor.sendToPlayersTrackingEntity(gun, new ClientboundMuzzleFlashPacket(new MuzzleFlashVisuals(flash, List.copyOf(settings.airBursts()), List.copyOf(settings.underwaterBursts())),
                    gun.getId(), gun.getDeltaMovement(), (float) profile.value(ShotComponents.MUZZLE_OFFSET), at));
        }
    }

    /** The same, and only on clients. */
    private static final class Client {
        static void play(ItemStack stack, boolean reload) {
            if (!(stack.getItem() instanceof GunItem gun)) return;
            double speed = reload ? GunplayManager.compose(null, gun.getGun(), stack).value(ShotComponents.RELOAD_SPEED_MULTIPLIER) : 1;
            ClientHelper.playClientGunAnimation(gun, GeoItem.getId(stack), reload ? "reload" : "fire", speed, 0, 0, 0);
        }
    }
}
