package io.github.ashrielv.thebrine.metal;

import io.github.ashrielv.thebrine.entity.ai.flicker.LavaPools;
import io.github.ashrielv.thebrine.pet.Bond;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.EnumSet;

/** What a zinc Flicker has in mind. */
final class ZincGoals {
    private ZincGoals() {
    }

    /** Never stays anywhere for long: it darts off, stops, looks around, and darts off again. */
    static final class Dart extends Goal {
        private final ZincFlicker flicker;
        private int pause = 20;

        Dart(ZincFlicker flicker) {
            this.flicker = flicker;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            // Hurt, it stays under even if the edge of the pool hides the player from it.
            if (this.flicker.isPassenger() || this.flicker.isDoused() || this.flicker.isBusy() || this.flicker.isUnderCover() || --this.pause > 0) return false;
            RandomSource random = this.flicker.getRandom();
            for (int i = 0; i < 5; i++) {
                double around = random.nextDouble() * Math.PI * 2, far = 2.5 + random.nextDouble() * 5;
                Vec3 to = this.flicker.position().add(Math.cos(around) * far, 0, Math.sin(around) * far);
                if (this.flicker.isWithinRestriction(BlockPos.containing(to)) && this.flicker.dart(to)) return true;
            }
            this.pause = 5;
            return false;
        }

        @Override
        public boolean canContinueToUse() {
            return this.flicker.isBusy();
        }

        @Override
        public void stop() {
            // Counted in every other tick. Sometimes it changes its mind at once.
            RandomSource random = this.flicker.getRandom();
            this.pause = random.nextInt(4) == 0 ? 1 : 6 + random.nextInt(20);
        }
    }

    /** Goes to somebody to sit on, and leaps. */
    static final class Board extends Goal {
        private static final double RANGE = 18, LEAP = 3.6;
        private static final int PATIENCE = 160;
        private final ZincFlicker flicker;
        @Nullable
        private LivingEntity mount;
        private int nextSearch, ticks;

        Board(ZincFlicker flicker) {
            this.flicker = flicker;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!this.flicker.isWilling() || --this.nextSearch > 0) return false;
            this.nextSearch = 5;
            this.mount = this.search();
            return this.mount != null;
        }

        @Nullable
        private LivingEntity search() {
            if (Bond.of(this.flicker) != null) {
                Player owner = Bond.owner(this.flicker);
                return owner != null && this.flicker.accepts(owner) && this.flicker.distanceTo(owner) < 6 && this.flicker.hasLineOfSight(owner) ? owner : null;
            }
            return this.flicker.level().getEntitiesOfClass(LivingEntity.class, this.flicker.getBoundingBox().inflate(RANGE, 5, RANGE), this.flicker::accepts)
                    .stream().min(Comparator.comparingDouble(this::effort)).filter(this.flicker::hasLineOfSight).orElse(null);
        }

        /** It rather takes one that nobody sits on yet, and that no player is close to. */
        private double effort(LivingEntity other) {
            Player threat = this.flicker.threat();
            return this.flicker.distanceTo(other) + (other.isVehicle() ? 7 : 0) + (threat != null && threat.distanceTo(other) < 3 ? 6 : 0);
        }

        @Override
        public boolean canContinueToUse() {
            return this.mount != null && (this.flicker.isBusy() || this.flicker.isWilling() && this.flicker.accepts(this.mount) && this.flicker.distanceTo(this.mount) < RANGE * 1.3 && this.ticks < PATIENCE);
        }

        @Override
        public void start() {
            this.ticks = 0;
        }

        @Override
        public void stop() {
            // It could not get there, so somebody else may have a turn first.
            if (this.ticks >= PATIENCE) this.nextSearch = 100;
            this.mount = null;
            this.flicker.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            this.ticks++;
            if (this.mount == null || this.flicker.isPassenger() || !this.flicker.moves().idle()) return;
            this.flicker.getLookControl().setLookAt(this.mount, 30, 40);
            Vec3 way = this.mount.position().subtract(this.flicker.position());
            double flat = way.horizontalDistance();
            if (flat < LEAP && Math.abs(way.y) < 4) {
                if (this.flicker.onGround() || this.flicker.isBathing()) this.flicker.board(this.mount);
                return;
            }
            // Darting there would not make it any faster to somebody who is right around the corner.
            if (flat > LEAP + 1.5 && this.flicker.dart(this.flicker.position().add(way.multiply(1, 0, 1).scale(Math.min(7, flat - 2) / flat)))) return;
            Footwork.approach(this.flicker, this.mount, 1.35);
        }
    }

    /** Keeps away from players. If there is lava or molten zinc, it knows that nobody will follow it in there. */
    static final class Evade extends Goal {
        private final ZincFlicker flicker;
        private int nextSpot;

        Evade(ZincFlicker flicker) {
            this.flicker = flicker;
            this.setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return this.flicker.threat() != null && !this.flicker.isPassenger() && !this.flicker.isDoused();
        }

        @Override
        public void start() {
            this.nextSpot = 0;
        }

        @Override
        public void stop() {
            this.flicker.getNavigation().stop();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            Player threat = this.flicker.threat();
            if (threat == null || this.flicker.isBusy()) return;
            if (this.flicker.isBathing()) {
                this.dive(threat);
                return;
            }
            BlockPos lava = this.flicker.lava();
            if (lava != null) {
                Vec3 center = Vec3.atBottomCenterOf(lava);
                double way = center.distanceTo(this.flicker.position());
                // Not through whom it runs from.
                if (way < 20 && way < center.distanceTo(threat.position()) + 1) {
                    if (!this.flicker.dart(center) && this.flicker.getNavigation().isDone()) this.flicker.getNavigation().moveTo(center.x, center.y, center.z, 1.5);
                    return;
                }
            }
            Vec3 away = this.flicker.position().subtract(threat.position()).multiply(1, 0, 1).normalize();
            RandomSource random = this.flicker.getRandom();
            for (int i = 0; i < 4 && this.flicker.isReady(); i++) {
                Vec3 way = away.yRot((random.nextFloat() - 0.5F) * (0.8F + i * 0.7F)).scale(5 + random.nextDouble() * 3);
                if (this.flicker.dart(this.flicker.position().add(way))) return;
            }
            Footwork.flee(this.flicker, threat.position(), 1.3);
        }

        /** Out of reach: as far from the player as the pool allows. */
        private void dive(Player threat) {
            if (--this.nextSpot > 0) return;
            this.nextSpot = 15;
            RandomSource random = this.flicker.getRandom();
            BlockPos best = null;
            double farthest = threat.distanceToSqr(this.flicker);
            for (int i = 0; i < 12; i++) {
                BlockPos pos = this.flicker.blockPosition().offset(random.nextIntBetweenInclusive(-6, 6), 0, random.nextIntBetweenInclusive(-6, 6));
                BlockPos surface = LavaPools.surface(this.flicker.level(), pos, this.flicker::isHome);
                if (surface == null || surface.distToCenterSqr(threat.position()) <= farthest) continue;
                farthest = surface.distToCenterSqr(threat.position());
                best = surface;
            }
            if (best != null) this.flicker.getNavigation().moveTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.3);
        }
    }
}
