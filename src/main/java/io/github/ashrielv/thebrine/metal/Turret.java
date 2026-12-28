package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.compat.SubLevels;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import io.github.ashrielv.thebrine.pet.PylonJob;
import io.github.ashrielv.thebrine.pet.Soul;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * A blaze that defends the surroundings of its pylon. A stand-in of it, which is not in the world, takes the blame for all that it does.
 * It aims at where things really are, also if one of both is on a sub-level of Sable.
 */
public abstract class Turret implements PylonJob {
    /** From here on it is cheaper to go through everybody there is than to ask for those in such a large box. */
    private static final double FAR = 32;
    /** How many of them it looks at in a tick, and how long it waits until it starts over. */
    private static final int LOOKS = 2, AGAIN = 10;

    private final Pylon pylon;
    @Nullable
    private Blaze self;
    private boolean everyone;
    @Nullable
    private LivingEntity target;
    /** Those that it still has to look at, the nearest one first. */
    private List<LivingEntity> queue = List.of();
    private int next, blind;
    private long again;
    private boolean news;

    protected Turret(Pylon pylon) {
        this.pylon = pylon;
    }

    public static void listen(IEventBus bus) {
        // Nobody can do anything to a blaze in a pylon, so nobody tries.
        bus.addListener((LivingChangeTargetEvent event) -> {
            if (event.getNewAboutToBeSetTarget() instanceof Blaze blaze && of(blaze) != null) event.setCanceled(true);
        });
    }

    @Nullable
    static Turret of(@Nullable Entity standIn) {
        return standIn instanceof Blaze ? standIn.getExistingDataOrNull(Content.TURRET) : null;
    }

    /** @param everyone whether it goes for all mobs and players, and not only for hostile mobs */
    public void setEveryone(boolean everyone) {
        if (this.everyone == everyone) return;
        this.everyone = everyone;
        this.target = null;
        this.queue = List.of();
    }

    // Whom it goes for

    /** Never its owner, their team, and their pets. Other players are among all, but not hostile, and neither are tamed monsters. */
    boolean isAfter(Entity entity) {
        if (this.self == null || !(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvulnerable() || Bond.protects(this.self, living)) return false;
        // Like any other blaze it leaves players alone who are in creative mode, or if it is peaceful.
        if (living instanceof Player) return this.everyone && this.self.canAttack(living);
        return living instanceof Mob && (this.everyone || living instanceof Enemy && Bond.of(living) == null && !(living instanceof OwnableEntity own && own.getOwnerUUID() != null));
    }

    @Nullable
    protected LivingEntity target() {
        return this.target;
    }

    /** Sticks to its target as long as it can see it, or else looks for the nearest one. */
    protected void look(ServerLevel level, Vec3 from, double range) {
        if (this.target != null) {
            if (!this.isAfter(this.target) || this.target.level() != level || Combat.center(this.target).distanceToSqr(from) > Mth.square(range + 1)) this.target = null;
            else if (level.getGameTime() % 5 == 0) {
                this.blind = this.sees(level, from, Combat.center(this.target)) ? 0 : this.blind + 1;
                if (this.blind > 3) this.target = null;
            }
        }
        if (this.target == null) {
            this.target = this.seek(level, from, range);
            this.blind = 0;
        }
    }

    protected void lookAway() {
        this.target = null;
    }

    /** Seeing somebody costs the most, so it only checks that for a few of them per tick. */
    @Nullable
    private LivingEntity seek(ServerLevel level, Vec3 from, double range) {
        if (this.next >= this.queue.size()) {
            long now = level.getGameTime();
            // Not all of them at the same time.
            if (now < this.again && this.again - now <= 2 * AGAIN) return null;
            this.again = now + AGAIN + (this.pylon.pos().hashCode() & 3);
            List<LivingEntity> all = range > FAR ? Lookout.everybody(level) : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(range));
            this.next = 0;
            this.queue = all.stream().filter(one -> one.distanceToSqr(from) <= range * range && one.level() == level && this.isAfter(one) && level.isPositionEntityTicking(one.blockPosition()))
                    .sorted(Comparator.comparingDouble(one -> one.distanceToSqr(from))).toList();
        }
        for (int looks = 0; looks < LOOKS && this.next < this.queue.size(); looks++) {
            LivingEntity one = this.queue.get(this.next++);
            if (!this.isAfter(one) || one.distanceToSqr(from) > range * range || !this.sees(level, from, Combat.center(one))) continue;
            this.queue = List.of();
            return one;
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    protected boolean sees(ServerLevel level, Vec3 from, Vec3 to) {
        // Looking at a chunk that is not there would load it.
        if (!level.hasChunksAt(Mth.floor(Math.min(from.x, to.x)), Mth.floor(Math.min(from.z, to.z)), Mth.floor(Math.max(from.x, to.x)), Mth.floor(Math.max(from.z, to.z)))) return false;
        return this.self != null && Combat.isClear(this.self, from, to);
    }

    // The stand-in

    /** @param eyes where it looks out from */
    @Nullable
    protected <T extends Blaze> T self(ServerLevel level, Class<T> type, Vec3 eyes) {
        if (this.self == null || this.self.level() != level) {
            Soul soul = this.pylon.soul();
            this.self = soul == null ? null : soul.create(level);
            if (this.self == null) return null;
            this.self.setInvulnerable(true);
            this.self.setData(Content.TURRET, this);
            // It sides with whoever has put it there, no matter whose it is.
            if (this.pylon.placer() != null) this.self.setData(Content.BOND, new Bond(this.pylon.placer(), Bond.Order.STAY, this.pos(), 0, Optional.empty()));
        }
        this.self.setPos(eyes.x, eyes.y - this.self.getEyeHeight(), eyes.z);
        return type.isInstance(this.self) ? type.cast(this.self) : null;
    }

    // Where things are

    protected BlockPos pos() {
        return this.pylon.pos();
    }

    @Nullable
    protected Level pylonLevel() {
        return this.pylon.level();
    }

    /** From a place seen from the corner of the block to a real one. */
    protected Vec3 outside(ServerLevel level, Vec3 at) {
        return SubLevels.outside(level, this.pos(), Vec3.atLowerCornerOf(this.pos()).add(at));
    }

    protected Vec3 inside(ServerLevel level, Vec3 at) {
        return SubLevels.inside(level, this.pos(), at).subtract(Vec3.atLowerCornerOf(this.pos()));
    }

    protected Vec3 turnInside(ServerLevel level, Vec3 direction) {
        return SubLevels.turnInside(level, this.pos(), direction);
    }

    protected static void play(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch);
    }

    // News

    protected void spread() {
        this.news = true;
    }

    @Override
    public boolean takeNews() {
        boolean news = this.news;
        this.news = false;
        return news;
    }
}
