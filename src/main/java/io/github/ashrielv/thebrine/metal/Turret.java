package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.Content;
import io.github.ashrielv.thebrine.pet.Bond;
import io.github.ashrielv.thebrine.pet.Pylon;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Blaze;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/** A blaze that defends the surroundings of its pylon. */
public abstract class Turret extends CagedBlaze {
    /** From here on it is cheaper to go through everybody there is than to ask for those in such a large box. */
    private static final double FAR = 32;
    /** How many of them it looks at in a tick, and how long it waits until it starts over. */
    private static final int LOOKS = 2, AGAIN = 10;

    private boolean everyone;
    @Nullable
    private LivingEntity target;
    /** Those that it still has to look at, the nearest one first. */
    private List<LivingEntity> queue = List.of();
    private int next, blind;
    private long again;
    @Nullable
    private LivingEntity followed;
    private Vec3 pace = Vec3.ZERO, before = Vec3.ZERO;

    protected Turret(Pylon pylon) {
        super(pylon);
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

    @Override
    protected void introduce(Blaze self) {
        self.setData(Content.TURRET, this);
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
        Blaze self = this.self();
        if (self == null || !(entity instanceof LivingEntity living) || !living.isAlive() || living.isInvulnerable() || Bond.protects(self, living)) return false;
        // Like any other blaze it leaves players alone who are in creative mode, or if it is peaceful.
        if (living instanceof Player) return this.everyone && self.canAttack(living);
        return living instanceof Mob && (this.everyone || isHostile(living));
    }

    /** A monster that nobody has tamed. */
    public static boolean isHostile(LivingEntity living) {
        return living instanceof Enemy && Bond.master(living) == null;
    }

    /** Whether its attack does anything to somebody that it is after. */
    protected boolean canHurt(LivingEntity one) {
        return true;
    }

    @Nullable
    protected LivingEntity target() {
        return this.target;
    }

    /** Sticks to its target as long as it can see it, or else looks for the nearest one. */
    protected void look(ServerLevel level, Vec3 from, double range) {
        if (this.target != null) {
            if (!this.isAfter(this.target) || !this.canHurt(this.target) || this.target.level() != level || Combat.center(this.target).distanceToSqr(from) > Mth.square(range + 1)) this.target = null;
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

    /** Every tick. Remembers how fast its target has been moving lately. */
    protected void follow(@Nullable LivingEntity target) {
        if (target != null) {
            this.pace = target == this.followed ? this.pace.lerp(target.position().subtract(this.before), 0.25) : Vec3.ZERO;
            this.before = target.position();
        }
        this.followed = target;
    }

    /**
     * Where its target will be when a shot gets there, or where it is now if there is a wall in the way.
     *
     * @param flight how many ticks a shot needs for so many blocks
     */
    protected Vec3 ahead(ServerLevel level, Vec3 from, LivingEntity target, DoubleUnaryOperator flight) {
        Vec3 center = Combat.center(target);
        double time = flight.applyAsDouble(center.distanceTo(from)) + 1;
        Vec3 later = center.add(this.pace.multiply(time, target.onGround() ? 0 : time, time));
        return this.sees(level, from, later) ? later : center;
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
            this.again = now + AGAIN + (this.pos().hashCode() & 3);
            List<LivingEntity> all = range > FAR ? Lookout.everybody(level) : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, from).inflate(range));
            this.next = 0;
            this.queue = all.stream().filter(one -> one.distanceToSqr(from) <= range * range && one.level() == level && this.isAfter(one) && this.canHurt(one) && level.isPositionEntityTicking(one.blockPosition()))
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
}
